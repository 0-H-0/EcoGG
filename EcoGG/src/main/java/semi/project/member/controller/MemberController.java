package semi.project.member.controller;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import semi.project.common.service.S3Service;
import semi.project.common.util.TokenUtil;
import semi.project.member.exception.MemberException;
import semi.project.member.model.vo.Badge;
import semi.project.member.model.vo.Member;
import semi.project.member.model.vo.MemberGradeHistory;
import semi.project.member.model.vo.SanctionInfo;
import semi.project.member.service.MemberGradeService;
import semi.project.member.service.MemberService;
import semi.project.practice.common.PracticeStreakUtil;
import semi.project.practice.model.service.PracticeService;
import semi.project.practice.model.vo.PageInfo;
import semi.project.practice.model.vo.Practice;

@Controller
@RequestMapping("/member")
@RequiredArgsConstructor
public class MemberController {
	
	private final MemberService mService;
	private final BCryptPasswordEncoder bcrypt;
	private final S3Service sService;
	private final MemberGradeService gService;
	private final PracticeService pService;

	/** 로그인 페이지 이동 및 저장된 아이디 조회
	 * @param savedId Cookie에 저장된 회원 아이디
	 * @param model 로그인 페이지에 전달할 데이터
	 * @param keepTarget 로그인 후 이동할 기존 목적지 유지 여부
	 * @param session 로그인 목적지 정보 관리
	 * @return 로그인 페이지
	 */
	@GetMapping("/login")
	public String loginView(@CookieValue(value="rememberId", required=false) String savedId, Model model, @RequestParam(value="keepTarget", defaultValue="false") boolean keepTarget, HttpSession session) {
		// 일반 로그인 페이지 진입 시 기존 로그인 목적지 제거
		if(!keepTarget) {
			session.removeAttribute("beforeLoginURL");
		}
		
		// 저장된 아이디가 있는 경우 아이디 자동 입력 및 체크 상태 유지
		if(savedId != null) {
			model.addAttribute("memberId", savedId);
			model.addAttribute("rememberId", true);
		}
		return "/views/member/login";
	}
	
	/**
	 * 회원 로그인 처리 및 회원 구분에 따른 페이지 이동
	 * @param member 로그인 시 입력한 회원 아이디와 비밀번호
	 * @param session 로그인 회원 정보를 저장할 세션
	 * @param model 로그인 실패 시 오류 메시지를 전달할 객체
	 * @param response 아이디 저장 Cookie 생성 및 삭제를 위한 응답 객체
	 * @param rememberId 아이디 저장 여부
	 * @return 로그인 결과에 따른 페이지 경로
	 */
	@PostMapping("/login")
	public String login(@ModelAttribute Member member, HttpSession session, Model model, HttpServletRequest request, @RequestParam(value="rememberId", defaultValue="false") boolean rememberId, HttpServletResponse response) {
		// 새로운 로그인 요청 시 기존 이용정지 회원 문의 인증 정보 제거
		session.removeAttribute("suspendedMemberNo");
		session.removeAttribute("suspendedVerifiedAt");
		
		// 회원 정보 조회
		Member loginUser = mService.login(member);
		
		// 회원 정보 및 비밀번호 일치 여부 확인
		if(loginUser != null && bcrypt.matches(member.getMemberPwd(), loginUser.getMemberPwd())) {
			// 이용 정지 회원 확인
			if(!loginUser.getMemberStatus().equals("SUSPENDED")) {
				// 로그인 회원 정보 세션에 저장
				session.setAttribute("loginUser", loginUser);
				
				// 아이디 저장을 위한 Cookie 생성
				Cookie cookie = new Cookie("rememberId", loginUser.getMemberId());
				if(rememberId) {
					// 아이디 저장 선택 시 Cookie 유효기간 30일 설정
					cookie.setMaxAge(2592000);
				} else {
					// 아이디 저장 미선택 시 기존 Cookie 삭제
					cookie.setMaxAge(0);
					cookie.setValue("");
				}
				
				// Cookie 전송 경로를 로그인 URL로 제한 
				cookie.setPath("/member/login");
				// JavaScript를 통한 Cookie 접근 방지
				cookie.setHttpOnly(true);
				// HTTPS 환경에서만 Cookie 전송 (HTTPS 배포 시 적용)
				//cookie.setSecure(true);  
				// 응답에 Cookie를 추가하여 브라우저에 전달
				response.addCookie(cookie);
				
				//로그인 이전 접근 경로 확인
				String beforeLoginURL = (String)session.getAttribute("beforeLoginURL");
				
				//사용한 접근 경로 세션에서 삭제
				session.removeAttribute("beforeLoginURL");
				
				if(loginUser.getSeparateMem().equals("Y")) {
					return "redirect:/admin/home";
				} else if("/data".equals(beforeLoginURL)) {
					return "redirect:/data";
				} else if("/data/list".equals(beforeLoginURL)) {
					return "redirect:/data/list";
				} else if("/data/register".equals(beforeLoginURL)) {
					return "redirect:/data/register";
				} else if("/member/mypage".equals(beforeLoginURL)) {
					return "redirect:/member/mypage";
				} else 
					return "redirect:/home";
			} else {
				// 정지 회원의 제재 정보 조회
				SanctionInfo sanctionInfo = mService.getSanctionInfo(loginUser.getMemberNo());
				
				// 제재 정보를 화면에 전달
				model.addAttribute("sanctionInfo", sanctionInfo);
				
				// 기존 로그인 세션 무효화
				session.invalidate();
				
				// 이용정지 회원 문의 접수 전용 세션 생성
				HttpSession newSession = request.getSession();
				
				// 문의 접수를 위한 회원 번호 및 본인 확인 시각 저장
				newSession.setAttribute("suspendedMemberNo", loginUser.getMemberNo());
				newSession.setAttribute("suspendedVerifiedAt", System.currentTimeMillis());
				
				// 제재 안내 페이지 이동
				return "views/member/suspended";
			}
		} else {
			// 로그인 실패 메시지 전달 및 로그인 페이지 반환
			model.addAttribute("loginError", "아이디 또는 비밀번호가 일치하지 않습니다.");
			model.addAttribute("memberId", member.getMemberId());
			// 로그인 실패 시 입력한 아이디 및 아이디 저장 선택 상태 유지 
			model.addAttribute("rememberId", rememberId);
			
			return "views/member/login";
		}
	}
	
