package semi.project.common.config.interceptor;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import semi.project.member.model.vo.Member;
import semi.project.member.model.vo.SanctionInfo;
import semi.project.member.service.MemberService;

@Component
@RequiredArgsConstructor
public class CheckMemberStatusInterceptor  implements HandlerInterceptor{
	
	private final MemberService mService;
	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
			throws Exception {
		
		// 1. 기존 세션 가져오기
		HttpSession session = request.getSession(false);
		
		// 2. 세션이 없으면 통과
		if(session == null) {
			return true;
		}
		
		// 3. 로그인 회원 정보 가져오기
		Member loginUser = (Member)session.getAttribute("loginUser");
		
		// 4. 비로그인 회원이면 통과
		if(loginUser == null) {
			return true;
		}
		
		// 5. DB에서 현재 회원 상태 조회
		Member dbMember = mService.getMemberSessionInfo(loginUser.getMemberNo());
		String memberStatus = dbMember == null ? null : dbMember.getMemberStatus();
		
		// 6. 정지 회원 처리
		if("SUSPENDED".equals(memberStatus)) {
			
			// 일반 브라우저 페이지 이동 여부 확인
			boolean pageRequest = "GET".equals(request.getMethod())
					&& "navigate".equals(request.getHeader("Sec-Fetch-Mode"));
			
			// 제재 정보 조회
			SanctionInfo sanctionInfo = pageRequest ? mService.getSanctionInfo(loginUser.getMemberNo())
										: null;
			
			// 기존 로그인 세션 종료
			session.invalidate();
			
			if(pageRequest) {
				
				// 새로운 비로그인 세션 생선
				HttpSession newSession = request.getSession(true);
				
				// 제재 안내 정보 임시 저장
				newSession.setAttribute("sanctionInfo", sanctionInfo);
				newSession.setAttribute("suspendedNotice", true);
				
				// 제재 안내 페이지 이동
				response.sendRedirect(request.getContextPath() + "/member/suspended");
			} else {
				
				// AJAX 및 기타 요청 접근 차단
				response.sendError(HttpServletResponse.SC_FORBIDDEN,
						"서비스 이용 제한된 계정입니다.");
			}
			
			return false;
		}

		
		// 7. 정상 회원이 아니면 접근 차단
		if(!"ACTIVE".equals(memberStatus)) {
			
			// 기존 로그인 세션 종료
			session.invalidate();
			
			// 접근 차단
			response.sendError(HttpServletResponse.SC_FORBIDDEN,"접근 할 수 없는 계정입니다.");
			
			return false;
		}
		
		// 정상 회원의 최신 회원 정보를 로그인 세션에 반영
		loginUser.setMemberStatus(dbMember.getMemberStatus());
		loginUser.setSeparateMem(dbMember.getSeparateMem());
		loginUser.setProfileBorder(dbMember.getProfileBorder());
		session.setAttribute("loginUser", loginUser);
		
		// 8. 정상이면 통과
		return true;
		
		
	}

}
