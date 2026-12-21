package semi.project.practice.model.vo;

import java.sql.Date;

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
public class Practice {

	private int practiceNo;
	private int displayNo; // DB와 다른 실천기록 번호
	private	int activityNo;
	private	int memberNo;
	private	double practiceCount; //1.5km, 2.5kg 처럼 소수점 단위를 사용할지 몰라서 double 이용.
	private	Date practiceDate;
	private	int practicePoint;
	private String practiceStatus;
	
	// 일괄 등록 정보
	private Integer practiceBatchNo;
	private String practiceMemo;
	
	// 달력 상세조회용 등록 시간
	private String practiceTime;
	
	//ACTIVITY 테이블 JOIN 조회용
	private String activityCategory;
	private String activityUnit;
	
	// 일별 적립 포인트 그래프용
	private String practiceDay;
}