	// 회원가입 페이지 이동
	@GetMapping("/enroll")
	public String enrollView() {
		return "views/member/enroll";
	}
	
	/**
	 * 회원가입 정보 검증 및 신규 회원 등록
	 * @param member 회원가입 시 입력한 회원 정보
	 * @param emailId 이메일 아이디
	 * @param emailDomain 이메일 도메인
	 * @param agreeTerms 서비스 이용약관 동의 여부
	 * @param agreePrivacy 개인정보 수집 및 이용 동의 여부
	 * @param session 이메일 인증 정보를 저장한 세션
	 * @return 회원가입 결과에 따른 페이지 경로
	 * @throws MemberException 회원 등록에 실패한 경우
	 */
	@PostMapping("/enroll")
	public String insertMember (@ModelAttribute Member member, @RequestParam("emailId") String emailId, @RequestParam("emailDomain") String emailDomain, @RequestParam(value="agreeTerms", defaultValue="false") boolean agreeTerms, @RequestParam(value="agreePrivacy", defaultValue="false") boolean agreePrivacy, HttpSession session) {
		// 회원가입 입력값 유효성 검사
		if(member.getMemberId() == null || member.getMemberId().isBlank() || !member.getMemberId().matches("^[A-Za-z0-9_-]{2,30}$")) throw new MemberException("아이디는 2~30자로 입력해 주세요", "ENROLL");
		if(member.getMemberPwd() == null || member.getMemberPwd().isBlank()) throw new MemberException("비밀번호를 입력해주세요", "ENROLL");
		if(!member.getMemberPwd().matches(".*[a-zA-Z].*") || !member.getMemberPwd().matches(".*[0-9].*") || !member.getMemberPwd().matches(".*[!?@#$%&*].*") || !member.getMemberPwd().matches("^[a-zA-Z0-9!?@#$%&*]{8,16}$")) throw new MemberException("비밀번호는 영문, 숫자, 특수문자를 포함하여 8~16자로 입력해 주세요.");
		if(member.getMemberName() == null || member.getMemberName().isBlank() || member.getMemberName().trim().startsWith("탈퇴한회원_")) throw new MemberException("사용할 수 없는 이름입니다. 다른 이름을 입력해 주세요.", "ENROLL");
		if(member.getMemberNickName() == null || member.getMemberNickName().isBlank() || member.getMemberNickName().trim().length() < 2 || member.getMemberNickName().trim().length() > 10 || member.getMemberNickName().trim().startsWith("탈퇴한회원_")) throw new MemberException("유효하지 않은 닉네임 입니다. 사용 가능한 닉네임을 2~10자로 입력해 주세요", "ENROLL");
		if(emailId == null || emailId.trim().isBlank()) throw new MemberException("이메일 주소를 입력해주세요", "ENROLL");
		if(!emailDomain.equals("naver.com") && !emailDomain.equals("gmail.com") && !emailDomain.equals("hanmail.net") && !emailDomain.equals("nate.com")) throw new MemberException("지원하지 않는 도메인 입니다.", "ENROLL");
		if(!agreeTerms || !agreePrivacy) throw new MemberException("모든 필수 약관에 동의해 주세요", "ENROLL");
		
		// 닉네임 앞뒤 공백 제거
		member.setMemberNickName(member.getMemberNickName().trim());
		
		// 이메일 주소 생성
		member.setMemberEmail(emailId + "@" + emailDomain);
		// 이메일 인증 여부 확인
		String verifyEmail = (String)session.getAttribute("verifyEmail");
		if(verifyEmail == null || !member.getMemberEmail().equals(verifyEmail)) return "redirect:/member/enroll";
		
		// 아이디, 닉네임, 이메일 중복 확인
		int count = 0;
		HashMap<String, String> map = new HashMap<>();
		String[] column = {"member_id", "member_nickname", "member_email"};
		String[] value = {member.getMemberId(), member.getMemberNickName(), member.getMemberEmail()};
		for(int i =0; i < column.length; i++) {
			map.put("column", column[i]);
			map.put("value", value[i]);
			count += mService.checkValue(map);
		}
		if(count != 0) return "redirect:/member/enroll";
		
		// 비밀번호 해시 처리
		member.setMemberPwd(bcrypt.encode(member.getMemberPwd()));
		
		// 신규 회원 등록
		int result;
		try {
			result = mService.insertMember(member);
		} catch(IllegalStateException e) {
			throw new MemberException("회원가입 처리 중 오류가 발생했습니다.", "ENROLL");
		}
		
		// 회원가입 성공 시 이메일 인증 관련 세션 정보 삭제
		if(result > 0) {
			session.removeAttribute("email");
			session.removeAttribute("random");
			session.removeAttribute("verifyEmail");
			session.removeAttribute("emailSentTime");
			return "redirect:/member/login";
		} else {
			throw new MemberException("회원가입에 실패했습니다.", "ENROLL");
		}
	}
	
