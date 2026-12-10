package semi.project.practice.model.service;

import java.util.ArrayList;

import org.apache.ibatis.session.RowBounds;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import lombok.RequiredArgsConstructor;
import semi.project.practice.common.Pagination;
import semi.project.practice.model.mapper.PracticeMapper;
import semi.project.practice.model.vo.Activity;
import semi.project.practice.model.vo.PageInfo;
import semi.project.practice.model.vo.Practice;

@Service
@RequiredArgsConstructor
public class PracticeService {

    private final PracticeMapper mapper;

    // 전체 실천활동 목록 조회
    public ArrayList<Activity> selectActivity() {
        return mapper.selectActivityList();
    }

    // 특정 실천활동 조회
    public Activity selectActivityOne(int activityNo) {
        return mapper.selectActivityOne(activityNo);
    }

    // 이번 달 적립 포인트 조회
    public int selectMonthlyPoint(int memberNo) {
        return mapper.selectMonthlyPoint(memberNo);
    }

    // 실천활동 기록 등록
    public int insertPractice(Practice p) {

        // 실천 수량 검증
        if (!Double.isFinite(p.getPracticeCount())
                || p.getPracticeCount() <= 0) {
            return 0;
        }

        // 선택한 실천활동의 기준 정보 조회
        Activity a = mapper.selectActivityOne(p.getActivityNo());

        // 존재하지 않는 실천활동인지 확인
        if (a == null) {
            return 0;
        }
        
        // 실천활동 단위 가져오기
        String unit = a.getActivityUnit();
        
        // 정수만 입력 가능한 실천활동의 수량 검증
        if (!"km".equals(unit) && !"kWh".equals(unit)
        		&& !"m³".equals(unit) && !"kg".equals(unit)) {
        	
        	if (p.getPracticeCount() % 1 != 0) {
        		return 0;
        	}
        	
        } else {
        	
        	// 소수점 입력이 가능한 실천활동의 수량 검증
        	if (p.getPracticeCount() < 0.01) {
        		return 0;
        	}
        	
        	// 소수점 둘째 자리까지 입력 가능
        	if (Math.abs(p.getPracticeCount() * 100
        			- Math.round(p.getPracticeCount() * 100)) > 0.000001) {
        		return 0;
        	}
        }

        // 적립 포인트 계산
        int point = (int)(a.getActivityPoint() * p.getPracticeCount());

        // 이번 달 적립 포인트 조회
        int monthlyPoint = mapper.selectMonthlyPoint(p.getMemberNo());

        // 남은 적립 가능 포인트 계산
        int remainingPoint = 7000 - monthlyPoint;

        // 남은 적립 가능 포인트가 음수일 경우(7000p를 초과했을때 음수로 변환될 가능성이 있기 때문에 입력)
        if (remainingPoint < 0) {
            remainingPoint = 0;
        }

        // 월간 적립 한도 적용(새롭게 발생한 포인트가 남은 적립 가능 포인트보다 많으면 포인트 지급)
        if (point > remainingPoint) {
            point = remainingPoint;
        }

        // 최종 적립 포인트 저장
        p.setPracticePoint(point);

        // 실천활동 기록 등록
        return mapper.insertPractice(p);
    }
    
    // 개인별 실천활동 기록 조회
    public ArrayList<Practice> selectPracticeList(int memberNo, PageInfo pi) {
    	
    	int offset = (pi.getCurrentPage() - 1) * pi.getBoardLimit();
    	
    	RowBounds rowBounds = new RowBounds(offset, pi.getBoardLimit());
    	
    	return mapper.selectPracticeList(memberNo, rowBounds);
    }
    
    // 실천기록 페이징 정보 계산
    public PageInfo selectPageInfo(int memberNo, int currentPage) {
    	
    	int listCount = mapper.selectTotalPracticeCount(memberNo);
    	
    	int boardLimit = 10;
    	
    	int maxPage = Math.max(1, (int)Math.ceil((double)listCount / boardLimit));
    	
    	currentPage = Math.max(1, Math.min(currentPage, maxPage));
    	
    	return Pagination.getPageInfo(currentPage, listCount, boardLimit);
    }
    
    // 총 실천기록 수 조회
    public int selectTotalPracticeCount(int memberNo) {
    	return mapper.selectTotalPracticeCount(memberNo);
    }
    	
    // 이번 달 실천기록 수 조회
    public int selectMonthlyPracticeCount(int memberNo) {
    	return mapper.selectMonthlyPracticeCount(memberNo);
    }
    
    //총 적립 포인트 조회
    public int selectTotalPoint(int memberNo) {
    	return mapper.selectTotalPoint(memberNo);
    }
    
