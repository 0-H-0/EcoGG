package semi.project.admin.controller;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import lombok.RequiredArgsConstructor;
import semi.project.admin.model.service.AdminService;
import semi.project.community.model.vo.Board;
import semi.project.info.model.service.PrivateInquiryService;
import semi.project.info.model.vo.PrivateInquiry;
import semi.project.member.model.vo.Member;

@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {
	
	private final AdminService aService;
	private final PrivateInquiryService piService;
	private static final Path LOG_PATH = Path.of("logs", "visitor", "visitor.log");
	
	@GetMapping("/home")
	public String moveToMainAdmin(Model model) throws IOException {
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
		
		// 최근 7일 방문자 합계
		int totalVisitors = 0;
		
		for(int count : visitorCounts) {
			totalVisitors += count;
		}
		
		// 일평균 방문자 수 계산
		double averageVisitors = totalVisitors / 7.0;
		
		// 소수점 첫째 자리까지 반올림
		averageVisitors = Math.round(averageVisitors * 10) / 10.0;
		
		// HTML로 일평균 방문자 수 전달
		model.addAttribute("averageVisitors", averageVisitors);
		
		// 주평균 방문자 수
		double weeklyAverageVisitors = getWeeklyAverageVisitors();
		
		// HTMl로 주평균 방문자 수 전달
		model.addAttribute("weeklyAverageVisitors", weeklyAverageVisitors);
		
		// 최신 공지사항 5개 조회
		List<Board> noticeList = aService.selectRecentNoticeList();
		
		// 공지사항 목록 화면에 전단
		model.addAttribute("noticeList", noticeList);
		
		// 최신 문의내역 5개 조회
		List<PrivateInquiry> inquiryList = piService.findAll()
				.stream()
				.sorted(Comparator.comparing(PrivateInquiry::getCreatedAt).reversed())
				.limit(5)
				.toList();
		
		// 문의내역 목록 화면에 전달
		model.addAttribute("inquiryList", inquiryList);
		
		return "views/admin/admin";
	}
	
	private int getTodayVisitorCount() {
		
		String today = LocalDate.now(ZoneId.of("Asia/Seoul")).toString();
		
		Set<String> visitors = new HashSet<>();
		
		if(Files.exists(LOG_PATH)) {
			try {
				for(String line : Files.readAllLines(LOG_PATH)) {
					
					String[] data = line.trim().split("\\s+");
					
					if(data.length == 3 && today.equals(data[0])) {
						visitors.add(data[2]);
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

	                if(data.length == 3
	                        && weeklyVisitors.containsKey(data[0])) {

	                    weeklyVisitors.get(data[0]).add(data[2]);
	                }
	            }

	        } catch(IOException e) {
	            e.printStackTrace();
	        }
	    }

	    return weeklyVisitors;
	}
	
	// 최근 4주 주평균 방문자 수 조회
	private double getWeeklyAverageVisitors() {
		
		Map<String, Set<String>> monthlyVisitors = new HashMap<>();
		
		LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));
		
		//최근 28일 날짜 생성
		for(int i = 27; i >= 0; i--) {
			String date = today.minusDays(i).toString();
			
			monthlyVisitors.put(date, new HashSet<>());
		}
		
		// 로그 파일 읽기
		if(Files.exists(LOG_PATH)) { 
			try {
				for(String line : Files.readAllLines(LOG_PATH)) {
					
					String[] data = line.trim().split("\\s+");
					
					if(data.length == 3 && monthlyVisitors.containsKey(data[0])) {
						monthlyVisitors.get(data[0]).add(data[2]);
					}
				}
			} catch (IOException e) {
				e.printStackTrace();
			}
		}
		
		// 최근 28일 방문자 합계
		int totalVisitors = 0;
		
		for(Set<String> visitors : monthlyVisitors.values()) {
			totalVisitors += visitors.size();
		}
		
		// 최근 4주 평균 계산
		double weeklyAverage = totalVisitors / 4.0;
		
		// 소수점 첫째 자리까지 반올림
		return Math.round(weeklyAverage * 10) / 10.0; 
	}
	
	@GetMapping("/member-management")
	public String memberManagement(Model model) {
		
		// 전체 회원 수 조회
		int memberCount = aService.getMemberCount();
		
		// 전체 회원 수 화면에 전달
		model.addAttribute("memberCount", memberCount);
		
		// 오늘 방문 회원 수 조회
		int todayCount = getTodayVisitorCount();
		
		// 오늘 방문 회원 수 화면에 전달
		model.addAttribute("todayCount", todayCount);
		
		// 오늘 가입 회원 수 조회
		int todayJoinCount = aService.getTodayJoinMemberCount();
		
		// 오늘 가입 회원 수 화면에 전달
		model.addAttribute("todayJoinCount", todayJoinCount);
		
		// 정지 회원 수 조회
		int stopMemberCount = aService.getStopMemberCount();
		
		// 정지 회원 수 화면에 전달
		model.addAttribute("stopMemberCount", stopMemberCount);
		
		// 전체 회원 목록 조회
		List<Member> memberList = aService.getMemberList();
		
		// 전체 회원 목록 화면에 전달
		model.addAttribute("memberList", memberList);
		
		return "views/admin/member-management";
	}
	
	
}
