package semi.project.admin.scheduler;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import semi.project.admin.model.service.AdminService;

@Component
@RequiredArgsConstructor
public class SanctionScheduler {
	
	private final AdminService aService;
	
	// 정지 기간 만료 회원 자동 해제
	@Scheduled(fixedDelay = 60000)
	public void releaseExpiredMembers() {
		
		aService.releaseExpiredMembers();
	}
	

}
