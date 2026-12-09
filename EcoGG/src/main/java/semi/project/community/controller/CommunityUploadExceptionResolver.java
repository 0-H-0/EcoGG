package semi.project.community.controller;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CommunityUploadExceptionResolver 
		implements HandlerExceptionResolver{
	
	@Override
	public ModelAndView resolveException(
			HttpServletRequest request,
			HttpServletResponse response,
			Object handler,
			Exception ex) {
		
		// 요청 경로 확인
		String path = request.getRequestURI()
				.substring(request.getContextPath().length());
		
		// 커뮤니티 등록 후 수정 요청만 처리
		if (!"POST".equals(request.getMethod())
				|| (!"/community/insert".equals(path)
				&& !"/community/update".equals(path))) {
			
			return null;
			
		}
		
		// 업로드 용량 초과 예외 처리
		if (!(ex instanceof MaxUploadSizeExceededException)) {
			
			return null;
		}
		
		// 용량 초과 안내 화면
		ModelAndView mav =
				new ModelAndView("community-upload-error");
		
		mav.setStatus(HttpStatus.CONTENT_TOO_LARGE);
		
		mav.addObject("message",
		        "이미지는 최대 10개, 한 장당 5MB, 기존 이미지를 포함하여 전체 40MB 이하로 첨부해주세요.");
		
		return mav;
		
	}
	
}
