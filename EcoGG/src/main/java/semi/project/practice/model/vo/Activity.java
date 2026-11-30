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
}
