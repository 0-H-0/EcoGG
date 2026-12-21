package semi.project;

import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import lombok.RequiredArgsConstructor;
import semi.project.admin.model.service.AdminService;
import semi.project.community.model.service.CommunityService;
import semi.project.community.model.vo.Board;

@Controller
@RequiredArgsConstructor
public class HomeController {
	
	private final CommunityService cService;
	private final AdminService aService;
	
	@GetMapping("/home")
	public String goHome (Model	model) {
		
		// 전체 회원 수 조회
		int memberCount = aService.getMemberCount();
		
		// 홈페이지에 회원 수 전달
		model.addAttribute("memberCount", memberCount);
		
		// 분야별 실천 건수 조회
		List<Integer> activityCounts = aService.getActivityCounts();
		
		// 홈페이지에 분야별 실천 건수 전달
		model.addAttribute("activityCounts", activityCounts);
		
		return "views/home";
	}
	
//	// Http 에러 강제발생 메소드
//	@GetMapping("/testError")
//	public void testError() {
//		throw new ResponseStatusException(HttpStatus.I_AM_A_TEAPOT);
//	}
	
	@ResponseBody
	@GetMapping("/home/community")
	public List<Board> boardList (@RequestParam(value = "page", defaultValue = "1") int page){
		if(page <1) page = 1;
		return cService.selectBoardList(null, page, "title", null, null);
	}
	
}
