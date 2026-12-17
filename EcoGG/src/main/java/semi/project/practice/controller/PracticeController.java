package semi.project.practice.controller;

import java.util.ArrayList;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import semi.project.member.model.vo.Member;
import semi.project.practice.model.service.PracticeService;
import semi.project.practice.model.vo.Activity;
import semi.project.practice.model.vo.PageInfo;
import semi.project.practice.model.vo.Practice;

@Controller
@RequiredArgsConstructor
@RequestMapping("/data")
public class PracticeController {

    private final PracticeService pService;

    // 실천활동 기본 화면 조회
    @GetMapping
    public String selectPracticeHome(Model model, HttpSession session) {
    	
    	// 로그인 회원 정보 가져오기
    	Member loginUser = (Member) session.getAttribute("loginUser");
    	
    	//로그인 여부 확인
    	if (loginUser == null) {
    		session.setAttribute("beforeLoginURL", "/data");
    		return "views/common/loginRequired";
    	}
    	
    	// 로그인 회원 번호 가져오기
    	int memberNo = loginUser.getMemberNo();
    	
    	// 총 실천기록 수
    	model.addAttribute("totalPracticeCount",
    			pService.selectTotalPracticeCount(memberNo));
    	
    	// 이번 달 실천기록 수
    	model.addAttribute("monthlyPracticeCount",
    			pService.selectMonthlyPracticeCount(memberNo));
    	
    	// 총 적립 포인트
    	model.addAttribute("totalPoint",
    			pService.selectTotalPoint(memberNo));
    	
    	// 이번 달 적립 포인트
    	model.addAttribute("monthlyPoint",
    			pService.selectMonthlyPoint(memberNo));
    	
    	// 오늘 적립 포인트
    	model.addAttribute("todayPoint",
    			pService.selectTodayPoint(memberNo));
    	
    	// 전체 일일 최대 적립 포인트
    	model.addAttribute("totalDailyMaxPoint",
    			pService.getTotalDailyMaxPoint());
    	
    	// 이번 달 일별 적립 포인트 그래프 데이터
    	model.addAttribute("dailyPointList",
    			pService.selectDailyPointList(memberNo));
    	
    	// 활동별 적립 포인트 그래프 데이터
    	model.addAttribute("activityPointList",
    			pService.selectActivityPointList(memberNo, null, null, null));
    	
    	//현재 선택된 화면
    	model.addAttribute("activeTab", "home");
    	
    	return "views/practice/practiceHome";
    	
    }

    // 나의 실천기록 조회
    @GetMapping("/list")
    public String selectActivityList(
    		@RequestParam(value = "cp", defaultValue = "1") int cp,
    		@RequestParam(value = "startDate", required = false) String startDate,
    		@RequestParam(value = "endDate", required = false) String endDate,
    		@RequestParam(value = "activityNo", required = false) Integer activityNo,
    		Model model, HttpSession session) {

    	// 로그인 회원 정보 가져오기
    	Member loginUser = (Member) session.getAttribute("loginUser");

    	// 로그인 여부 확인
    	if (loginUser == null) {
    		session.setAttribute("beforeLoginURL", "/data/list"); // 로그인 이전 접근경로 세션에 저장
    		return "views/common/loginRequired";
    	}

    	// 로그인 회원 번호 가져오기
    	int memberNo = loginUser.getMemberNo();

    	// 실천기록 페이징 정보 계산
    	PageInfo pi = pService.selectSearchPageInfo(
    			memberNo, cp, startDate, endDate, activityNo);

    	// 검색 조건에 따른 현재 페이지의 실천기록 조회
    	ArrayList<Practice> practiceList = pService.selectSearchPracticeList(
    			memberNo, pi, startDate, endDate, activityNo);
    	model.addAttribute("practiceList", practiceList);
     
    	// 페이징 정보 전달
    	model.addAttribute("pi", pi);

    	// 이번 달 적립 포인트
    	model.addAttribute("monthlyPoint",
    			pService.selectMonthlyPoint(memberNo));
    	
    	// 오늘 적립 포인트
    	model.addAttribute("todayPoint",
    			pService.selectTodayPoint(memberNo));
    	
    	// 전체 일일 최대 적립 포인트
    	model.addAttribute("totalDailyMaxPoint",
    			pService.getTotalDailyMaxPoint());
     
    	// 검색용 전체 실천활동 목록 조회
    	model.addAttribute("list",pService.selectActivity());
     
    	// 검색 조건 유지
    	model.addAttribute("startDate", startDate);
    	model.addAttribute("endDate", endDate);
    	model.addAttribute("activityNo", activityNo);
     
    	// 검색 결과 건수
    	model.addAttribute("searchCount", pi.getListCount());
    	
    	// 검색 조건 존재 여부 확인
    	boolean hasSearch =
    	        (startDate != null && !startDate.isEmpty())
    	        || (endDate != null && !endDate.isEmpty())
    	        || activityNo != null;

    	model.addAttribute("hasSearch", hasSearch);

    	// 검색 조건에 따른 일별 적립 포인트 조회
    	ArrayList<Practice> searchDailyPointList = new ArrayList<>();

    	if(hasSearch){
    	    searchDailyPointList = pService.selectSearchDailyPointList(
    	            memberNo, startDate, endDate, activityNo);
    	}

    	model.addAttribute("searchDailyPointList", searchDailyPointList);

    	// 검색 조건에 따른 활동별 적립 포인트 그래프 데이터
    	model.addAttribute("activityPointList",
    	        pService.selectSearchActivityPointList(
    	                memberNo, startDate, endDate, activityNo));
     
    	// 현재 선택된 화면
    	model.addAttribute("activeTab", "list");
     
    	return "views/practice/practice";
    }
    
