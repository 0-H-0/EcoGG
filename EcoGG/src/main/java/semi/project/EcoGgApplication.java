package semi.project;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication

// 자동 실행 기능 활성화 어노테이션
@EnableScheduling

public class EcoGgApplication {

	public static void main(String[] args) {
		SpringApplication.run(EcoGgApplication.class, args);
	}

}
