package semi.project.common.config.interceptor;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import semi.project.member.model.vo.Member;

public class VisitorInterceptor implements HandlerInterceptor {
	
	private static final Path LOG_PATH = Path.of("logs", "visitor", "visitor.log");
	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
			throws Exception {
		
		HttpSession session = request.getSession(false);
		
		if(session == null || session.getAttribute("loginUser") == null) {
			
			return true;
		}
		
		Member loginUser = (Member)session.getAttribute("loginUser");
		
		if("Y".equals(loginUser.getSeparateMem()) 
			|| !"ACTIVE".equals(loginUser.getMemberStatus())) {
			return true;
		}
		
		String today = LocalDateTime.now(ZoneId.of("Asia/Seoul"))
					   .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
		
		int memberNo = loginUser.getMemberNo();
		
		String log = today + " " + memberNo + System.lineSeparator();
		
		try {
			synchronized(VisitorInterceptor.class) {
				
				Files.createDirectories(LOG_PATH.getParent());
				
				Files.writeString(
					LOG_PATH,
					log,
					StandardOpenOption.CREATE,
					StandardOpenOption.APPEND
				);
			}
		} catch(IOException e) {
			e.printStackTrace();
		}
		
		return true;
	}
}
