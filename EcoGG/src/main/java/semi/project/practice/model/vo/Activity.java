package semi.project.practice.model.vo;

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
public class Activity {
	
	private int activityNo;
	private String activityCategory;
	private int activityPoint;
	private String activityUnit;
	
	// 일일 적립 한도 및 당일 실천활동 정보
	private double dailyLimit;
	private int dailyMaxPoint;
	private double dailyCount;
	private int dailyPoint;
	private int dailyRemainingPoint;
}
