package semi.project.member.model.vo;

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
public class Badge {
	private int badgeNo;					// 뱃지 번호
	private String badgeName;				// 뱃지 이름
	private String badgeImage;				// 뱃지 이미지
	private String badgeDescription;		// 뱃지 설명
	private String conditionType;			// 획득 조건 유형
	private int conditionValue;			// 획득 조건 기준값
	private String conditionDescription;	// 획득 조건 설명
	private String isHidden;				// 히든 뱃지 여부
	private boolean owned;				// 회원의 뱃지 획득 여부
}
