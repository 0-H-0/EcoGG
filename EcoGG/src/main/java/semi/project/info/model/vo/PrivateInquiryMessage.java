package semi.project.info.model.vo;

import java.time.LocalDateTime;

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
}