	// 마이페이지 이동
	@GetMapping("/mypage")
	public String mypage(HttpSession session, Model model) {
		Member loginUser = (Member)session.getAttribute("loginUser");
		
		if(loginUser == null) {
			session.setAttribute("beforeLoginURL", "/member/mypage");
			
			return "views/common/loginRequired";
		}
		
		model.addAttribute("gradeLabel", getGradeLabel(loginUser.getSeparateMem()));
		
		if("PHOTO".equals(loginUser.getProfileType())) {
			String profilePhotoUrl = sService.getImageUrl(loginUser.getProfileImage());
			model.addAttribute("profilePhotoUrl", profilePhotoUrl);
		}
		
		Badge representativeBadge = mService.selectRepresentativeBadge(loginUser.getMemberNo());
		model.addAttribute("representativeBadge", representativeBadge);
		
		if(!"Y".equals(loginUser.getSeparateMem())) {
			MemberGradeHistory gradeProgress = gService.selectGradeProgress(loginUser.getMemberNo());
			model.addAttribute("gradeProgress", gradeProgress);
			if(gradeProgress != null) {
				int grade = gradeProgress.getMemberGrade();
				String nextGradeLabel = grade == 5 ? "다음 행성은 어디?" : getGradeLabel(String.valueOf(grade + 1));
				model.addAttribute("nextGradeLabel", nextGradeLabel);
				int maintenancePoint = gService.getMaintenancePoint(grade);
				int promotionPoint = gService.getPromotionPoint(grade);
				model.addAttribute("maintenancePoint", maintenancePoint).addAttribute("promotionPoint", promotionPoint);
				int evaluationPoint = gradeProgress.getEvaluationPoint();
				int remainingMaintenancePoint = Math.max(0, maintenancePoint - evaluationPoint);
				int remainingPromotionPoint = promotionPoint == -1 ? -1 : Math.max(0, promotionPoint - evaluationPoint);
				model.addAttribute("remainingMaintenancePoint", remainingMaintenancePoint).addAttribute("remainingPromotionPoint", remainingPromotionPoint);
				int targetPoint = promotionPoint == -1 ? maintenancePoint : promotionPoint;
				double progressPercent =Math.min(100.0, evaluationPoint * 100.0 / targetPoint);
				double maintenancePercent = Math.min(100.0, maintenancePoint * 100.0 / targetPoint);
				model.addAttribute("progressPercent", progressPercent).addAttribute("maintenancePercent", maintenancePercent).addAttribute("targetPoint", targetPoint);
				long remainingDays = Math.max(0, ChronoUnit.DAYS.between(LocalDate.now(), gradeProgress.getEndDate().toLocalDate()));
				model.addAttribute("remainingDays", remainingDays);
			}
		}
		model.addAttribute("totalPracticeCount", pService.selectTotalPracticeCount(loginUser.getMemberNo()));

		int monthlyGoal = 20;
		int monthlyPracticeCount = pService.selectMonthlyPracticeCount(loginUser.getMemberNo());
		double monthlyGoalPercent = Math.min(100.0, monthlyPracticeCount * 100.0 / monthlyGoal);
		int remainingGoalCount = Math.max(0, monthlyGoal - monthlyPracticeCount); 
		model.addAttribute("monthlyGoal", monthlyGoal).addAttribute("monthlyPracticeCount", monthlyPracticeCount).addAttribute("monthlyGoalPercent", monthlyGoalPercent).addAttribute("remainingGoalCount", remainingGoalCount);
		model.addAttribute("currentDate", LocalDate.now()).addAttribute("goalProgressCount", Math.min(monthlyPracticeCount, monthlyGoal));
		
		int totalPoint = pService.selectTotalPoint(loginUser.getMemberNo());
		model.addAttribute("totalPoint", totalPoint);
		
		PageInfo recentPi = new PageInfo();
		recentPi.setCurrentPage(1);
		recentPi.setBoardLimit(5);
		ArrayList<Practice> recnetPracticse = pService.selectPracticeList(loginUser.getMemberNo(), recentPi);
		model.addAttribute("recentPractices", recnetPracticse);
		
		// 회원의 전체 실천 날짜 조회
		List<java.sql.Date> practiceDates = pService.selectPracticeDates(loginUser.getMemberNo());
		
		// 현재 및 최장 연속 실천 일수 계산
		int currentStreak = PracticeStreakUtil.getCurrentStreak(practiceDates);
		int longestStreak = PracticeStreakUtil.getLongestStreak(practiceDates);
		model.addAttribute("currentStreak", currentStreak).addAttribute("longestStreak", longestStreak);
		
		//최근 7일 날짜별 실천 여부 확인
		List<LocalDate> recentDates = new ArrayList<>();
		List<Boolean> recentDone = new ArrayList<>();
		
		for(int i = 6; i >= 0; i--) {
			LocalDate date = LocalDate.now().minusDays(i);
			
			recentDates.add(date);
			recentDone.add(practiceDates.contains(java.sql.Date.valueOf(date)));
		}
		model.addAttribute("recentDates", recentDates).addAttribute("recentDone", recentDone);

		// 최근 6개월 월별 적립 포인트 조회
		List<Practice> monthlyPointList = pService.selectMonthlyPointList(loginUser.getMemberNo());
		List<String> pointMonths = new ArrayList<>();
		List<Integer> monthlyPoints = new ArrayList<>();
		for(int i = 5; i >= 0; i--) {
			YearMonth month = YearMonth.now().minusMonths(i);
			pointMonths.add(month.getMonthValue() + "월");
			int point = 0;
			for(Practice practice : monthlyPointList) {
				if(month.toString().equals(practice.getPracticeDay())) {
					point = practice.getPracticePoint();
					break;
				}
			}
			monthlyPoints.add(point);
		}
		model.addAttribute("pointMonths", pointMonths).addAttribute("monthlyPoints", monthlyPoints);
		
		// 분야별 누적 실천 기록 수 조회
		int energyCount = pService.selectPracticeCountByActivityNos(loginUser.getMemberNo(), List.of(1));
		int carCount = pService.selectPracticeCountByActivityNos(loginUser.getMemberNo(), List.of(16));
		int greenCount = pService.selectPracticeCountByActivityNos(loginUser.getMemberNo(), List.of(2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15));
		model.addAttribute("activityCounts", List.of(energyCount, carCount, greenCount));
		
		// 전체 누적 탄소 감축량 계산
		double totalCarbon = energyCount * 0.48 + carCount * 0.63 + greenCount * 0.24;
		model.addAttribute("totalCarbon", totalCarbon);
		
		model.addAttribute("monthlyCarbon", mService.selectMonthlyCarbonList(loginUser.getMemberNo()));
		
		return "views/member/mypage";
	}
	
