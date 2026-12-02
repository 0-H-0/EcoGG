package semi.project.common.config.interceptor;

import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import semi.project.member.model.vo.Member;

public class VisitorInterceptor implements HandlerInterceptor {
	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
			throws Exception {
		
		HttpSession session = request.getSession(false);
		
		if(session == null || session.getAttribute("loginUser") == null) {
			
			return true;
		}
		
		Member loginUser = (Member)session.getAttribute("loginUser");
		
		if("Y".equals(loginUser))
	}
}