    // 달력 표시용 월별 실천기록 조회
    @ResponseBody
    @GetMapping("/calendarList")
    public ArrayList<Practice> selectCalendarPracticeList(
    		@RequestParam("monthStartDate") String monthStartDate,
    		HttpSession session) {
    	
    	// 로그인 회원 정보 가져오기
    	Member loginUser = (Member) session.getAttribute("loginUser");
    	
    	// 로그인 여부 확인
    	if (loginUser == null) {
    		return null;
    	}
    	
    	// 조회할 월의 시작 날짜 확인
    	if (!monthStartDate.matches("[0-9]{4}-(0[1-9]|1[0-2])-01")
    			|| monthStartDate.startsWith("0000")) {
    		return null;
    	}
    	
    	// 로그인 회원 번호 가져오기
    	int memberNo = loginUser.getMemberNo();
    	
    	// 달력 표시용 월별 실천기록 조회
    	return pService.selectCalendarPracticeList(
    			memberNo, monthStartDate);
    }
 
 	// 실천기록 수정 시 일일 적립 한도 정보 조회
    @ResponseBody
    @GetMapping("/updateDailyLimit")
    public Activity selectUpdateDailyLimit(
    		@RequestParam("practiceNo") int practiceNo,
    		@RequestParam("activityNo") int activityNo,
    		HttpSession session) {
    	
    	// 로그인 회원 정보 가져오기
    	Member loginUser = (Member) session.getAttribute("loginUser");
    	
    	// 로그인 여부 확인
    	if (loginUser == null) {
    		return null;
    	}
    	
    	// 로그인 회원 번호 가져오기
    	int memberNo = loginUser.getMemberNo();
    	
    	// 수정 대상 날짜의 일일 적립 한도 정보 조회
    	return pService.selectUpdateDailyLimit(
    			memberNo, activityNo, practiceNo);
    }
    
    // 실천기록 수정 후 예상 포인트 조회
    @ResponseBody
    @GetMapping("/updateExpectedPoint")
    public int[] selectUpdateExpectedPoint(
            @RequestParam("practiceNo") int practiceNo,
            @RequestParam("activityNo") int activityNo,
            @RequestParam("practiceCount") double practiceCount,
            HttpSession session) {

        Member loginUser =
                (Member) session.getAttribute("loginUser");

        if (loginUser == null) {
            return null;
        }

        int memberNo = loginUser.getMemberNo();

        return pService.selectUpdateExpectedPoint(
                memberNo, practiceNo, activityNo, practiceCount);
    }
    