	private String getGradeLabel(String separateMem) {
		if("Y".equals(separateMem)) return "에코 워리어";
		if("1".equals(separateMem)) return "푸른 새싹";
		if("2".equals(separateMem)) return "작은 실천가";
		if("3".equals(separateMem)) return "푸른빛 생활가";
		if("4".equals(separateMem)) return "지구의 동반자";
		if("5".equals(separateMem)) return "지구의 수호자";
		return "등급 정보 없음";
	}
	
	// 로그아웃
	@GetMapping("logout")
	public String logout(HttpSession session) {
		session.invalidate();
		return "redirect:/home";
	}
	
	/**
	 * 회원 관련 예외 처리 및 오류 안내 페이지 이동
	 * @param e 발생한 회원 관련 예외 객체
	 * @param model 오류 메시지를 전달할 객체
	 * @return 회원 전용 오류 안내 페이지 경로
	 */
	@ExceptionHandler(MemberException.class)
	public String error(MemberException e, Model model) {
		// 예외 메시지를 Model에 저장
		model.addAttribute("errorType", e.getType());
		model.addAttribute("errorMsg", e.getMessage());
		return "views/member/error";
	}
	
	// 아이디 비밀번호 찾기 페이지 이동
	@GetMapping("find")
	public String findAccountView() {
		return "views/member/findAccount";
	}
	
