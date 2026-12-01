
package semi.project.common.config;

import java.nio.file.Paths;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import semi.project.common.config.interceptor.CheckAdminInterceptor;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Value("${image.upload.path}")
    private String imageUploadPath;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {

        String resourceLocation =
                Paths.get(imageUploadPath).toUri().toString();

        if (!resourceLocation.endsWith("/")) {
            resourceLocation += "/";
        }

        registry.addResourceHandler("/community/images/**")
                .addResourceLocations(resourceLocation);
    }
    
    //관리자 접근 제한
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
    	registry.addInterceptor(new CheckAdminInterceptor()).addPathPatterns("/admin/**");
    }
}
