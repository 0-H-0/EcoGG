package semi.project.common.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import lombok.RequiredArgsConstructor;
import semi.project.common.config.interceptor.CheckAdminInterceptor;
import semi.project.common.config.interceptor.CheckMemberStatusInterceptor;
import semi.project.common.config.interceptor.VisitorInterceptor;

@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {

	@Value("${image.upload.path:${user.home}/Documents/EcoGG-upload/}")
	private String imageUploadPath;
	private final CheckMemberStatusInterceptor cmsInterceptor;

	@Override
	public void addResourceHandlers(ResourceHandlerRegistry registry) {
		String location = java.nio.file.Path.of(imageUploadPath).toAbsolutePath().normalize().toUri().toString();
		registry.addResourceHandler("/product-images/**").addResourceLocations(location);
	}

    // 관리자 접근 제한
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
    	
    	// 회원의 현재 상태 확인
    	registry.addInterceptor(cmsInterceptor)
    			.addPathPatterns("/**")
    			.excludePathPatterns("/css/**", "/js/**", "/images/**", "/img/**", "/product-images/**"
    								 , "/favicon.ico", "/error").order(0);
    	
    	// 기존 관리자 권한 확인
        registry.addInterceptor(new CheckAdminInterceptor())
                .addPathPatterns("/admin/**");
        
        // 방문자 기록 추가
        registry.addInterceptor(new VisitorInterceptor())
        		.addPathPatterns("/home");
    }
}
