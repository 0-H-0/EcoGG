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
public class PrivateInquiry {
    private String inquiryId;
    private int memberNo;
    private String memberNickname;
    private String title;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<PrivateInquiryMessage> messages = new ArrayList<>();
}