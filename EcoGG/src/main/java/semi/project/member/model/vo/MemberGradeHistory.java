package semi.project.member.model.vo;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString
public class MemberGradeHistory {
	private int historyNo;					// 등급 평가 이력 번호
	private int memberNo;					// 회원 번호
	private int memberGrade;				// 평가 기간의 회원 등급
	private LocalDateTime startDate;		// 등급 평가 기간 시작 일시
	private LocalDateTime endDate;			// 등급 평가 기간 만료 일시
	private LocalDateTime completedDate;	// 실제 등급 평가 완료 일시
	private Integer evaluationPoint;		// 평가 완료 시 확정된 평가 포인트
	private String evaluationResult;		// 등급 평가 결과(승급, 유지, 하락)
}
