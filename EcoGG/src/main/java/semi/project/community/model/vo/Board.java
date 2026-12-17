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
public class Board {

    private int boardNo;
    private Integer memberNo;
    private int categoryNo;

    private String boardTitle;
    private String boardContent;

    private Date createDate;
    private Date updateDate;

    private int boardCount;
    private String boardRegion;
    private String boardStatus;
    private String shareStatus;
    private Integer pinnedReplyNo;
    private String boardContentType;

    
    private String memberNickname; // JOIN으로 가져오는 추가 정보
    private String representativeBadgeImage; // 작성자가 장착한 명예 뱃지 이미지
    private String categoryName;

    private int replyCount; // 댓글 및 좋아요 수
    private int likeCount;
    private Integer reportCount; // 신고 횟수
    private int attachmentCount;
    private int photoCount;
    private Integer firstPhotoNo;
    private String firstPhotoRename;
    private String authorProfileType;
    private String authorProfileImage;
    private Integer authorProfileBorder;
    private String authorSeparateMem; // 작성자 회원 등급 (관리자 Y / 일반 회원 1~5)
}
