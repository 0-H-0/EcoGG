package semi.project.community.model.vo;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@ToString
public class BoardImage {
	private int imageNo;
	private int boardNo;
	private String imageOrigin;
	private String imageRename;
	private String imagePath;
	private String imageUrl;
	private Long imageSize;
	private String imageHash;
}