	/** 
	 * 비밀번호 재설정 토큰의 유효성을 검증하고 재설정 페이지로 이동
	 * @param token 이메일 링크를 통해 전달받은 원본 토큰
	 * @param model 재설정 페이지에 원본 토큰을 전달할 객체
	 * @param response 캐시 저장 및 Referrer 정보 전달 방지를 위한 응답 헤더 설정 객체
	 * @return 비밀번호 재설정 페이지 경로
	 * @throws MemberException 토큰 형식이 올바르지 않거나 유효하지 않은 경우
	 */
	@GetMapping("/resetPwd")
	public String resetPwd(@RequestParam(value="token", required=false) String token, Model model, HttpServletResponse response) {
		// 원본 토큰이 포함된 응답의 캐시 저장 방지
		response.setHeader("Cache-Control", "no-store");
		
		// 다른 요청의 Referer 헤더를 통한 원본 토큰 노출 방지
		response.setHeader("Referrer-Policy", "no-referrer");
		
		// 원본 토큰의 존재 여부 및 43자리 URL-safe Base64 형식 검사
		if(token == null || !token.matches("^[A-Za-z0-9_-]{43}$")) throw new MemberException("유효하지 않은 비밀번호 재설정 링크입니다.");
		
		// DB에 저장된 토큰 해시값과 비교하기 위해 SHA-256 해시 처리
		String tokenHash = TokenUtil.hashToken(token);
		
		// 토큰의 만료, 사용 및 폐기 여부 확인(GET 요청에서는 토큰을 사용 처리하지 않음)
		int result = mService.checkValidResetToken(tokenHash);
		if(result != 1) throw new MemberException("유효하지 않은 비밀번호 재설정 링크입니다.");
		
		// 비밀번호 변경 요청 시 사용할 원본 토큰을 재설정 페이지에 전달
		model.addAttribute("token", token);
		return "views/member/resetPwd";
	}
	
	// 회원 정보 수정 전 본인이 맞는지 비밀번호 입력 페이지 이동
	@GetMapping("/checkPwd")
	public String checkPwdView () {
		return "views/member/checkPwd";
	}
	
	// 정지 회원 안내 페이지 이동
	@GetMapping("/suspended")
	public String suspended(HttpSession session, Model model) {
		
		// 제재 안내 요청인지 확인
		if(!Boolean.TRUE.equals(session.getAttribute("suspendedNotice"))) {
			return "redirect:/home";
		}
		
		// 세션에 저장된 제재 정보 가져오기
		SanctionInfo sanctionInfo = (SanctionInfo)session.getAttribute("sanctionInfo");
		
		// 제재 정보를 화면에 전달
		model.addAttribute("sanctionInfo", sanctionInfo);
		
		// 사용한 제재 안내 정보 삭제
		session.removeAttribute("sanctionInfo");
		session.removeAttribute("suspendedNotice");
		
		// 제재 안내 페이지 이동
		return "views/member/suspended";
	}
	
