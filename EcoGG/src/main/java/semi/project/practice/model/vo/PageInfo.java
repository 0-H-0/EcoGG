package semi.project.practice.model.vo;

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
public class PageInfo {
	
	private int currentPage; //현재 페이지
	private int listCount; //전체 실천기록 수
	private int pageLimit; //한 번에 표시할 페이지 번호 수
	private int maxPage; // 마지막 페이지 번호
	private int startPage; //페이지 버튼 시작 번호
	private int endPage; //페이지 버튼 끝 번호
	private int boardLimit; //한 페이지에 표시할 기록 수

}
