package semi.project.member.model.vo;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SanctionInfo {
	
	private int sanctionNo; 
	private int memberNo;
	private String reasonName;
	private LocalDateTime startDate;
	private LocalDateTime endDate;
}
