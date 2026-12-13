package semi.project;

import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import lombok.RequiredArgsConstructor;
import semi.project.community.model.service.CommunityService;
import semi.project.community.model.vo.Board;

@Controller
@RequiredArgsConstructor
public class HomeController {
	
	private final CommunityService cService;
	
	@GetMapping("/home")
	public String goHome () {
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
