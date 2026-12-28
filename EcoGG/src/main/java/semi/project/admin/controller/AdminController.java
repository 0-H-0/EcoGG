package semi.project.admin.controller;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import semi.project.admin.model.service.AdminService;
import semi.project.admin.model.vo.SanctionReason;
import semi.project.admin.model.vo.WithdrawMember;
import semi.project.community.model.vo.Board;
import semi.project.community.model.vo.CommunityReport;
import semi.project.community.model.vo.Reply;
import semi.project.community.util.CommunityHtmlSanitizer;
import semi.project.info.model.service.PrivateInquiryService;
import semi.project.info.model.vo.PrivateInquiry;
import semi.project.member.model.vo.Member;
import semi.project.practice.common.Pagination;
import semi.project.practice.model.vo.PageInfo;
import semi.project.common.service.S3Service;
import semi.project.product.model.vo.Product;
import semi.project.product.service.ProductService;
import software.amazon.awssdk.core.exception.SdkException;

@Slf4j
@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {
	
	private final AdminService aService;
	private final PrivateInquiryService piService;
	private final ProductService productService;
	private final S3Service s3Service;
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
		
		// 신고 통계 조회 및 예외 처리
		try {
			
			// 전체 신고 목록 조회
			List<CommunityReport> reportList = aService.getAdminReportList();
	
			// 전체 신고 접수 수 계산
			int reportCount = reportList.size();
	
			// 미처리 신고 건수 계산
			int pendingReportCount = (int) reportList.stream()
			        .filter(report -> "PENDING".equals(report.getReportStatus()))
			        .count();
	
			// 신고 통계 데이터 전달
			model.addAttribute("reportCount", reportCount);
			model.addAttribute("pendingReportCount", pendingReportCount);
			
			// 정상 조회 상태 전달
			model.addAttribute("reportLoadFailed", false);
		
		} catch(SdkException e) {
			
			// S3 조회 실패 로그 기록
			log.error("대시보드 신고 통계 조회 실패", e);
			
			// 신고 조회 실패 상태 전달
			model.addAttribute("reportLoadFailed", true);
		}
		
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
		
		// 환경 보호 활동 그래프 항목명
		List<String> activityLabels = List.of(
				"교통·에너지 절약",
				"친환경 생활 실천",
				"자원순환·환경보호"
		);
		
		// 카테고리별 전체 실천 건수 조회
		List<Integer> activityCounts = aService.getActivityCounts();
		
		// 전체 누적 실천 건수 계산
		int totalActivityCount = 0;
		
		for(int count : activityCounts) {
			totalActivityCount += count;
		}
		
		// 환경 보호 활동 통계 HTML로 전달
		model.addAttribute("activityLabels", activityLabels);
		model.addAttribute("activityCounts", activityCounts);
		model.addAttribute("totalActivityCount", totalActivityCount);
		
		// 최신 공지사항 5개 조회
		List<Board> noticeList = aService.selectRecentNoticeList();
		
		// 공지사항 목록 화면에 전달
		model.addAttribute("noticeList", noticeList);
		
		// 최신 문의내역 조회 및 예외 처리
		try {
			
			// 최신 문의내역 5개 조회
			List<PrivateInquiry> inquiryList = piService.findAll()
					.stream()
					.sorted(Comparator.comparing(PrivateInquiry::getCreatedAt).reversed())
					.limit(5)
					.toList();
			
			// 문의내역 목록 화면에 전달
			model.addAttribute("inquiryList", inquiryList);
			
			// 정상 조회 상태 전달
			model.addAttribute("inquiryLoadFailed", false);
		
		} catch(SdkException | IOException | tools.jackson.core.JacksonException e) {
			
			// 문의내역 조회 실패 로그 기록
			log.error("대시보드 문의내역 조회 실패", e);
			
			// 빈 문의 목록 전달
			model.addAttribute("inquiryList", List.of());
			
			//문의내역 조회 실패 상태 전달
			model.addAttribute("inquiryLoadFailed", true);
		}
		
		return "views/admin/admin";
	}
	
	// 오늘 방문자 수 조회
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
	public String memberManagement(@RequestParam(value = "memberNo", required = false) Integer memberNo,
								   Model model) {
		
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
		
		// 정지 사유 전체 조회
		List<SanctionReason> reasonList = aService.getSanctionReasonList();
		
		// 정지 사유 전체 조회 화면에 전달
		model.addAttribute("reasonList", reasonList);
		
		// 신고 관리에서 전달받은 대상 회원 번호
		model.addAttribute("searchMemberNo", memberNo);
		
		return "views/admin/member-management";
	}
	
	// 신고 대상 회원 현재 상태 조회
	@GetMapping("/member-status/{memberNo}")
	@ResponseBody
	public ResponseEntity<Map<String, String>> getReportMemberStatus(@PathVariable("memberNo") int memberNo) {
		
		// 회원번호 검증
		if(memberNo <= 0) {
			return ResponseEntity.badRequest().build();
		}
		
		// 대상 회원 정보 조회
		Member member = aService.getReportMemberStatus(memberNo);
		
		// 회원 정보가 없는 경우
		if(member == null) {
			return ResponseEntity.notFound().build();
		}
		
		// 필요한 정보만 반환
		Map<String, String> result = new HashMap<>();
		
		result.put("memberStatus", member.getMemberStatus());
		result.put("separateMem", member.getSeparateMem());
		
		return ResponseEntity.ok(result);
	}
	
	// 회원 정지
	@PostMapping("/suspend-member")
	@ResponseBody
	public int suspendMember(@RequestParam("memberNo") int memberNo,
							 @RequestParam("reasonNo") int reasonNo,
							 @RequestParam("sanctionDays") int sanctionDays) {
		
		// 회원 번호 및 정지 사유 번호 검증
		if(memberNo <= 0 || reasonNo <= 0) {
			return 0;
		}
		
		try {
			
			return aService.suspendMember(memberNo, reasonNo, sanctionDays);
			
		} catch(IllegalArgumentException e) {
			
			log.warn("잘못된 회원 정지 요청: memberNo={}, reasonNo={}, sanctionDays={}",
					memberNo, reasonNo, sanctionDays);
			
			return 0;
		}
		
	}
	
	// 회원 정지 해제
	@PostMapping("/release-member")
	@ResponseBody
	public int releaseMember(@RequestParam("memberNo") int memberNo) {
		
		// 회원 번호 검증
		if(memberNo <= 0) {
			return 0;
		}
		
		int result = aService.releaseMember(memberNo);
		
		return result;
	}
	
	// 탈퇴 회원 목록 조회
	@GetMapping("/withdraw-members")
	@ResponseBody
	public List<WithdrawMember> getWithdrawMemberList() {
		
		return aService.getWithdrawMemberList();
	}
	
	// 탈퇴 회원 영구 삭제 처리 및 결과 반환
	@ResponseBody
	@PostMapping("/delete-withdraw-member")
	public int deleteWithdrawMember(@RequestParam("memberNo") int memberNo) {
		
		// 회원 번호 검증
		if(memberNo <= 0) {
			return 0;
		}
		
		int result = aService.deleteWithdrawMember(memberNo);
		return result;
	}
	
	// 게시글 관리 페이지 이동
	@GetMapping("/board-management")
	public String boardManagement(@RequestParam(value = "categoryNo", required = false) Integer categoryNo,
								  @RequestParam(value = "searchType", defaultValue = "all") String searchType,
								  @RequestParam(value = "keyword", defaultValue = "") String keyword,
								  @RequestParam(value = "boardStatus", defaultValue = "all") String boardStatus,
								  @RequestParam(value = "sortBy", defaultValue = "date") String sortBy,
								  @RequestParam(value = "sortOrder", defaultValue = "desc") String sortOrder,
								  @RequestParam(value = "page", defaultValue = "1") int currentPage,
								  Model model) {
		// 정렬 기준 검사
		if(!List.of("date", "views", "likes", "reports").contains(sortBy)) {
		    sortBy = "date";
		}
		
		// 정렬 방향 검사
		if(!"asc".equals(sortOrder) && !"desc".equals(sortOrder)) {
			sortOrder = "desc";
		}
		
		// 카테고리 번호 검증
		if(categoryNo != null && !List.of(1, 2, 3, 4, 6).contains(categoryNo)) {
		    categoryNo = null;
		}

		// 검색 유형 검증
		if(!List.of("all", "title", "writer").contains(searchType)) {
		    searchType = "all";
		}

		// 게시글 상태값 검증
		if(!List.of("all", "Y", "N").contains(boardStatus)) {
		    boardStatus = "all";
		}

		// 검색어 앞뒤 공백 제거
		keyword = keyword.trim();
			
		// 전체 게시글 수 조회
		int totalBoardCount =aService.getTotalBoardCount();
		
		// 오늘 작성된 게시글 수 조회
		int todayBoardCount = aService.getTodayBoardCount();
		
		// 삭제 게시글 수 조회
		int deletedBoardCount = aService.getDeletedBoardCount();
		
		// 검색 조건에 해당하는 전체 게시글 수 조회
		int listCount = aService.getAdminBoardListCount(categoryNo, searchType, keyword, boardStatus);
		
		//페이징 정보 계산
		PageInfo pi = Pagination.getPageInfo(currentPage, listCount, 10);
		
		// 게시글별 신고 횟수 Map 초기화
		Map<Integer, Integer> reportCountMap = null;

		// 신고된 게시글 수 및 개별 신고 횟수 조회
		try {
		    // S3 전체 신고 목록 1회 조회
		    List<CommunityReport> reportList =
		            aService.getAdminReportList();

		    // 사이드바 미처리 신고 수 집계
		    addPendingReportCount(model, reportList);

		    // 게시글별 신고 횟수 집계
		    reportCountMap = aService.getReportCountMap(
		            reportList, "BOARD");

		    // 중복 제외 신고된 게시글 수
		    model.addAttribute("reportedBoardCount",
		            reportCountMap.size());

		} catch(SdkException e) {
		    log.error("신고된 게시글 수 조회 실패", e);

		    model.addAttribute("reportedBoardCount", null);
		    model.addAttribute("reportLoadFailed", true);
		}

		// 신고 데이터 조회 실패 시 최신순으로 변경
		if(reportCountMap == null && "reports".equals(sortBy)) {
		    sortBy = "date";
		    sortOrder = "desc";
		}
		
		// 신고 데이터 조회 실패 여부 전달
		model.addAttribute("reportCountLoadFailed",
		        reportCountMap == null);

		// 게시글 목록 조회
		ArrayList<Board> adminBoardList =
		        aService.getAdminBoardList(
		                categoryNo, searchType, keyword,
		                boardStatus, sortBy, sortOrder,
		                pi, reportCountMap);

		// HTML로 데이터 전달
		model.addAttribute("totalBoardCount", totalBoardCount);
		model.addAttribute("todayBoardCount", todayBoardCount);
		model.addAttribute("deletedBoardCount", deletedBoardCount);
		
		// 게시글 목록 조회
		model.addAttribute("adminBoardList", adminBoardList);
		
		// 선택한 카테고리 전달
		model.addAttribute("categoryNo", categoryNo);
		
		// 제목 및 작성자 검색
		model.addAttribute("searchType", searchType);
		model.addAttribute("keyword", keyword);
		
		// 보드 상태에서 검색
		model.addAttribute("boardStatus", boardStatus);
		
		// 페이징 정보 추가
		model.addAttribute("pi", pi);
		
		// 정렬 조건 추가
		model.addAttribute("sortBy", sortBy);
		model.addAttribute("sortOrder", sortOrder);
		
		
		return "views/admin/board-management";
	}
	
	// 관리자 게시글 상세 조회
	@GetMapping("/board-detail/{boardNo}")
	@ResponseBody
	public ResponseEntity<Board> getAdminBoardDetail(@PathVariable("boardNo") int boardNo) {
		
		// 게시글 번호 검증
		if(boardNo <= 0) {
			return ResponseEntity.badRequest().build();
		}
		
		Board board = aService.getAdminBoardDetail(boardNo);
		
		if(board == null) {
			return ResponseEntity.notFound().build();
		}
		
		// HTML 본문 보안 처리
		if("HTML".equals(board.getBoardContentType())) {
			board.setBoardContent(
					CommunityHtmlSanitizer.sanitizeWithImages(board.getBoardContent()));
			
		}
		
		// 게시글 신고 횟수 조회
		try {
		    Map<Integer, Integer> reportCountMap =
		            aService.getReportCountMap(
		                    aService.getAdminReportList(), "BOARD");

		    board.setReportCount(
		            reportCountMap.getOrDefault(boardNo, 0));

		} catch(SdkException e) {
		    log.error("게시글 신고 횟수 조회 실패", e);
		    board.setReportCount(null);
		}

		return ResponseEntity.ok(board);
	}
	
	// 관리자 게시글 수정
	@PatchMapping("/board/{boardNo}")
	@ResponseBody
	public ResponseEntity<Integer> updateAdminBoard(@PathVariable("boardNo") int boardNo,
													@RequestBody Board board) {
		
		// 게시글 번호 및 객체 검증
		if(boardNo <= 0 || board == null) {
			return ResponseEntity.badRequest().body(0);
		}
		
		// 게시글 제목 및 내용 검사
		if(board.getBoardTitle() == null
				|| board.getBoardTitle().isBlank()
				|| board.getBoardTitle().length() > 200
				|| board.getBoardContent() == null
				|| board.getBoardContent().isBlank()) {
			
			return ResponseEntity.badRequest().body(0);
		}
		
		// 수정할 게시글 번호 설정
		board.setBoardNo(boardNo);
		
		// 게시글 수정
		int result = aService.updateAdminBoard(board);
		
		if(result == 1) {
			return ResponseEntity.ok(result);
		} else {
			return ResponseEntity.notFound().build();
		}
	}
	
	// 관리자 게시글 삭제 및 복구
	@PatchMapping("/board/{boardNo}/status")
	@ResponseBody
	public ResponseEntity<Integer> updateAdminBoardStatus(@PathVariable("boardNo") int boardNo,
														  @RequestParam("boardStatus") String boardStatus) {
		
		// 게시글 번호 검증
		if(boardNo <= 0) {
			return ResponseEntity.badRequest().body(0);
		}
		
		// 게시글 상태값 검사
		if(!"Y".equals(boardStatus) && !"N".equals(boardStatus)) {
			return ResponseEntity.badRequest().body(0);
		}
		
		// 게시글 상태 변경
		int result = aService.updateAdminBoardStatus(boardNo, boardStatus);
		
		if(result == 1) {
			return ResponseEntity.ok(result);
		} else {
			return ResponseEntity.notFound().build();
		}
		
	}
	
	// 관리자 게시글 일괄 삭제 및 복구
	@PatchMapping("/boards/status")
	@ResponseBody
	public ResponseEntity<Integer> updateAdminBoardStatusList(@RequestParam("boardNos") ArrayList<Integer> boardNos,
															  @RequestParam("boardStatus") String boardStatus) {
		// 선택한 게시글 검사
		if(boardNos == null || boardNos.isEmpty()) {
			return ResponseEntity.badRequest().body(0);
		}
		
		// 선택한 게시글 번호 검증
		for(Integer boardNo : boardNos) {
			if(boardNo == null || boardNo <= 0) {
				return ResponseEntity.badRequest().body(0);
			}
		}
		
		// 게시글 상태값 검사
		if(!"Y".equals(boardStatus) && !"N".equals(boardStatus)) {
			return ResponseEntity.badRequest().body(0);
		}
		
		// 게시글 일괄 상태 변경
		int result = aService.updateAdminBoardStatusList(boardNos, boardStatus);
		return ResponseEntity.ok(result);
	}
	
	// 댓글 관리 페이지 이동
	@GetMapping("/reply-management")
	public String replyManagement(@RequestParam(value = "categoryNo", required = false) Integer categoryNo,
								  @RequestParam(value = "searchType", defaultValue = "all") String searchType,
								  @RequestParam(value = "keyword", defaultValue = "") String keyword,
								  @RequestParam(value = "replyStatus", defaultValue = "all") String replyStatus,
								  @RequestParam(value = "sortBy", defaultValue = "date") String sortBy,
								  @RequestParam(value = "sortOrder", defaultValue = "desc") String sortOrder,
								  @RequestParam(value = "page", defaultValue = "1") int currentPage,
								  Model model) {
		// 정렬 기준 검증
	    if(!List.of("date", "reports").contains(sortBy)) {
	        sortBy = "date";
	    }

	    // 정렬 방향 검증
	    if(!"asc".equals(sortOrder) && !"desc".equals(sortOrder)) {
	        sortOrder = "desc";
	    }
		
		// 카테고리 번호 검증
		if(categoryNo != null && !List.of(1, 2, 3, 4, 6).contains(categoryNo)) {
			categoryNo = null;
		}
		
		// 검색 유형 검증
		if(!List.of("all", "content", "writer", "title").contains(searchType)) {
			searchType = "all";
		}
		
		// 댓글 상태값 검증
		if(!List.of("all", "Y", "N").contains(replyStatus)) {
			replyStatus = "all";
		}
		
		// 검색어 앞뒤 공백 제거
		keyword = keyword.trim();
		
		// 전체 댓글 수 조회
		int totalReplyCount = aService.getTotalReplyCount();
	
		// 오늘 작성된 댓글 수 조회
		int todayReplyCount = aService.getTodayReplyCount();
		
		// 삭제된 댓글 수 조회
		int deletedReplyCount = aService.getDeletedReplyCount();
		
		// 검색 조건에 해당하는 전체 댓글 수 조회
		int listCount = aService.getAdminReplyListCount(categoryNo, searchType, keyword, replyStatus);
		
		// 페이지네이션 계산
		PageInfo pi = Pagination.getPageInfo(currentPage, listCount, 10);
		
		// 댓글별 신고 횟수 Map 초기화
		Map<Integer, Integer> reportCountMap = null;

		// 신고된 댓글 수 및 개별 신고 횟수 조회
		try {
		    // S3 전체 신고 목록 1회 조회
		    List<CommunityReport> reportList =
		            aService.getAdminReportList();

		    // 사이드바 미처리 신고 수 집계
		    addPendingReportCount(model, reportList);

		    // 댓글별 신고 횟수 집계
		    reportCountMap = aService.getReportCountMap(
		            reportList, "REPLY");

		    // 중복 제외 신고된 댓글 수
		    model.addAttribute("reportedReplyCount",
		            reportCountMap.size());

		} catch(SdkException e) {
		    log.error("신고된 댓글 수 조회 실패", e);

		    model.addAttribute("reportedReplyCount", null);
		    model.addAttribute("reportLoadFailed", true);
		}

		// 신고 데이터 조회 실패 시 최신순으로 변경
		if(reportCountMap == null && "reports".equals(sortBy)) {
		    sortBy = "date";
		    sortOrder = "desc";
		}

		// 신고 데이터 조회 실패 여부 전달
		model.addAttribute("reportCountLoadFailed",
		        reportCountMap == null);

		// 전체 댓글 목록 조회
		ArrayList<Reply> adminReplyList =
		        aService.getAdminReplyList(
		                categoryNo, searchType, keyword,
		                replyStatus, sortBy, sortOrder,
		                pi, reportCountMap);

		// 댓글 통계 데이터 전달
		model.addAttribute("totalReplyCount", totalReplyCount);
		model.addAttribute("todayReplyCount", todayReplyCount);
		model.addAttribute("deletedReplyCount", deletedReplyCount);
		
		// 댓글 목록 데이터 전달
		model.addAttribute("adminReplyList", adminReplyList);
		model.addAttribute("pi", pi);
		
		// 검색 및 정렬 조건 유지
		model.addAttribute("categoryNo", categoryNo);
		model.addAttribute("searchType", searchType);
		model.addAttribute("keyword", keyword);
		model.addAttribute("replyStatus", replyStatus);
		model.addAttribute("sortOrder", sortOrder);
		model.addAttribute("sortBy", sortBy);
		
		return "views/admin/reply-management";
	}
	
	// 관리자 댓글 상세보기
	@GetMapping("/reply-detail/{replyNo}")
	@ResponseBody
	public ResponseEntity<Reply> getAdminReplyDetail(@PathVariable("replyNo") int replyNo) {
		
		// 댓글 번호 검증
		if(replyNo <= 0) {
			return ResponseEntity.badRequest().build();
		}
		
		Reply reply = aService.getAdminReplyDetail(replyNo);
		
		if(reply == null) {
			return ResponseEntity.notFound().build();
		}
		
		try {
			Map<Integer, Integer> reportCountMap = aService.getReportCountMap(
												   aService.getAdminReportList(), "REPLY");
			
			reply.setReportCount(reportCountMap.getOrDefault(replyNo, 0));
			
		} catch(SdkException e) {
			log.error("댓글 신고 횟수 조회 실패", e);
			reply.setReportCount(null);
		}
		
		return ResponseEntity.ok(reply);
	}
	
	// 관리자 댓글 개별 삭제 및 복구
	@PatchMapping("/reply/{replyNo}/status")
	@ResponseBody
	public ResponseEntity<Integer> updateAdminReplyStatus(@PathVariable("replyNo") int replyNo,
														  @RequestParam("replyStatus") String replyStatus) {
		
		// 댓글 번호 검증
		if(replyNo <= 0) {
			return ResponseEntity.badRequest().body(0);
		}
		// 댓글 상태값 검증
		if(!"Y".equals(replyStatus) && !"N".equals(replyStatus)) {
			return ResponseEntity.badRequest().body(0);
		}
		
		// 댓글 상태 변경
		int result = aService.updateAdminReplyStatus(replyNo, replyStatus);
		
		// 상태 변경 결과 반환
		if(result == 1) {
			return ResponseEntity.ok(result);
		} else {
			return ResponseEntity.notFound().build();
		}
	}
	
	// 관리자 댓글 일괄 삭제 및 복구
	@PatchMapping("/replies/status")
	@ResponseBody
	public ResponseEntity<Integer> updateAdminReplyStatusList(@RequestParam("replyNos") ArrayList<Integer> replyNos,
															  @RequestParam("replyStatus") String replyStatus) {
		// 선택한 댓글 확인
		if(replyNos == null || replyNos.isEmpty()) {
			return ResponseEntity.badRequest().body(0);
		}
		
		// 선택한 댓글 번호 검증
		for(Integer replyNo : replyNos) {
			if(replyNo == null || replyNo <= 0) {
				return ResponseEntity.badRequest().body(0);
			}
		}
		
		// 상태값 검증
		if(!"Y".equals(replyStatus) && !"N".equals(replyStatus)) {
			return ResponseEntity.badRequest().body(0);
		}
		
		// 댓글 일괄 상태 변경
		int result = aService.updateAdminReplyStatusList(replyNos, replyStatus);
		
		return ResponseEntity.ok(result);
	}
	
	// 신고 관리 페이지 이동
	@GetMapping("/report-management")
	public String reportManagement(@RequestParam(value = "reportType", defaultValue = "all") String reportType, 
								   @RequestParam(value = "reportStatus", defaultValue = "all") String reportStatus,
								   @RequestParam(value = "keyword", defaultValue = "") String keyword,
								   @RequestParam(value = "page", defaultValue = "1") int currentPage,
								   Model model) {
		// 신고 유형 검증
		if(!"all".equals(reportType) && !"BOARD".equals(reportType) && !"REPLY".equals(reportType)) {
			
			reportType = "all";
		}
		
		// 신고 상태 검증
		if(!"all".equals(reportStatus) && !"PENDING".equals(reportStatus)
									   && !"RESOLVED".equals(reportStatus)
									   && !"REJECTED".equals(reportStatus)) {
			
			reportStatus = "all";
		}
		
		// 검색어 앞뒤 공백 제거
		keyword = keyword.trim();
		
		// 전체 신고 목록 초기화
		List<CommunityReport> reportList;
		
		// 신고 목록 조회 및 예외 처리
		try {
			
			// 전체 신고 목록 조회
			reportList = aService.getAdminReportList();
			
			// 정상 조회 상태 전달
			model.addAttribute("reportLoadFailed", false);
			
		} catch(SdkException e) {
			
			// 신고 목록 조회 실패 로그 기록
			log.error("신고 관리 목록 조회 실패", e);
			
			// 빈 신고 목록 전달
			reportList = new ArrayList<>();
			
			// 신고 조회 실패 상태 전달
			model.addAttribute("reportLoadFailed", true);
		}
		
		// 전체 신고 접수 수 조회
		int reportCount = reportList.size();
		
		// 신고 상태별 건수 초기화
		int pendingReportCount = 0;
		int resolvedReportCount = 0;
		int rejectedReportCount = 0;
		
		// 신고 상태별 건수 계산
		for(CommunityReport report : reportList) {
			
			if("PENDING".equals(report.getReportStatus())) {
				pendingReportCount++;
				
			} else if("RESOLVED".equals(report.getReportStatus())) {
				resolvedReportCount++;
				
			} else if("REJECTED".equals(report.getReportStatus())) {
				rejectedReportCount++;
			}
		}
		
		// 신고 목록 검색 및 필터
		List<CommunityReport> filteredList = aService.filterReportList(reportList, reportType, reportStatus, keyword);
		
		// 신고 접수일 기준 최신순 정렬
		filteredList.sort(Comparator.comparing(
							(CommunityReport report) -> 
								OffsetDateTime.parse(report.getReportDate())).reversed());
		
		// 검색 조건에 해당하는 신고 건수
		int listCount = filteredList.size();
		
		// 페이지네이션 계산
		PageInfo pi = Pagination.getPageInfo(currentPage, listCount, 10);
		
		// 현재 페이지의 시작 및 종료 위치
		int startIndex = (pi.getCurrentPage() - 1) * pi.getBoardLimit();
		int endIndex = Math.min(startIndex + pi.getBoardLimit(), listCount);
		
		// 현재 페이지에 해당하는 신고 목록 추출
		List<CommunityReport> pagedList = filteredList.subList(startIndex, endIndex);
		
		// 신고 관련 회원 닉네임 조회
		Map<Integer, String> reportMemberMap = aService.getReportMemberMap(pagedList);
		
		// 검색 조건 유지
		model.addAttribute("reportType", reportType);
		model.addAttribute("reportStatus", reportStatus);
		model.addAttribute("keyword", keyword);
		
		// 신고 통계 데이터 전달
		model.addAttribute("reportCount", reportCount);
		model.addAttribute("pendingReportCount", pendingReportCount);
		model.addAttribute("resolvedReportCount", resolvedReportCount);
		model.addAttribute("rejectedReportCount", rejectedReportCount);
		
		// 현재 페이지 신고 목록 데이터 전달
		model.addAttribute("reportList", pagedList);
		
		// 신고 관련 회원 닉네임 전달
		model.addAttribute("reportMemberMap", reportMemberMap);
		
		// 페이지네이션 정보 전달
		model.addAttribute("pi", pi);
		
		// 검색 결과 전체 건수 전달
		model.addAttribute("listCount", listCount);
		
		return "views/admin/report-management";
	}
	
	// 관리자 신고 처리 완료 및 반려
	@PatchMapping("/report/status")
	@ResponseBody
	public ResponseEntity<Integer> updateAdminReportStatus(@RequestParam("reportType") String reportType,
														   @RequestParam("targetNo") int targetNo,
														   @RequestParam("reporterNo") int reporterNo,
														   @RequestParam("reportStatus") String reportStatus,
														   @RequestParam("processReason") String processReason,
														   HttpSession session) {
		// 로그인 회원 확인
		if(!(session.getAttribute("loginUser") instanceof Member loginUser)) {
			return ResponseEntity.status(401).body(0);
		}
		
		// 관리자 권한 및 계정 상태 확인
		if(!"Y".equals(loginUser.getSeparateMem())
				|| !"ACTIVE".equals(loginUser.getMemberStatus())) {
			return ResponseEntity.status(403).body(0);
		}
		
		// 신고 유형 검증
		if(!"BOARD".equals(reportType) && !"REPLY".equals(reportType)) {
			return ResponseEntity.badRequest().body(0);
		}
		
		// 신고 대상 번호 및 신고자 번호 검증
		if(targetNo <= 0 || reporterNo <= 0) {
			return ResponseEntity.badRequest().body(0);
		}
		
		// 변경할 신고 상태 검증
		if(!"RESOLVED".equals(reportStatus) && !"REJECTED".equals(reportStatus)) {
			return ResponseEntity.badRequest().body(0);
		}
		
		// 관리자 처리 사유 검증
		if(processReason == null || processReason.isBlank()) {
			return ResponseEntity.badRequest().body(0);
		}
		
		// 처리 사유 앞뒤 공백 제거
		processReason = processReason.strip();
		
		// 처리 사유 최대 글자 수 검증
		if(processReason.length() > 500) {
			return ResponseEntity.badRequest().body(0);
		}
		
		// 처리 관리자 번호
		int processedBy = loginUser.getMemberNo();
		
		// 신고 상태 변경 결과 변수 선언
		int result;
		
		// 신고 상태 변경 및 예외 처리
		try {
			
			result = aService.updateAdminReportStatus(reportType, targetNo, reporterNo, reportStatus, processedBy, processReason);
			
		} catch(SdkException e) {
			
			// 신고 상태 변경 오류 로그 기록
			log.error("신고 상태 변경 중 s3 오류 발생", e);
			
			// S3 서비스 이용 불가 응답 반환
			return ResponseEntity.status(503).body(0);
		}
		 
		// 처리 결과 반환
		if(result == 1) {
			return ResponseEntity.ok(1);
			
		} else if(result == 0) {
			return ResponseEntity.status(404).body(0);
			
		} else if(result == -1) {
			return ResponseEntity.status(409).body(-1);
			
		}
		
		return ResponseEntity.internalServerError().body(0);
		
	}
	
	@GetMapping("/product")
	public String productManagement(Model model) {
		List<Product> products = productService.selectAllProduct();
		model.addAttribute("products", products);
		model.addAttribute("productCategories", products.stream().collect(Collectors.toMap(
		        Product::getProductNo,
		        this::productCategory,
		        (first, second) -> first)));
		model.addAttribute("categories", List.of("패션용품", "생활용품", "욕실용품", "주방용품"));
		return "views/admin/product-management";
	}

	@PostMapping("/product/delete")
	public String deleteProduct(@RequestParam("productNo") Long productNo,
			RedirectAttributes redirectAttributes) {
		
		// 상품 번호 검증
		if(productNo == null || productNo <= 0) {
			redirectAttributes.addFlashAttribute("errorMessage", "잘못된 상품 번호입니다.");
			return "redirect:/admin/product";
		}
		
		if (productService.deleteProduct(productNo) > 0) {
			redirectAttributes.addFlashAttribute("successMessage", "제품이 삭제되었습니다.");
		} else {
			redirectAttributes.addFlashAttribute("errorMessage", "이미 삭제되었거나 존재하지 않는 제품입니다.");
		}
		return "redirect:/admin/product";
	}

	private String productCategory(Product product) {
		String category = "all";
		
		switch(product.getCategoryNo().intValue()) {
		case 1:
			category = "패션용품";
			break;
		case 2:
			category = "생활용품";
			break;
		case 3:
			category = "욕실용품";
			break;
		case 4:
			category = "주방용품";
			break;
		}
		
		return category;
	}


	@PostMapping("/product")
	public String addProduct(@RequestParam("categoryNo") Long categoryNo,
			@RequestParam("productName") String productName,
			@RequestParam("productDetail") String productDetail,
			@RequestParam(value = "productUrl", required = false) String productUrl,
			@RequestParam(value = "productImage", required = false) MultipartFile productImage,
			RedirectAttributes redirectAttributes) {
		try {
			if (categoryNo == null || categoryNo < 1 || categoryNo > 4 || !StringUtils.hasText(productName)
					|| !StringUtils.hasText(productDetail)) {
				redirectAttributes.addFlashAttribute("errorMessage", "카테고리, 상품명, 설명을 확인해 주세요.");
				return "redirect:/admin/product";
			}
			if (StringUtils.hasText(productUrl)
					&& !(productUrl.trim().startsWith("https://") || productUrl.trim().startsWith("http://"))) {
				redirectAttributes.addFlashAttribute("errorMessage", "제품 링크는 http:// 또는 https:// 주소로 입력해 주세요.");
				return "redirect:/admin/product";
			}

			String imagePath = null;
			if (productImage != null && !productImage.isEmpty()) {
				String originalName = StringUtils.cleanPath(productImage.getOriginalFilename());
				String extension = StringUtils.getFilenameExtension(originalName);
				if (extension == null || !List.of("png", "jpg", "jpeg", "webp").contains(extension.toLowerCase())) {
					redirectAttributes.addFlashAttribute("errorMessage", "PNG, JPG, JPEG, WEBP 이미지 파일만 등록할 수 있습니다.");
					return "redirect:/admin/product";
				}
				String savedName = UUID.randomUUID() + "." + extension.toLowerCase();
				try {
					s3Service.uploadImage("product-images/" + savedName, productImage);
				} catch (SdkException e) {
					log.error("제품 이미지 S3 업로드 실패", e);
					redirectAttributes.addFlashAttribute("errorMessage", "이미지 저장에 실패했습니다. 서버의 AWS 연결 및 권한을 확인해 주세요.");
					return "redirect:/admin/product";
				}
				imagePath = "/product-images/" + savedName;
			}

			Product product = new Product();
			product.setCategoryNo(categoryNo);
			product.setProductName(productName.trim());
			product.setProductDetail(productDetail.trim());
			product.setProductUrl(StringUtils.hasText(productUrl) ? productUrl.trim() : null);
			product.setProductImage(imagePath);
			productService.insertProduct(product);
			redirectAttributes.addFlashAttribute("successMessage", "상품이 등록되었습니다.");
		} catch (Exception e) {
			log.error("제품 등록 실패", e);
			redirectAttributes.addFlashAttribute("errorMessage", "상품 등록에 실패했습니다. 입력값과 이미지 크기를 확인해 주세요.");
		}
		return "redirect:/admin/product";
	}
	
	// 관리자 사이드바 공통 알림
	@ModelAttribute
	public void adminNotifications(Model model,
	                               HttpServletRequest request) {

	    // 현재 요청을 처리하는 컨트롤러 메서드 확인
	    Object handler = request.getAttribute(
	            HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE);

	    // API 요청인 경우 사이드바 알림 조회 생략
	    if(handler instanceof HandlerMethod handlerMethod
	            && handlerMethod.hasMethodAnnotation(ResponseBody.class)) {
	        return;
	    }

	    // POST, PATCH 등 화면 조회가 아닌 요청 생략
	    if(!"GET".equals(request.getMethod())) {
	        return;
	    }

	    // 영구 탈퇴 가능 회원 관리 사이드바 알림
	    model.addAttribute("deletableMemberCount",
	                       aService.getDeletableMemberCount());

	    // 현재 요청 경로 확인
	    String requestURI = request.getRequestURI();

	 // 신고 데이터를 직접 조회하는 페이지의 중복 조회 방지
	    if(!requestURI.equals(request.getContextPath() + "/admin/home")
	            && !requestURI.equals(request.getContextPath() + "/admin/report-management")
	            && !requestURI.equals(request.getContextPath() + "/admin/board-management")
	            && !requestURI.equals(request.getContextPath() + "/admin/reply-management")) {
	    	
	    	try {
	    		model.addAttribute("pendingReportCount",
	    				aService.getPendingReportCount());
	    		
	    		model.addAttribute("reportLoadFailed", false);
	    		
	    	} catch(SdkException e) {
	    		
	    		log.error("사이드바 신고 건수 조회 실패", e);
	    		
	    		model.addAttribute("reportLoadFailed", true);
	    	}

	    }
	    
	}
	
	// 기존 신고 목록을 활용한 사이드바 미처리 신고 집계
	private void addPendingReportCount(
	        Model model, List<CommunityReport> reportList) {

	    int pendingReportCount = (int) reportList.stream()
	            .filter(report -> "PENDING".equals(report.getReportStatus()))
	            .count();

	    model.addAttribute("pendingReportCount", pendingReportCount);
	    model.addAttribute("reportLoadFailed", false);
	}
}