    // 검색 조건에 다른 실천기록 페이징 정보 계산
	public PageInfo selectSearchPageInfo(int memberNo, int cp, String startDate, String endDate,
			Integer activityNo) {
		
		// 검색 조건에 해당하는 실천기록 수 조회
		int listCount = mapper.selectSearchPracticeCount(memberNo, startDate, endDate, activityNo);
		
		int boardLimit = 10;
		
		int maxPage = Math.max(1,
				(int)Math.ceil((double)listCount / boardLimit));
		
		cp = Math.max(1, Math.min(cp, maxPage));
		
		return Pagination.getPageInfo(cp, listCount, boardLimit);
	}
	
	// 검색 조건에 따른 개인별 실천활동 기록 조회
	public ArrayList<Practice> selectSearchPracticeList(int memberNo, PageInfo pi, String startDate,
			String endDate, Integer activityNo) {
		
		int offset = (pi.getCurrentPage() -1) * pi.getBoardLimit();
		
		RowBounds rowBounds = new RowBounds(offset, pi.getBoardLimit());
		
		return mapper.selectSearchPracticeList(memberNo, startDate, endDate, activityNo, rowBounds);
	}

	// 실천활동 기록 수정
	public int updatePractice(Practice p) {

	    // 수정할 기존 실천활동 기록 조회
	    Practice oldPractice = mapper.selectPracticeOne(
	            p.getPracticeNo(), p.getMemberNo());

	    // 수정 가능한 실천활동 기록인지 확인
	    if (oldPractice == null) {
	        return 0;
	    }

	    // 실천 수량 검증
	    if (!Double.isFinite(p.getPracticeCount())
	            || p.getPracticeCount() <= 0) {
	        return 0;
	    }

	    // 변경할 실천활동의 기준 정보 조회
	    Activity a = mapper.selectActivityOne(p.getActivityNo());

	    // 존재하지 않는 실천활동인지 확인
	    if (a == null) {
	        return 0;
	    }

	    // 실천활동 단위 가져오기
	    String unit = a.getActivityUnit();

	    // 정수만 입력 가능한 실천활동의 수량 검증
	    if (!"km".equals(unit) && !"kWh".equals(unit)
	            && !"m³".equals(unit) && !"kg".equals(unit)) {

	        if (p.getPracticeCount() % 1 != 0) {
	            return 0;
	        }

	    } else {

	        // 소수점 입력이 가능한 실천활동의 수량 검증
	        if (p.getPracticeCount() < 0.01) {
	            return 0;
	        }

	        // 소수점 둘째 자리까지 입력 가능
	        if (Math.abs(p.getPracticeCount() * 100
	                - Math.round(p.getPracticeCount() * 100)) > 0.000001) {
	            return 0;
	        }
	    }

	    // 수정 후 적립 포인트 계산
	    int point = (int)(a.getActivityPoint() * p.getPracticeCount());

	    // 이번 달 적립 포인트 조회
	    int monthlyPoint = mapper.selectMonthlyPoint(p.getMemberNo());

	    // 기존 실천기록의 적립 포인트 제외
	    monthlyPoint = monthlyPoint - oldPractice.getPracticePoint();

	    // 남은 적립 가능 포인트 계산
	    int remainingPoint = 7000 - monthlyPoint;

	    // 남은 적립 가능 포인트가 음수일 경우
	    if (remainingPoint < 0) {
	        remainingPoint = 0;
	    }

	    // 월간 적립 한도 적용
	    if (point > remainingPoint) {
	        point = remainingPoint;
	    }

	    // 수정 후 최종 적립 포인트 저장
	    p.setPracticePoint(point);

	    // 실천활동 기록 수정
	    return mapper.updatePractice(p);
	}
	
	// 실천활동 기록 삭제
	public int deletePractice(int[] practiceNo, int memberNo) {
		
		// 실천활동 기록 삭제
		return mapper.deletePractice(practiceNo, memberNo);
	}
	
	// 월별 적립 포인트 조회
	public ArrayList<Practice> selectMonthlyPointList(int memberNo, String startDate, String endDate, Integer activityNo) {
		return mapper.selectMonthlyPointList(
				memberNo, startDate, endDate, activityNo);
	}
	
	// 활동별 적립 포인트 조회
	public ArrayList<Practice> selectActivityPointList(
			int memberNo, String startDate, String endDate, Integer activityNo) {
		return mapper.selectActivityPointList(
				memberNo, startDate, endDate, activityNo);
	}

	// 실천활동 기록 일괄 등록
	@Transactional
	public int insertPracticeList(ArrayList<Practice> practiceList) {

	    int result = 0;

	    // 활동별 실천기록 등록
	    for (Practice p : practiceList) {

	        int insertResult = insertPractice(p);

	        // 실천기록 등록 실패 시 전체 등록 취소
	        if (insertResult != 1) {

	            TransactionAspectSupport.currentTransactionStatus()
	                    .setRollbackOnly();

	            return 0;
	        }

	        result += insertResult;
	    }

	    return result;
	}

}