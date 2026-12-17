package semi.project.member.scheduler;

import java.util.List;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import semi.project.member.service.MemberGradeService;

@Component
@RequiredArgsConstructor
public class MemberGradeScheduler {

	private final MemberGradeService gService;
	
	// 매분 회원 등급 평가 대상 확인
	@Scheduled(cron = "0 * * * * *")
	public void evaluateExpiredGrades() {
		List<Integer> memberNos = gService.selectExpiredGradeMembers();
		for(Integer memberNo : memberNos) {
			try {
				gService.evaluateGrade(memberNo);
			} catch(RuntimeException e) {
				System.err.println("회원 등급 평가 실패 - 회원 번호: " + memberNo);
				e.printStackTrace();
			}
		}
	}
	
}
