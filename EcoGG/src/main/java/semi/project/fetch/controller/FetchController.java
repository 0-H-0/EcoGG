package semi.project.fetch.controller;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.ImageInputStream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.thymeleaf.context.Context;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import semi.project.common.service.MailService;
import semi.project.common.util.TokenUtil;
import semi.project.info.model.service.PrivateInquiryService;
import semi.project.member.exception.MemberException;
import semi.project.member.model.vo.Member;
import semi.project.member.model.vo.PasswordResetToken;
import semi.project.member.service.MemberService;

/**
 * 회원 관련 비동기 요청을 처리하는 컨트롤러
 * 아이디 및 닉네임 중복 확인, 이메일 인증, 계정 찾기 기능을 담당한다.
 * 본인 확인, 비밀번호 변경 및 회원 탈퇴 기능을 담당한다.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/member")
public class FetchController {
	private final MemberService mService;
	private final BCryptPasswordEncoder bcrypt;
	private final PrivateInquiryService pService;
	private final MailService mailService;
	
	@Value("${app.base-url}")
	private String baseUrl;

	/**
	 * 회원가입 및 회원 정보 수정 시 아이디 또는 닉네임의 유효성 중복 여부를 확인한다.
	 * @param map 중복 확인 대상 컬럼명 및 입력값
	 * @return -1: 유효하지 않은 요청, count(0: 중복 없음, 1: 중복 있음)
	 */
	@GetMapping("idNickname")
	public int checkValue(@RequestParam HashMap<String, String> map) {
		// 허용된 컬럼명인지 확인
		if(!"member_id".equals(map.get("column")) && !"member_nickname".equals(map.get("column"))) return -1;
		
		// 입력 값의 존재 여부 확인
		if(map.get("value") == null || map.get("value").isBlank()) return -1;
		
		// 아이디 허용 문자 및 길이 검사
		if("member_id".equals(map.get("column")) && !map.get("value").matches("^[A-Za-z0-9_-]{2,30}$")) return -1;
		
		// 닉네임 길이 및 사용 제한 문자열 검사
		if("member_nickname".equals(map.get("column")) && (map.get("value").trim().length() < 2 || map.get("value").trim().length() > 10 || map.get("value").trim().startsWith("탈퇴한회원_"))) return -1;
		
		// 닉네임 앞뒤 공백 제거
		if("member_nickname".equals(map.get("column"))) map.put("value", map.get("value").trim());
		
		// DB 중복 여부 확인
		int count = mService.checkValue(map);
		return count;
	}

	/**
	 * 인증번호를 생성하고 Thymeleaf 템플릿을 이용하여 인증 이메일을 발송하는 공통 메소드
	 * 회원가입, 회원정보 수정, 아이디 찾기의 발송 목적에 따라 제목과 안내 문구를 설정한다.
	 * @param email 수신자 이메일 주소
	 * @param subject 이메일 제목
	 * @param title 이메일 본문에 표시되는 제목
	 * @param description 발송 목적에 따른 안내 문구
	 * @return 발송한 5자리 인증번호
	 */
	private String sendVerificationEmail(String email, String subject, String title, String description) {
		// 예측하기 어려운 5자리 인증번호 생성
		SecureRandom secureRandom = new SecureRandom();
		String random = "";
		for(int i = 0; i < 5; i++) {
			random += secureRandom.nextInt(10);
		}

		// 이메일 템플릿에 전달할 변수 설정
		Context context = new Context();
		context.setVariable("title", title);
		context.setVariable("description", description);
		context.setVariable("verificationCode", random);
		
		// 공통 이메일 서비스를 이용하여 인증 이메일 발송
		try {
			mailService.sendMail(email, subject, "views/member/mail/verificationMail", context);
		} catch(IllegalStateException e) {
			e.printStackTrace();
			throw new MemberException("이메일 발송에 실패했습니다.");
		}

		// 발송에 성공한 인증번호 반환
		return random;
	}

	/**
	 * 인증번호의 일치 여부와 유효시간을 검증하는 공통 메소드
	 * @param verifyNum 사용자가 입력한 인증번호
	 * @param random 발송한 인증번호
	 * @param emailSentTime 이메일 발송 시간
	 * @return -2: 인증정보 없음, -1: 시간 만료, 0: 불일치, 1: 인증 성공
	 */
	private int verifyCode (String verifyNum, String random, Long emailSentTime) {
		long currentTime = System.currentTimeMillis();

		if(emailSentTime == null || random == null) {
			return -2;
		} else if((currentTime - emailSentTime) >= 180000) {
			// 인증번호 유효시간 3분 초과 여부 확인
			return -1;
		} else if(verifyNum.equals(random)) {
			return 1;
		} else {
			return 0;
		}
	}

	/**
	 * 회원가입 및 이메일 변경을 위한 인증번호를 발송한다.
	 * 로그인 여부에 따라 인증 이메일의 제목과 안내 문구를 구분한다.
	 * @param email 사용자가 입력한 이메일 주소
	 * @param session 회원가입 이메일 인증정보를 저장할 세션
	 * @return 이메일 발송 성공 여부
	 */
	@PostMapping("email")
	public boolean sendEmail(@RequestParam("email") String email, HttpSession session) {
		// 재발송 시 기존 이메일 인증정보 초기화
		session.removeAttribute("email");
		session.removeAttribute("random");
		session.removeAttribute("verifyEmail");
		session.removeAttribute("emailSentTime");

		// 로그인 여부에 따라 인증 이메일의 발송 목적 구분
		Member loginUser = (Member)session.getAttribute("loginUser");
		String random;
		
		if(loginUser == null) {
			random = sendVerificationEmail(email, "[EcoGG] 회원가입 이메일 인증", "회원가입 이메일 인증", "회원가입을 완료하려면 아래 인증번호를 입력해 주세요.");
		} else {
			random = sendVerificationEmail(email, "[EcoGG] 이메일 변경 인증", "이메일 변경 인증", "이메일 주소를 변경하려면 아래 인증번호를 입력해 주세요.");
		}

		// 인증번호 검증에 필요한 정보를 세션에 저장
		session.setAttribute("email", email);
		session.setAttribute("random", random);
		long emailSentTime = System.currentTimeMillis();
		session.setAttribute("emailSentTime", emailSentTime);
		return true;
	}

	/**
	 * 회원가입 및 이메일 변경 시 사용자가 입력한 이메일 인증번호를 검증한다.
	 * @param verifyNum 사용자가 입력한 인증번호
	 * @param session 회원가입 이메일 인증정보가 저장된 세션
	 * @return -2: 인증정보 없음, -1: 시간 만료, 0: 불일치, 1: 인증 성공
	 */
	@PostMapping("verifyEmail")
	public int checkVerifyNum (@RequestParam("verifyNum") String verifyNum, HttpSession session) {
		String random = (String)session.getAttribute("random");
		Long emailSentTime = (Long)session.getAttribute("emailSentTime");

		int result = verifyCode(verifyNum, random, emailSentTime);

		if(result == -1) {
			// 유효시간이 만료된 인증번호 삭제
			session.removeAttribute("random");
			session.removeAttribute("emailSentTime");
		} else if(result == 1) {
			// 인증이 완료된 이메일을 저장하고 사용한 인증번호 삭제
			session.setAttribute("verifyEmail", (String)session.getAttribute("email"));
			session.removeAttribute("random");
			session.removeAttribute("emailSentTime");
		}
		return result;
	}

	/**
	 * 아이디 찾기를 위해 회원 정보를 확인하고 인증번호를 발송한다.
	 * @param member 사용자가 입력한 이름 및 이메일
	 * @param session 아이디 찾기 인증정보를 저장할 세션
	 * @return 입력한 정보와 일치하는 회원의 개수
	 */
	@PostMapping("/findId/email")
	public int sendFindEmail(@RequestBody Member member, HttpSession session) {
		// 이전 아이디 찾기 인증정보 초기화
		session.removeAttribute("findIdName");
		session.removeAttribute("findIdEmail");
		session.removeAttribute("findIdCode");
		session.removeAttribute("findIdVerified");
		session.removeAttribute("findIdSentTime");

		int result = mService.checkMemberInfo(member);

		// 이름과 이메일이 일치하는 회원에게만 인증번호 발송
		if(result == 1) {
			String findIdCode = sendVerificationEmail(member.getMemberEmail(), "[EcoGG] 아이디 찾기 인증", "아이디 찾기 인증", "아이디를 확인하려면 아래 인증번호를 입력해 주세요.");

			// 일반 이메일 인증정보와 구분하여 아이디 찾기 인증정보를 세션에 저장
			session.setAttribute("findIdName", member.getMemberName());
			session.setAttribute("findIdEmail", member.getMemberEmail());
			session.setAttribute("findIdCode", findIdCode);
			long findIdSentTime = System.currentTimeMillis();
			session.setAttribute("findIdSentTime", findIdSentTime);
		}
		return result;
	}

	/**
	 * 아이디 찾기를 위한 이메일 인증번호를 검증한다.
	 * @param verifyNum 사용자가 입력한 인증번호
	 * @param session 아이디 찾기 인증정보가 저장된 세션
	 * @return -2: 인증정보 없음, -1: 시간 만료, 0: 불일치, 1: 인증 성공
	 */
	@PostMapping("/findId/verify")
	public int verifyFindIdCode (@RequestParam("verifyNum") String verifyNum, HttpSession session) {
		String findIdCode = (String)session.getAttribute("findIdCode");
		Long findIdSentTime = (Long)session.getAttribute("findIdSentTime");

		int result = verifyCode(verifyNum, findIdCode, findIdSentTime);

		if(result == -1) {
			// 유효시간이 만료된 인증번호 삭제
			session.removeAttribute("findIdCode");
			session.removeAttribute("findIdSentTime");
		} else if(result == 1) {
			// 아이디 찾기 인증 완료 상태 저장 및 인증번호 재사용 방지
			session.setAttribute("findIdVerified", true);
			session.removeAttribute("findIdCode");
			session.removeAttribute("findIdSentTime");
		}
		return result;
	}

	/**
	 * 이메일 인증이 완료된 회원의 아이디를 조회한다.
	 * @param session 아이디 찾기 인증정보가 저장된 세션
	 * @return 조회된 회원 아이디
	 */
	@PostMapping("findId/result")
	public String findIdResult (HttpSession session) {
		// 이메일 인증을 완료한 사용자만 아이디 조회 허용
		Boolean findIdVerified = (Boolean)session.getAttribute("findIdVerified");
		if(findIdVerified == null || !findIdVerified) {
			throw new MemberException("이메일 인증을 완료해 주세요.");
		}

		// 임의의 회원 정보로 조회하지 못하도록 인증 과정에서 저장한 정보 사용
		Member member = new Member();
		member.setMemberName((String)session.getAttribute("findIdName"));
		member.setMemberEmail((String)session.getAttribute("findIdEmail"));

		String findId = mService.findMemberId(member);
		if(findId == null || findId.isEmpty()) {
			throw new MemberException("해당하는 아이디가 없습니다.");
		}

		// 아이디 조회 완료 후 인증정보 재사용 방지를 위해 세션 초기화
		session.removeAttribute("findIdCode");
		session.removeAttribute("findIdSentTime");
		session.removeAttribute("findIdVerified");
		session.removeAttribute("findIdName");
		session.removeAttribute("findIdEmail");

		return findId;
	}
	
	/** 비밀번호 재설정 토큰 발급 및 이메일 발송
	 * 회원 정보 및 토큰 발급 여부가 노출되지 않도록 동일한 응답값을 반환한다.
	 * @param member 사용자가 입력한 아이디, 이름, 이메일
	 * @return 1 : 요청 처리 완료
	 */
	@PostMapping("/findPwd/email")
	public int sendResetPwdLink (@RequestBody Member member) {
		// 입력값 유효성 검사
		if(member.getMemberId() == null || member.getMemberId().trim().equals("")) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "입력값을 확인해 주세요.");
		if(member.getMemberName() == null || member.getMemberName().trim().equals("")) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "입력값을 확인해 주세요.");
		if(member.getMemberEmail() == null || member.getMemberEmail().trim().equals("")) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "입력값을 확인해 주세요.");
		
		// 입력한 회원 정보와 일치하는 회원번호 조회
		Integer memberNo = mService.findMemberNo(member);
		
		// 회원 정보 일치 여부가 외부에 노출되지 않도록 동일한 응답 반환
		if(memberNo == null) return 1; 
		
		// SecureRandom을 이용한 예측하기 어려운 32바이트 난수 생성
		SecureRandom secureRandom = new SecureRandom();
		byte[] tokenBytes = new byte[32];
		secureRandom.nextBytes(tokenBytes);
		
		// URL에서 안전하게 사용할 수 있도록 Base64 인코딩 및 패딩 제거
		// 원본 토큰(rawToken)은 이메일의 재설정 링크에 사용
		String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
		
		// DB에 저장할 토큰 해시값
		String tokenHash = TokenUtil.hashToken(rawToken);
		
		// DB 저장에 필요한 회원번호와 토큰 해시값을 VO에 저장
		// 보안을 위해 원본 토큰은 DB에 저장하지 않음
		PasswordResetToken resetToken = new PasswordResetToken();
		resetToken.setMemberNo(memberNo);
		resetToken.setTokenHash(tokenHash);
		
		// 토큰 발급 요청
		// 회원 잠금, 발급 제한 확인, 기존 토큰 무효화, 신규 토큰 저장을 하나의 트랜잭션으로 처리
		boolean isIssued = mService.issueResetToken(resetToken);
		
		// 발급 조건을 충족하지 못한 경우에도 동일한 응답 반환
		if(!isIssued) return 1;
		
		// 재설정 링크 생성
		String resetUrl = baseUrl+"/member/resetPwd?token="+rawToken;
		Context context = new Context();
		context.setVariable("resetUrl", resetUrl);
		
		// 공통 이메일 서비스를 이용하여 비밀번호 재설정 이메일 발송
		try {
			mailService.sendMail(member.getMemberEmail(), "[EcoGG] 비밀번호 재설정 안내", "views/member/mail/resetPasswordMail", context);
		} catch (IllegalStateException e) {
			System.err.println("비밀번호 재설정 이메일 발송 실패");
		}
		
		// 토큰 발급 성공 시 비밀번호 재설정 링크 이메일 발송		
		return 1;
	}
	
	/** 비밀번호 재설정 요청을 처리하는 메소드
	 * 토큰 형식과 비밀번호 설정 조건을 검증한 후 비밀번호 변경을 요청한다.
	 * @param map 원본 토큰(token)과 새로운 비밀번호(memberPwd)
	 * @return 1 : 변경 성공, 0 : 유효하지 않은 토큰, -1 : 비밀번호 설정 조건 불충족
	 */
	@PostMapping("/resetPwd")
	public int resetPwd (@RequestBody HashMap<String, String> map) {
		String token = map.get("token");
		String memberPwd = map.get("memberPwd");
		
		// 원본 토큰의 존재 여부 및 43자리 URL-safe Base64 형식 검사
		if(token == null || !token.matches("^[A-Za-z0-9_-]{43}$")) return 0;
		
		// 프론트엔드 유효성 검사 우회에 대비한 서버 측 비밀번호 검증
		// 영문, 숫자, 지정된 특수문자를 각각 포함한 8~16자인지 확인
		if(memberPwd == null || !memberPwd.matches(".*[A-Za-z].*") || !memberPwd.matches(".*[0-9].*") || !memberPwd.matches(".*[!@#$%&*?].*") || !memberPwd.matches("^[A-Za-z0-9!?@#$%&*]{8,16}$")) return -1;
		
		// DB에 저장된 토큰 해시값과 비교하기 위해 원본 토큰을 SHA-256으로 변환
		String tokenHash = TokenUtil.hashToken(token);
		
		// 토큰 유효성 재검증 및 비밀번호 변경을 Service에 위임
		return mService.resetPassword(tokenHash, memberPwd);
	}
	
	/** 회원 정보 수정 및 비밀번호 변경 전 현재 비밀번호 확인
	 * DB에 저장된 최신 비밀번호와 사용자가 입력한 비밀번호를 비교한다.
	 * 본인 확인 성공 시 확인 시각과 당시의 비밀번호 해시값을 세션에 저장한다.
	 * @param member 사용자가 입력한 현재 비밀번호를 담은 회원 객체
	 * @param session 로그인 회원 정보 및 비밀번호 확인 시각 관리하는 세션
	 * @return 1: 비밀번호 확인 성공, 0: 비밀번호 불일치 또는 미입력, 
	 * 			-1: 로그인 정보 또는 회원의 비밀번호 정보 없음
	 */
	@PostMapping("/checkPwd")
	public int checkPwd (@RequestBody Member member, HttpSession session) {
		// 로그인 세션 확인
		Member loginUser = (Member)session.getAttribute("loginUser");
		if(loginUser == null) return -1;
		
		// 새롭게 본인 확인 요청 시 기존 인증 기록 제거
		session.removeAttribute("pwdVerifiedAt");
		session.removeAttribute("verifiedPwd");
		
		// DB에서 로그인 회원의 최신 비밀번호 해시 조회
		String encodedPwd = mService.findMemberPwd(loginUser.getMemberNo());
		if(encodedPwd == null) return -1;
		
		// 입력한 비밀번호의 null 및 빈 문자열 검사
		if(member.getMemberPwd() == null || member.getMemberPwd().equals("")) return 0;
		
		// BCrypt를 이용한 현재 비밀번호 일치 여부 확인
		if(!bcrypt.matches(member.getMemberPwd(), encodedPwd)) {
			return 0;
		}
		
		// 비밀번호 확인 성공 시각을 세션에 저장
		session.setAttribute("pwdVerifiedAt", System.currentTimeMillis());
		
		// 본인 확인 이후 비밀번호 변경 여부를 검증하기 위해 확인 당시의 비밀번호 해시값을 세션에 저장
		session.setAttribute("verifiedPwd", encodedPwd);
		return 1; 
	}
	
	/** 로그인 회원의 비밀번호 변경
	 * 본인 확인 기록 및 유효시간, 새 비밀번호의 유효성을 검증한 후 비밀번호를 변경한다.
	 * 변경 성공 시 기존 세션을 만료시키고 재로그인을 유도한다.
	 * @param member 새 비밀번호를 전달받는 회원 객체
	 * @param session 로그인 회원 정보 및 비밀번호 확인 정보를 관리하는 세션
	 * @param request 비밀번호 변경 성공 후 새로운 세션을 생성하기 위한 요청 객체
	 * @return 1 : 변경 성공, -1: 비밀번호 형식 오류, -2: 기존 비밀번호와 동일
	 * 			-3: 본인 확인 정보 불일치 또는 만료, -4: 로그인 정보 또는 회원 정보 없음, 유효하지 않은 회원 상태
	 */
	@PostMapping("/changePwd")
	public int changePwd(@RequestBody Member member, HttpSession session, HttpServletRequest request) {
		// 로그인 여부 확인
		Member loginUser = (Member)session.getAttribute("loginUser");
		if(loginUser == null) return -4;
		
		// 비밀번호 재확인 시각 및 확인 당시의 비밀번호 해시값 조회
		Long pwdVerifiedAt = (Long)session.getAttribute("pwdVerifiedAt");
		String verifiedPwd = (String)session.getAttribute("verifiedPwd");
		
		// 본인 확인 기록이 없는 경우 불완전한 인증 기록 제거
		if(pwdVerifiedAt == null || verifiedPwd == null) {
			session.removeAttribute("pwdVerifiedAt");
			session.removeAttribute("verifiedPwd");
			return -3;
		}
		
		// 비밀번호 확인 유효시간 검증(10분)
		if((System.currentTimeMillis() - pwdVerifiedAt) >= 600000) {
			session.removeAttribute("pwdVerifiedAt");
			session.removeAttribute("verifiedPwd");
			return -3;
		}
		
		// 새 비밀번호 유효성 검증(영문, 숫자, 특수문자를 포함한 8~16자)
		String memberPwd = member.getMemberPwd();
		if(memberPwd == null || !memberPwd.matches(".*[A-Za-z].*") || !memberPwd.matches(".*[0-9].*") || !memberPwd.matches(".*[!@#$%&*?].*") || !memberPwd.matches("^[A-Za-z0-9!?@#$%&*]{8,16}$")) return -1;
		
		// 비밀번호 변경 요청
		int changePassword = mService.changePassword(loginUser.getMemberNo(), memberPwd, verifiedPwd);
		
		// 본인 확인 이후 기존 비밀번호가 변경된 경우 인증 기록 제거
		if(changePassword == -3) {
			session.removeAttribute("pwdVerifiedAt");
			session.removeAttribute("verifiedPwd");
		}
		
		// 비밀번호 변경 실패 시 서비스의 반환값 전달
		if(changePassword != 1) return changePassword;
		
		// 비밀번호 변경 성공 시 기존 로그인 세션 만료
		session.invalidate();
		
		// 재로그인 후 마이페이지로 이동할 수 있도록 새로운 세션에 경로 저장
		HttpSession newSession = request.getSession(true);
		newSession.setAttribute("beforeLoginURL", "/member/mypage");
		return 1;
	}
	
	/** 회원 탈퇴 요청 처리
	 * 로그인 여부, 탈퇴 동의 여부 및 현재 비밀번호를 검증한 후 회원 탈퇴를 처리한다.
	 * 탈퇴 성공 시 기존 로그인 세션을 만료시키고 탈퇴 완료 페이지 접근 정보를 저장한다.
	 * @param map 사용자가 입력한 현재 비밀번호 및 회원 탈퇴 동의 여부
	 * @param session 로그인 회원 정보를 관리하는 세션
	 * @param request 회원 탈퇴 성공 후 새로운 세션을 생성하기 위한 요청 객체
	 * @param response 아이디 저장 쿠키를 삭제하기 위한 응답 객체
	 * @return 1: 탈퇴 성공, 0: 비밀번호 불일치 또는 미입력, -1: 로그인 정보 없음, -2: 탈퇴 미동의, -3: 탈퇴 처리 실패
	 */
	@PostMapping("/withdraw")
	public int withdrawMember(@RequestBody HashMap<String, Object> map, HttpSession session, HttpServletRequest request, HttpServletResponse response) {
		// 로그인 여부 확인
		Member loginUser = (Member)session.getAttribute("loginUser");
		if(loginUser == null) return -1;
		
		// 회원 탈퇴 안내 사항 동의 여부 확인
		if(!Boolean.TRUE.equals(map.get("agreeWithdraw"))) return -2;
		
		// 입력한 비밀번호의 자료형 및 빈 문자열 검사
		if(!(map.get("memberPwd") instanceof String)) return 0;
		String memberPwd = (String)map.get("memberPwd");
		if(memberPwd.equals("")) return 0;
		
		// DB에서 로그인 회원의 최신 정보 조회
		Member dbMember = mService.findMemberByNo(loginUser.getMemberNo());
		if(dbMember == null) return -3;
		
		// 정상 회원 여부 확인
		if(!"ACTIVE".equals(dbMember.getMemberStatus())) return -3;
		
		// DB에 저장된 비밀번호 해시값 조회
		String encodedPwd = dbMember.getMemberPwd();
		if(encodedPwd == null) return -3;
		
		// BCrypt를 이용한 현재 비밀번호 일치 여부 확인
		if(!bcrypt.matches(memberPwd, encodedPwd)) return 0;
		
		// 회원 탈퇴 처리에 필요한 회원번호 및 검증된 비밀번호 해시값 설정
		// 비밀번호 변경 목적이 아닌 WHERE절의 검증 용도로만 사용
		Member member = new Member();
		member.setMemberNo(loginUser.getMemberNo());
		member.setMemberPwd(encodedPwd);
		
		// 회원 탈퇴 요청 및 처리 결과 확인
		int withdrawResult = mService.withdrawMember(member);
		if(withdrawResult != 1) return -3;
		
		// 탈퇴 회원의 아이디 저장 쿠키 삭제
		Cookie cookie = new Cookie("rememberId", "");
		cookie.setMaxAge(0);
		cookie.setPath("/member/login");
		cookie.setHttpOnly(true);
		response.addCookie(cookie);
		
		// 회원 탈퇴 성공 시 기존 로그인 세션 만료
		session.invalidate();
		
		// 정상적인 탈퇴 완료 요청임을 확인할 수 있도록 새로운 세션에 기록 저장
		HttpSession newSession = request.getSession(true);
		newSession.setAttribute("withdrawSuccess", true);
		
		return 1;
	}
	
	/** 이용정지 회원의 문의 접수 요청을 처리한다.
	 * 문의 전용 인증 정보 및 유효시간, 회원 상태, 이메일 일치 여부를 검증한다.
	 * 문의 제목과 내용의 유효성을 검증한 후 이용정지 회원 문의로 저장한다.
	 * 문의 접수 성공 시 인증 정보 재사용 방지를 위해 세션 정보를 제거한다.
	 * @param map 사용자가 입력한 이메일, 문의 제목 및 내용
	 * @param session 이용정지 회원의 문의 전용 인증 정보를 관리하는 세션
	 * @return 1: 문의 접수 성공, -1: 인증 정보 없음, -2: 인증시간 만료, -3:유효하지 않은 회원 정보 또는 회원 상태,
	 * 			-4: 이메일 미입력 또는 불일치, -5: 제목 유효성 검사 실패, -6: 내용 유효성 검사 실패, -7: 문의 저장 실패
	 */
	@PostMapping("/suspendedInquiry")
	public int suspendedInquiry (@RequestBody HashMap<String, String> map, HttpSession session) {
		// 문의 접수 전용 인증 정보 조회
		Integer suspendedMemberNo = (Integer)session.getAttribute("suspendedMemberNo");
		Long suspendedVerifiedAt = (Long)session.getAttribute("suspendedVerifiedAt");
		
		// 인증 정보가 없거나 불완전한 경우 기존 인증 정보 제거
		if(suspendedMemberNo == null || suspendedVerifiedAt == null) {
			session.removeAttribute("suspendedMemberNo");
			session.removeAttribute("suspendedVerifiedAt");
			return -1;
		}
		
		// 문의 접수 인증 유효시간 검증(10분)
		if((System.currentTimeMillis() - suspendedVerifiedAt) >= 600000) {
			session.removeAttribute("suspendedMemberNo");
			session.removeAttribute("suspendedVerifiedAt");
			return -2;
		}
		
		// DB에서 이용정지 회원의 최신 정보 조회
		Member dbMember = mService.findMemberByNo(suspendedMemberNo);
		
		// 회원 정보 존재 여부 및 이용정지 상태 확인
		if(dbMember == null || !"SUSPENDED".equals(dbMember.getMemberStatus())) {
			session.removeAttribute("suspendedMemberNo");
			session.removeAttribute("suspendedVerifiedAt");
			return -3;
		}
		
		// 사용자가 입력한 문의 정보 조회
		String memberEmail = map.get("memberEmail");
		String title = map.get("title");
		String content = map.get("content");
		
		// 입력한 이메일과 가입 시 등록한 이메일의 일치 여부 확인
		if(memberEmail == null || memberEmail.trim().equals("") || !memberEmail.trim().equals(dbMember.getMemberEmail())) return -4;
		
		// 문의 제목 유효성 검사(필수 입력 및 최대 150자)
		if(title == null || title.trim().equals("") || title.trim().length() > 150) return -5;
		
		// 문의 내용 유효성 검사(필수 입력 및 최대 5000자)
		if(content == null || content.trim().equals("") || content.trim().length() > 5000) return -6;
		
		// 이용정지 회원의 문의 정보 저장
		try {
			pService.create(suspendedMemberNo, dbMember.getMemberNickName(), title.trim(), content.trim(), "SUSPENDED");
		} catch(IOException e) {
			// 문의 저장 실패 시 오류 반환
			e.printStackTrace();
			return -7;
		}
		
		// 문의 접수 성공 후 인증 정보 재사용 방지를 위한 세션 초기화
		session.removeAttribute("suspendedMemberNo");
		session.removeAttribute("suspendedVerifiedAt");
		return 1;
	}
	
	@PostMapping("/updateProfile")
	public int updateProfile(@RequestPart("profile") Member member, @RequestPart(value="photo", required= false) MultipartFile photo, HttpSession session) {
		Member loginUser = (Member)session.getAttribute("loginUser");
		if(loginUser == null) return -1;
		member.setMemberNo(loginUser.getMemberNo());
		
		// 프로필 이미지 유형 검증 (SVG, PHOTO만 허용)
		if(!"SVG".equals(member.getProfileType()) && !"PHOTO".equals(member.getProfileType())) return -2;
		
		if(member.getProfileType().equals("SVG")) {
			if(photo != null) return -4;
			//기본 프로필 이미지 코드 검증
			List<String> allowedImages = List.of("DEFAULT", "PROFILE", "CALF", "EARTH", "SUN", "WATER", "SMILE", "HEART", "STAR", "FLOWER", "CAT", "DOG");
			if(member.getProfileImage() == null || !allowedImages.contains(member.getProfileImage())) return -2;
		} else {
			if(photo != null && photo.isEmpty()) return -4;
			if(photo != null && !photo.isEmpty()) {
				if(photo.getSize() > 5*1024*1024) return -3;
				List<String> allowedPhoto = List.of("image/jpeg", "image/png", "image/gif");
				String contentType = photo.getContentType();
				if(contentType == null || !allowedPhoto.contains(contentType)) return -4;
				ImageReader reader = null;
				try (InputStream inputStream = photo.getInputStream();
						ImageInputStream imageInputStream = ImageIO.createImageInputStream(inputStream)) {
					if(imageInputStream == null) return -4;
					Iterator<ImageReader> readers = ImageIO.getImageReaders(imageInputStream);
					if(!readers.hasNext()) return -4;
					reader = readers.next();
					reader.setInput(imageInputStream);
					String formatName = reader.getFormatName().toLowerCase(Locale.ROOT);
					if(!("image/"+formatName).equals(contentType)) return -4;
					int frameCount = 1;
					if("gif".equals(formatName)) {
						IIOMetadata metadata = reader.getStreamMetadata();
						if(metadata == null) return -4;
						Node root = metadata.getAsTree("javax_imageio_gif_stream_1.0");
						Node child = root.getFirstChild();
						while(child != null) {
							if(child.getNodeName().equals("LogicalScreenDescriptor")) break;
							child = child.getNextSibling();
						}
						if(child == null) return -4;
						// GIF 전체 캔버스의 속성 목록 가져오기
						NamedNodeMap attributes = child.getAttributes();
						if(attributes == null) return -4;
						// 가로·세로 크기 속성 가져오기
						Node widthNode = attributes.getNamedItem("logicalScreenWidth");
						Node heightNode = attributes.getNamedItem("logicalScreenHeight");
						// 필요한 속성이 존재하는지 확인
						if(widthNode == null || heightNode == null) return -4;
						// 속성값을 정수로 변환
						int canvasWidth = Integer.parseInt(widthNode.getNodeValue());
						int canvasHeight = Integer.parseInt(heightNode.getNodeValue());
						if(canvasWidth <= 0 || canvasHeight <= 0) return -4;
						if(canvasWidth > 2048 || canvasHeight > 2048) return -5;
						
						frameCount = reader.getNumImages(true);
						if(frameCount <= 0) return -4;
						if(frameCount > 100) return -6;
						for(int i = 1; i < frameCount; i++) {
							int frameWidth = reader.getWidth(i);
							int frameHeight = reader.getHeight(i);
							if(frameWidth > 2048 || frameHeight > 2048) return -5;
						}
					}
					int width = reader.getWidth(0);
					int height = reader.getHeight(0);
					if(width > 2048 || height > 2048) return -5;
					for(int i = 0; i < frameCount; i++) {
						BufferedImage bi = reader.read(i);
						if(bi == null) return -4;
						bi.flush();
					}
				} catch(IOException | NumberFormatException e) {
					e.printStackTrace();
					return -4;
				} finally {
					if(reader!= null) reader.dispose();
				}
			}
		}
		
		// 프로필 테두리 번호 범위 검증 (미적용 시 null 허용)
		if(member.getProfileBorder() != null && (member.getProfileBorder() < 1 || member.getProfileBorder() > 5)) return -2;
		
		// 대표 뱃지 번호 검증 (미설정 시 null 허용)
		if(member.getRepresentativeBadgeNo() != null && member.getRepresentativeBadgeNo() < 1) return -2;
		
		int result = mService.updateProfile(member, photo);
		
		if(result > 0) {
			loginUser.setProfileType(member.getProfileType());
			loginUser.setProfileImage(member.getProfileImage());
			loginUser.setProfileBorder(member.getProfileBorder());
			loginUser.setRepresentativeBadgeNo(member.getRepresentativeBadgeNo());
			
			session.setAttribute("loginUser", loginUser);
		}
		
		return result; 
	}
}