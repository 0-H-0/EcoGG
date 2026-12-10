package semi.project.community.model.vo;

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
public class BoardSearch {      // 목록으로 돌아갈때 이전 페이지에 대한 값 기록

    private int page = 1;
    private Integer listCategoryNo;
    private String condition;
    private String keyword;
    private String region;

}