    // 실천기록 삭제 후 예상 포인트 조회
    @ResponseBody
    @GetMapping("/deleteExpectedPoint")
    public int[] selectDeleteExpectedPoint(
            @RequestParam("practiceNo") int[] practiceNo,
            HttpSession session) {

        // 로그인 회원 정보 가져오기
        Member loginUser =
                (Member) session.getAttribute("loginUser");

        // 로그인 여부 확인
        if (loginUser == null) {
            return null;
        }

        // 로그인 회원 번호 가져오기
        int memberNo = loginUser.getMemberNo();

        // 삭제 후 예상 포인트 조회
        return pService.selectDeleteExpectedPoint(
                practiceNo, memberNo);
    }

 	// 실천활동 등록 화면 조회
 	@GetMapping("/register")
 	public String selectRegisterPage(Model model, HttpSession session) {
 		
 		// 로그인 회원 정보 가져오기
 		Member loginUser = (Member) session.getAttribute("loginUser");
 		
 		// 로그인 여부 확인
 		if (loginUser == null) {
 			session.setAttribute("beforeLoginURL", "/data/register");
 			return "views/common/loginRequired";
 		}
 		
 		// 로그인 회원 번호 가져오기
 		int memberNo = loginUser.getMemberNo();
 		
 		// 전체 실천활동 목록 조회
 		ArrayList<Activity> list = pService.selectActivityWithDailyLimit(memberNo);
 		
 		model.addAttribute("list", list);
 		
 		// 이번 달 적립 포인트
 		model.addAttribute("monthlyPoint",
 				pService.selectMonthlyPoint(memberNo));
 		
 		// 오늘 적립 포인트
 		model.addAttribute("todayPoint",
 		        pService.selectTodayPoint(memberNo));

 		// 전체 일일 최대 적립 포인트
 		model.addAttribute("totalDailyMaxPoint",
 		        pService.getTotalDailyMaxPoint());
 		
 		// 현재 선택된 화면
 		model.addAttribute("activeTab", "register");
 		
 		return "views/practice/practiceRegister";
 		
 	}


 	// 실천활동 기록 일괄 등록
 	@PostMapping("/insert")
 	public String insertPractice(
 	        @RequestParam("activityNo") int[] activityNo,
 	        @RequestParam("practiceCount") String[] practiceCount,
 	        @RequestParam(value = "practiceMemo", required = false) String practiceMemo,
 	        HttpSession session,
 	        RedirectAttributes ra) {

 	    // 로그인 회원 정보 가져오기
 	    Member loginUser = (Member) session.getAttribute("loginUser");

 	    // 로그인 여부 확인
 	    if (loginUser == null) {
 	        return "redirect:/member/login";
 	    }
 	    
 	    // 메모 입력값 검증
 	   if (practiceMemo != null) {

 	       // 줄바꿈 형식 통일
 	       practiceMemo = practiceMemo.replace("\r\n", "\n")
 	                                  .replace('\r', '\n');

 	       // 메모 최대 길이 확인
 	       if (practiceMemo.length() > 30) {

 	           ra.addFlashAttribute("errorMessage",
 	                   "메모는 최대 30자까지 작성할 수 있습니다.");

 	           return "redirect:/data/register";
 	       }

 	       // 비어 있는 메모 처리
 	       if (practiceMemo.isBlank()) {
 	           practiceMemo = null;
 	       }
 	   }

 	    // 전달받은 활동 번호와 수량의 개수 확인
 	    if (activityNo.length != practiceCount.length) {

 	        ra.addFlashAttribute("errorMessage",
 	                "실천활동 등록에 실패했습니다. 입력 내용을 확인해 주십시오.");

 	        return "redirect:/data/register";
 	    }

 	    // 등록할 실천활동 기록 목록 생성
 	    ArrayList<Practice> practiceList = new ArrayList<>();

 	    // 활동별 실천기록 생성
 	    for (int i = 0; i < activityNo.length; i++) {

 	        // 수량을 입력하지 않은 활동 제외
 	        if (practiceCount[i] == null || practiceCount[i].isBlank()) {
 	            continue;
 	        }

 	        double count;

 	        // 실천 수량을 숫자로 변환
 	        try {
 	            count = Double.parseDouble(practiceCount[i]);
 	        } catch (NumberFormatException e) {

 	            ra.addFlashAttribute("errorMessage",
 	                    "실천 수량을 올바르게 입력해 주십시오.");

 	            return "redirect:/data/register";
 	        }

 	        // 잘못된 수량 확인
 	        if (!Double.isFinite(count) || count < 0) {

 	            ra.addFlashAttribute("errorMessage",
 	                    "실천 수량을 올바르게 입력해 주십시오.");

 	            return "redirect:/data/register";
 	        }

 	        // 수량이 0인 활동 제외
 	        if (count == 0) {
 	            continue;
 	        }

 	        // 실천활동 기록 객체 생성
 	        Practice p = new Practice();

 	        p.setActivityNo(activityNo[i]);
 	        p.setPracticeCount(count);
 	        p.setMemberNo(loginUser.getMemberNo());
 	        
 	        p.setPracticeMemo(practiceMemo);

 	        // 등록할 실천활동 목록에 추가
 	        practiceList.add(p);
 	    }

 	    // 등록할 실천활동이 없는 경우
 	    if (practiceList.isEmpty()) {

 	        ra.addFlashAttribute("errorMessage",
 	                "등록할 실천활동을 입력해 주십시오.");

 	        return "redirect:/data/register";
 	    }

 	    // 실천활동 기록 일괄 등록
 	    int result = pService.insertPracticeList(practiceList);

 	    // 실천활동 등록 결과 확인
 	    if (result == practiceList.size()) {

 	        ra.addFlashAttribute("successMessage",
 	                result + "건의 실천활동이 정상적으로 등록되었습니다.");

 	    } else {

 	        ra.addFlashAttribute("errorMessage",
 	                "실천활동 등록에 실패했습니다. 입력 내용을 확인해 주십시오.");
 	    }

 	    return "redirect:/data/register";
 	}
 	
