package semi.project.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.beans.factory.annotation.Value;

import semi.project.common.config.interceptor.CheckAdminInterceptor;
import semi.project.common.config.interceptor.VisitorInterceptor;

@Configuration
public class WebConfig implements WebMvcConfigurer {

	@Value("${image.upload.path:${user.home}/Documents/EcoGG-upload/}")
	private String imageUploadPath;

	@Override
	public void addResourceHandlers(ResourceHandlerRegistry registry) {
		String location = java.nio.file.Path.of(imageUploadPath).toAbsolutePath().normalize().toUri().toString();
		registry.addResourceHandler("/product-images/**").addResourceLocations(location);
	}

    // 관리자 접근 제한
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
    	
    	// 기존 관리자 권한 확인
        registry.addInterceptor(new CheckAdminInterceptor())
                .addPathPatterns("/admin/**");
        
        // 방문자 기록 추가
        registry.addInterceptor(new VisitorInterceptor())
        		.addPathPatterns("/home");
    }
}
