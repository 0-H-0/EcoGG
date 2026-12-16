package semi.project.community.model.vo;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CommunityReport {

    // 신고 대상 정보
    private String reportType;
    private int boardNo;
    private Integer replyNo;
    private Integer targetMemberNo;

    // 신고 회원 및 신고 내용
    private int reporterNo;
    private String reportReason;
    private String reportDetail;

    // 신고 당시 게시글, 댓글 내용
    private String targetTitle;
    private String targetContent;

    // 신고 접수 및 처리 정보
    private String reportDate;
    private String reportStatus;
    private String processedDate;
    private Integer processedBy;
    private String processReason;
}