	/** 회원 정보 수정 페이지 이동 및 접근 권한 검증
	 * @param session 로그인 회원 정보 및 비밀번호 확인 시각 조회
	 * @param model 닉네임 변경 가능 여부 및 다음 변경 가능일 전달
	 * @return 검증 결과에 따른 페이지 이동 경로
	 */
	@GetMapping("/update")
	public String update (HttpSession session, Model model) {
		// 로그인 여부 확인
		Member loginUser = (Member)session.getAttribute("loginUser");
		if(loginUser == null) {
			return "redirect:/member/login";
		}
		
		// 비밀번호 확인 여부 검증
		Long check = (Long)session.getAttribute("pwdVerifiedAt");
		String checkPwd = (String)session.getAttribute("verifiedPwd");
		if(check == null || checkPwd == null) {
			session.removeAttribute("pwdVerifiedAt");
			session.removeAttribute("verifiedPwd");
			return "redirect:/member/checkPwd";
		}
		
		// 비밀번호 확인 유효시간 검증 (10분)
		if((System.currentTimeMillis() - check) >= 600000) {
			// 인증 만료 시 기존 비밀번호 확인 기록 제거
			session.removeAttribute("pwdVerifiedAt");
			session.removeAttribute("verifiedPwd");
			return "redirect:/member/checkPwd";
		}
		
		Date nicknameUpdateDate = mService.findNicknameUpdateDate(loginUser.getMemberNo());
		boolean canChangeNickname = true;
		Date nextNicknameUpdateDate = null;
		
		// 닉네임 변경 이력이 있는 경우 변경 가능 여부 검증
		if(nicknameUpdateDate != null) {
			// 마지막 닉네임 변경 시각에 7일을 더하여 다음 변경 시각 계산
			long nextNicknameUpdateTime = nicknameUpdateDate.getTime() + (7L * 24 * 60 * 60 * 1000);
			
			// 변경 후 7일이 지나지 않은 경우 닉네임 변경 제한
			if(System.currentTimeMillis() < nextNicknameUpdateTime) {
				canChangeNickname = false;
				nextNicknameUpdateDate = new Date(nextNicknameUpdateTime);
			}
		}
		
		// 닉네임 변경 가능 여부 및 다음 변경 가능일을 화면에 전달
		model.addAttribute("canChangeNickname", canChangeNickname).addAttribute("nextNicknameUpdateDate", nextNicknameUpdateDate);
		
		// 모든 검증을 통과한 경우 회원 정보 수정 페이지 반환
		return "views/member/update";
	}
	
