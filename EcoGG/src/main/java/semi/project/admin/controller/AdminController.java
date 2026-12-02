package semi.project.admin.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import lombok.RequiredArgsConstructor;
import semi.project.admin.model.service.AdminService;
import semi.project.community.model.service.CommunityService;
import semi.project.member.service.MemberService;

@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {
	
	private final AdminService aService;
	
	@GetMapping("/home")
	public String moveToMainAdmin(Model model) {
		// 회원 수 전체 조회
		int memberCount = aService.getMemberCount();
		model.addAttribute("memberCount", memberCount);
		
		// 게시글 수 전체 조회
		int boardCount = aService.getBoardCount();
		model.addAttribute("boardCount", boardCount);
		
		// 리플 수 전체 조회
		int replyCount = aService.getReplyCount();
		model.addAttribute("replyCount", replyCount);
		
		
		return "views/admin/admin";
	}
	
	@GetMapping("/member-management")
	public String memberManagement() {
		return "views/admin/member-management";
	}
	
	
}
