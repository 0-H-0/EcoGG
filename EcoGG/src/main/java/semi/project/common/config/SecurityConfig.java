package semi.project.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.http.HttpMethod;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

@Configuration
public class SecurityConfig {

	@Bean
	public SecurityFilterChain filterChain(HttpSecurity http) {
		http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
			.csrf(csrf -> csrf.requireCsrfProtectionMatcher(
				PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/admin/product/delete")));
		return http.build();
	}
	
	@Bean
	public BCryptPasswordEncoder getPasswordEncoder () {
		return new BCryptPasswordEncoder();
	}
	
}
