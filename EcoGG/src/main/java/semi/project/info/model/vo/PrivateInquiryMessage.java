package semi.project.info.model.vo;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class PrivateInquiryMessage {
    private int senderMemberNo;
    private String senderNickname;
    private boolean admin;
    private String content;
    private LocalDateTime createdAt;
    private List<PrivateInquiryAttachment> attachments = new ArrayList<>();
}
