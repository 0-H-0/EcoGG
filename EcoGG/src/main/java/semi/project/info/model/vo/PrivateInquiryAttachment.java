package semi.project.info.model.vo;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class PrivateInquiryAttachment {
    private String originalName;
    private String s3Key;
    private String contentType;
    private long size;
    private String downloadUrl;
    private String previewUrl;
}
