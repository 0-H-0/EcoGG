package semi.project.community.model.vo;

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


public class Reply {
	
	private int replyNo;
	private Integer memberNo;
	private int boardNo;
	private Date createDate;
	private Date updateDate;
	private String replyContent;
	private String replyStatus;
	
	private String memberNickname;
	
	// 관리자 댓글 관리 조회용
	private String boardTitle;
	private int categoryNo;
	private String categoryName; 
	

}