	/** 회원 기본 정보 수정
	 * 로그인 및 비밀번호 재확인 여부를 검증하고, 입력값의 유효성 검사와 변경 제한 검사를 거쳐 회원 정보를 수정한다.
	 * @param member 수정할 회원 정보
	 * @param emailId 이메일 아이디
	 * @param emailDomain 이메일 도메인
	 * @param session 로그인 및 인증 정보를 관리하는 세션
	 * @return 회원 정보 수정 완료 후 마이페이지로 redirect
	 * @throws MemberException 로그인 및 인증 실패, 입력값 오류, 변경 제한 위반, 중복된 회원 정보 또는 회원 정보 조회 및 수정 실패 시 발생
	 */
	@PostMapping("/update")
	public String update(@ModelAttribute Member member, @RequestParam("emailId") String emailId, @RequestParam("emailDomain") String emailDomain, HttpSession session) {
		// 로그인 여부 확인
		Member loginUser = (Member)session.getAttribute("loginUser");
		if(loginUser == null) throw new MemberException("로그인 후 이용해 주세요.", "UPDATE");
		
		// 비밀번호 재확인 여부 및 유효시간(10분) 검사
		Long pwdVerifiedAt = (Long)session.getAttribute("pwdVerifiedAt");
		String verifiedPwd = (String)session.getAttribute("verifiedPwd");
		if(pwdVerifiedAt == null || verifiedPwd == null || (System.currentTimeMillis() - pwdVerifiedAt) >= 600000) {
			session.removeAttribute("pwdVerifiedAt");
			session.removeAttribute("verifiedPwd");
			throw new MemberException("비밀번호를 다시 확인해 주세요.", "UPDATE");
		}
		
		// 로그인 회원의 번호를 기준으로 수정 대상 설정
		member.setMemberNo(loginUser.getMemberNo());
		
		// 변경 여부 확인을 위한 기존 회원 정보 조회
		Member originalMember = mService.findMemberByNo(member.getMemberNo());
		if(originalMember == null) throw new MemberException("회원 정보를 찾을 수 없습니다.", "UPDATE");
		if(!verifiedPwd.equals(originalMember.getMemberPwd())) {
			session.removeAttribute("pwdVerifiedAt");
			session.removeAttribute("verifiedPwd");
			throw new MemberException("비밀번호를 다시 확인해 주세요.", "UPDATE");
		}
		
		// 이름 유효성 검사 및 앞뒤 공백 제거
		if(member.getMemberName() == null || member.getMemberName().trim().isEmpty() || member.getMemberName().trim().startsWith("탈퇴한회원_")) throw new MemberException("유효하지 않은 이름입니다. 사용 가능한 이름을 입력해 주세요.", "UPDATE");
		member.setMemberName(member.getMemberName().trim());
		
		// 닉네임 유효성 검사 및 앞뒤 공백 제거
		if(member.getMemberNickName() == null || member.getMemberNickName().trim().length() < 2 || member.getMemberNickName().trim().length() > 10 || member.getMemberNickName().trim().startsWith("탈퇴한회원_")) throw new MemberException("유효하지 않은 닉네임입니다. 사용 가능한 닉네임을 2~10자로 입력해 주세요.", "UPDATE");
		member.setMemberNickName(member.getMemberNickName().trim());
		
		// 이메일 입력값 및 지원 도메인 검사
		if(emailId == null || emailId.trim().isEmpty()) throw new MemberException("이메일을 입력해 주세요.", "UPDATE");
		if(!"naver.com".equals(emailDomain) && !"gmail.com".equals(emailDomain) && !"hanmail.net".equals(emailDomain) && !"nate.com".equals(emailDomain)) throw new MemberException("지원하지 않는 도메인입니다.", "UPDATE");
		
		// 검증된 이메일 아이디와 도메인을 결합
		member.setMemberEmail(emailId.trim() + "@" + emailDomain);
		
		// 이메일이 변경된 경우에만 인증 여부 및 중복 검사
		if(!originalMember.getMemberEmail().equals(member.getMemberEmail())) {
			// 인증 완료된 이메일과 변경하려는 이메일의 일치 여부 확인
			String verifyEmail = (String)session.getAttribute("verifyEmail");
			if(verifyEmail == null || !member.getMemberEmail().equals(verifyEmail)) throw new MemberException("이메일 인증을 진행해 주세요.", "UPDATE");
			
			// 변경하려는 이메일의 중복 여부 확인
			HashMap<String, String> map  = new HashMap<>();
			map.put("column", "member_email");
			map.put("value", member.getMemberEmail());
			if(mService.checkValue(map) > 0) throw new MemberException("이미 사용 중인 이메일입니다.", "UPDATE");
		}
		
		// 닉네임이 변경된 경우에만 변경 제한 및 중복 검사
		if(!originalMember.getMemberNickName().equals(member.getMemberNickName())) {
			// 마지막 닉네임 변경 일시 조회
			Date nicknameUpdateDate = originalMember.getNicknameUpdateDate();
			
			// 닉네임 변경 이력이 있는 경우 7일 변경 제한 검사
			if(nicknameUpdateDate != null) {
				long nextNicknameUpdateTime = nicknameUpdateDate.getTime() + (7L * 24 * 60 * 60 * 1000);
				if(System.currentTimeMillis() < nextNicknameUpdateTime) throw new MemberException("닉네임은 7일에 한 번 변경할 수 있습니다.", "UPDATE");
			}
			
			// 변경하려는 닉네임의 중복 여부 확인
			HashMap<String, String> map = new HashMap<>();
			map.put("column", "member_nickname");
			map.put("value", member.getMemberNickName());
			if(mService.checkValue(map) > 0) throw new MemberException("이미 사용 중인 닉네임입니다.", "UPDATE");
		}
		
		// 회원정보 수정 시 본인 확인 당시의 비밀번호 해시값을 검증 조건으로 전달
		// 비밀번호 변경 목적이 아닌 WHERE절의 검증 용도로만 사용
		member.setMemberPwd(verifiedPwd);

		// 회원 기본 정보 수정 및 처리 결과 확인
		int result = mService.updateMember(member);
		if(result != 1) throw new MemberException("회원 정보 수정에 실패했습니다.", "UPDATE");
		
		// 수정된 회원 정보를 다시 조회하여 로그인 세션 갱신
		Member updatedMember = mService.findMemberByNo(member.getMemberNo());
		if(updatedMember == null) throw new MemberException("회원 정보를 불러오지 못했습니다. 다시 로그인해 주세요.", "UPDATE");
		session.setAttribute("loginUser", updatedMember);
		
		// 사용이 완료된 비밀번호 재확인 및 이메일 인증 관련 세션 정보 제거
		session.removeAttribute("pwdVerifiedAt");
		session.removeAttribute("verifiedPwd");
		session.removeAttribute("verifyEmail");
		session.removeAttribute("email");
		session.removeAttribute("random");
		session.removeAttribute("emailSentTime");
		
		// 회원 정보 수정 완료 후 마이페이지로 이동
		return "redirect:/member/mypage";
	}
	
