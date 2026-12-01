package semi.project.fetch.controller;

import java.security.SecureRandom;
import java.util.HashMap;

import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import semi.project.member.exception.MemberException;
import semi.project.member.model.vo.Member;
import semi.project.member.service.MemberService;

/**
 * 회원 관련 비동기 요청을 처리하는 컨트롤러
 * 아이디 및 닉네임 중복 확인, 이메일 인증, 계정 찾기 기능을 담당한다.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/member")
public class FetchController {
	private final MemberService mService;
	private final JavaMailSender mailSender;

	/**
	 * 회원가입 시 아이디 또는 닉네임의 중복 여부를 확인한다.
	 * @param map 중복 확인 대상 컬럼명 및 입력값
	 * @return 일치하는 회원 정보의 개수
	 */
	@GetMapping("idNickname")
	public int checkValue(@RequestParam HashMap<String, String> map) {
		int count = mService.checkValue(map);
		return count;
	}

	/**
	 * 인증번호를 생성하고 인증 이메일을 발송하는 공통 메소드
	 * @param email 수신자 이메일 주소
	 * @param subject 이메일 제목
	 * @return 발송한 5자리 인증번호
	 */
	private String sendVerificationEmail(String email, String subject) {
		// 예측하기 어려운 5자리 인증번호 생성
		SecureRandom secureRandom = new SecureRandom();
		String random = "";
		for(int i = 0; i < 5; i++) {
			random += secureRandom.nextInt(10);
		}

		// 인증 이메일 본문 작성
		MimeMessage mimeMessage = mailSender.createMimeMessage();
		String body = "<h1 align='center'>EcoGG 이메일 확인</h1><br/>";
		body += "<div style='border: 3px solid skyblue; text-align: center; font-size: 15px'>";
		body += "본 메일은 사용자의 이메일을 확인하기 위해 발송되었습니다.<br/>";
		body += "아래 숫자를 인증번호 확인란에 작성하여 확인해주시기 바랍니다. <br/><br/>";
		body += "<span style='font-size: 30px; text-decoration: underline;'><b>" + random;
		body += "</b></span><br/></div>";

		// 이메일 정보 설정 및 발송
		MimeMessageHelper mimeMessageHelper = new MimeMessageHelper(mimeMessage, "UTF-8");
		try {
			mimeMessageHelper.setFrom("ecogg.noreply@gmail.com");
			mimeMessageHelper.setTo(email);
			mimeMessageHelper.setSubject(subject);
			mimeMessageHelper.setText(body, true);
			mailSender.send(mimeMessage);
		} catch (MessagingException | MailException e) {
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
	 * 회원가입을 위한 이메일 인증번호를 발송한다.
	 * @param email 사용자가 입력한 이메일 주소
	 * @param session 회원가입 이메일 인증정보를 저장할 세션
	 * @return 이메일 발송 성공 여부
	 */
	@PostMapping("email")
	public boolean sendEmail(@RequestParam("email") String email, HttpSession session) {
		// 재발송 시 기존 회원가입 인증정보 초기화
		session.removeAttribute("email");
		session.removeAttribute("random");
		session.removeAttribute("verifyEmail");
		session.removeAttribute("emailSentTime");

		String random = sendVerificationEmail(email, "[EcoGG] 회원가입 이메일 확인");

		// 인증번호 검증에 필요한 정보를 세션에 저장
		session.setAttribute("email", email);
		session.setAttribute("random", random);
		long emailSentTime = System.currentTimeMillis();
		session.setAttribute("emailSentTime", emailSentTime);
		return true;
	}

	/**
	 * 회원가입 시 사용자가 입력한 이메일 인증번호를 검증한다.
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
			String findIdCode = sendVerificationEmail(member.getMemberEmail(), "[EcoGG] 아이디 확인");

			// 회원가입 인증정보와 구분하여 세션에 저장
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
}