     // 실천활동 기록 수정
     @PostMapping("/update")
     public String updatePractice(
     		@RequestParam("practiceNo") int practiceNo,
     		@RequestParam("activityNo") int activityNo,
     		@RequestParam("practiceCount") double practiceCount,
     		HttpSession session,
     		RedirectAttributes ra) {
     			
     			
     	// 로그인 회원 정보 가져오기
     	Member loginUser = (Member) session.getAttribute("loginUser");
     			
     	// 로그인 여부 확인
     	if (loginUser == null) {
     		return "redirect:/member/login";
     	}
     			
     	// 수정할 실천활동 기록 객체 생성
     	Practice p = new Practice();
     			
     	p.setPracticeNo(practiceNo);
     	p.setActivityNo(activityNo);
     	p.setPracticeCount(practiceCount);
     	p.setMemberNo(loginUser.getMemberNo());
     			
     	// 실천활동 기록 수정
     	int result = pService.updatePractice(p);
     			
     	// 수정 결과 확인
     	if (result > 0) {
     		ra.addFlashAttribute("successMessage",
     				"실천활동 기록이 정상적으로 수정되었습니다.");
     	} else {
     		ra.addFlashAttribute("errorMessage",
     				"실천활동 기록 수정에 실패했습니다.");
     	}
     			
     	return "redirect:/data/list";
     }

  // 실천활동 기록 삭제
     @PostMapping("/delete")
     public String deletePractice(
             @RequestParam(value="practiceNo", required=false) int[] practiceNo,
             HttpSession session,
             RedirectAttributes ra) {

         // 로그인 회원 정보 가져오기
         Member loginUser = (Member) session.getAttribute("loginUser");

         // 로그인 여부 확인
         if (loginUser == null) {
             return "redirect:/member/login";
         }
         
         // 삭제할 실천기록이 없는 경우
         if(practiceNo == null || practiceNo.length == 0) {
        	 ra.addFlashAttribute("errorMessage",
        			 "삭제할 실천활동 기록을 선택해 주세요.");
        	 return "redirect:/data/list";
         }

         // 로그인 회원 번호 가져오기
         int memberNo = loginUser.getMemberNo();

         // 실천활동 기록 삭제
         int result = pService.deletePractice(practiceNo, memberNo);

         // 삭제 결과 확인
         if (result == practiceNo.length) {
        	 ra.addFlashAttribute("successMessage",
        			 result + "건의 실천활동 기록이 정상적으로 삭제되었습니다.");
         }else if (result > 0) {
             ra.addFlashAttribute("errorMessage",
                     result + "건이 삭제되었으며, 일부 기록은 삭제하지 못했습니다.");
         } else {
             ra.addFlashAttribute("errorMessage",
                     "실천활동 기록 삭제에 실패했습니다.");
         }

         return "redirect:/data/list";
     }
 	
}