package semi.project.admin.controller;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashMap;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import lombok.RequiredArgsConstructor;
import semi.project.admin.model.service.AdminService;

@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {
	
	private final AdminService aService;
	private static final Path LOG_PATH = Path.of("logs", "visitor", "visitor.log");
	
	@GetMapping("/home")
	public String moveToMainAdmin(Model model) {
		// 회원 수 전체 조회
		int memberCount = aService.getMemberCount();
		model.addAttribute("memberCount", memberCount);
		
		// 게시글 수 전체 조회
		int boardCount = aService.getBoardCount();
		model.addAttribute("boardCount", boardCount);
		
		// 댓글 수 전체 조회
		int replyCount = aService.getReplyCount();
		model.addAttribute("replyCount", replyCount);
		
		// 오늘 방문자 수 조회
		int todayCount = getTodayVisitorCount();
		model.addAttribute("todayCount", todayCount);
		
		// 최근7일 방문자 수 조회
		Map<String, Set<String>> weeklyVisitors = getWeeklyVisitors();
		
		List<String> visitorLabels = new ArrayList<>();
		List<Integer> visitorCounts = new ArrayList<>();
		
		LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));
		
		DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MM/dd");
		
		for(int i = 6; i >= 0; i--) {
			LocalDate date = today.minusDays(i);
			
			visitorLabels.add(date.format(formatter));
			visitorCounts.add(
					weeklyVisitors.getOrDefault(
							date.toString(), Set.of()).size());
		}
		
		model.addAttribute("visitorLabels", visitorLabels);
		model.addAttribute("visitorCounts", visitorCounts);
		return "views/admin/admin";
	}
	
	private int getTodayVisitorCount() {
		
		String today = LocalDate.now(ZoneId.of("Asia/Seoul")).toString();
		
		Set<String> visitors = new HashSet<>();
		
		if(Files.exists(LOG_PATH)) {
			try {
				for(String line : Files.readAllLines(LOG_PATH)) {
					
					String[] data = line.trim().split("\\s+");
					
					if(data.length == 2 && today.equals(data[0])) {
						visitors.add(data[1]);
					}
				}
			} catch (IOException e) {
				e.printStackTrace();
			}
		}
		return visitors.size();
	}
	private Map<String, Set<String>> getWeeklyVisitors() {

	    Map<String, Set<String>> weeklyVisitors = new HashMap<>();

	    LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));

	    // 최근 7일 날짜 생성
	    for(int i = 6; i >= 0; i--) {

	        String date = today.minusDays(i).toString();

	        weeklyVisitors.put(date, new HashSet<>());
	    }

	    // 로그 파일 읽기
	    if(Files.exists(LOG_PATH)) {
	        try {
	            for(String line : Files.readAllLines(LOG_PATH)) {

	                String[] data = line.trim().split("\\s+");

	                if(data.length == 2
	                        && weeklyVisitors.containsKey(data[0])) {

	                    weeklyVisitors.get(data[0]).add(data[1]);
	                }
	            }

	        } catch(IOException e) {
	            e.printStackTrace();
	        }
	    }

	    return weeklyVisitors;
	}
	
	@GetMapping("/member-management")
	public String memberManagement() {
		return "views/admin/member-management";
	}
	
	
}
