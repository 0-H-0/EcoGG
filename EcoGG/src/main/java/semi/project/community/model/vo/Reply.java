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
	
	private Integer parentReplyNo; // 부모 댓글 번호 
	private String secretStatus;   // 비밀 댓글 여부
	private int childReplyCount; // 해당 댓글의 답글 개수
	private String editedStatus; // 댓글 수정 여부
	
	private String memberNickname;
	private String representativeBadgeImage; // 댓글 작성자가 장착한 명예 뱃지 이미지
	
	// 관리자 댓글 관리 조회용
	private String boardTitle;
	private int categoryNo;
	private Integer reportCount; // 신고 횟수
	private String categoryName; 
	

}
