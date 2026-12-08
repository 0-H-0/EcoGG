package semi.project.admin.model.vo;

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
public class WithdrawMember {
	
	private int memberNo;
	private String memberName;
	private String memberId;
	private LocalDateTime withdrawDate;
	private LocalDateTime deleteDate;
	private String deleteStatus; 
}