	/** 비밀번호 변경 페이지 이동 및 접근 권한 검증
	 * 로그인 여부, 비밀번호 재확인 기록 및 유효시간을 검증한다.
	 * @param session 로그인 회원 정보 및 비밀번호 재확인 정보를 관리하는 세션
	 * @return 검증 결과에 따른 비밀번호 변경, 로그인 또는 본인 확인 페이지 경로
	 */
	@GetMapping("/changePwd")
	public String changePwd (HttpSession session) {
		// 로그인 여부 확인
		Member loginUser = (Member)session.getAttribute("loginUser");
		if(loginUser == null) {
			return "redirect:/member/login";
		}
		
		// 비밀번호 재확인 시각 및 확인 당시의 비밀번호 해시값 존재 여부 검증
		Long check = (Long)session.getAttribute("pwdVerifiedAt");
		String checkPwd = (String)session.getAttribute("verifiedPwd");
		// 인증 기록이 없는 경우
		if(check == null || checkPwd == null) {
			// 불완전한 인증 기록 제거 후 본인 확인 페이지로 이동
			session.removeAttribute("pwdVerifiedAt");
			session.removeAttribute("verifiedPwd");
			return "redirect:/member/checkPwd";
		}
		
		// 비밀번호 확인 유효시간 검증 (10분)
		if((System.currentTimeMillis() - check) >= 600000) {
			// 인증 만료 시 기존 비밀번호 확인 기록 제거
			session.removeAttribute("pwdVerifiedAt");
			session.removeAttribute("verifiedPwd");
			return "redirect:/member/checkPwd";
		}
		
		// 모든 검증을 통과한 경우 비밀번호 수정 페이지 반환
		return "views/member/changePwd";
	}
	
	/** 회원 탈퇴 페이지 이동
	 * @param session 로그인 회원 정보 확인
	 * @return 로그인 상태에 따른 회원 탈퇴 페이지 또는 로그인 페이지
	 */
	@GetMapping("/withdraw")
	public String withdraw (HttpSession session) {
		// 로그인 세션 확인
		Member loginUser = (Member)session.getAttribute("loginUser");
		
		// 비로그인 회원 접근 제한
		if(loginUser == null) return "redirect:/member/login";
		
		return "views/member/withdraw";
	}
	
	/** 회원 탈퇴 완료 페이지 이동 및 직접 접근 제한
	 * @param session 회원 탈퇴 성공 여부를 관리하는 세션
	 * @return 회원 탈퇴 완료 페이지 또는 메인 페이지 이동 경로
	 */
	@GetMapping("/withdrawResult")
	public String withdrawResultView (HttpSession session) {
		// 정상적인 회원 탈퇴 완료 요청인지 확인
		if(!Boolean.TRUE.equals(session.getAttribute("withdrawSuccess"))) return "redirect:/home";
		
		// 완료 페이지 중복 접근 방지를 위해 탈퇴 성공 기록 제거
		session.removeAttribute("withdrawSuccess");
		
		// 회원 탈퇴 완료 페이지 반환
		return "views/member/withdrawResult";
	}
	
	/**로그인 안내 페이지 이탈 시 기존 로그인 목적지 제거
	 * @param target 이동할 페이지 구분
	 * @param session 로그인 목적지 정보 관리
	 * @return 회원가입 또는 메인 페이지로 리다이렉트
	 */
	@GetMapping("/cancelLogin")
	public String cancelLoginRequired (@RequestParam("target") String target, HttpSession session) {
		// 기존 로그인 목적지 제거
		session.removeAttribute("beforeLoginURL");
		
		// 회원 가입 페이지 이동
		if("enroll".equals(target))	return "redirect:/member/enroll";
		
		// 메인 페이지 이동
		return "redirect:/home";
	}
	
	// 프로필 꾸미기 화면 이동
	@GetMapping("/profileCustomize")
	public String profileCustomizeView(HttpSession session, Model model) {
		Member loginUser = (Member)session.getAttribute("loginUser");
		if(loginUser == null) return "redirect:/common/loginRequired";
		model.addAttribute("gradeLabel", getGradeLabel(loginUser.getSeparateMem()));
		if("PHOTO".equals(loginUser.getProfileType())) {
			String profilePhotoUrl = sService.getImageUrl(loginUser.getProfileImage());
			model.addAttribute("profilePhotoUrl", profilePhotoUrl);
		}
		List<Badge> badges = mService.selectBadges(loginUser.getMemberNo());
		model.addAttribute("badges", badges);
		
		long memberDays = ChronoUnit.DAYS.between(loginUser.getEnrollDate().toLocalDate(), LocalDate.now());
		model.addAttribute("memberDays", memberDays+1);
		return "views/member/profileCustomize";
	}
}
