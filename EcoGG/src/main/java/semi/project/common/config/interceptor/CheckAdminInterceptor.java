package semi.project.common.config.interceptor;

import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import semi.project.member.model.vo.Member;

public class CheckAdminInterceptor implements HandlerInterceptor{
	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
			throws Exception {
		
		HttpSession session = request.getSession(false);
		
		// 로그인 여부 및 회원 객체 확인
		if(session == null || !(session.getAttribute("loginUser") instanceof Member loginUser)) {
			
			response.sendError(401, "로그인이 필요합니다.");
			
			return false;
		
		}
	
	if(!"Y".equals(loginUser.getSeparateMem())) {
		response.sendError(403, "관리자만 접근 가능합니다.");
		return false;
	}
	
	if(!"ACTIVE".equals(loginUser.getMemberStatus())) {
		response.sendError(403,"접근할 수 없는 계정입니다.");
		return false;
	}
	
	return true;
	}
}
