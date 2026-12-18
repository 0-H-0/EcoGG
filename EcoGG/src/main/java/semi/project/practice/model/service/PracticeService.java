package semi.project.practice.model.service;

import java.sql.Date;
import java.util.ArrayList;
import java.util.List;

import org.apache.ibatis.session.RowBounds;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import lombok.RequiredArgsConstructor;
import semi.project.member.service.BadgeService;
import semi.project.member.service.MemberGradeService;
import semi.project.practice.common.Pagination;
import semi.project.practice.model.mapper.PracticeMapper;
import semi.project.practice.model.vo.Activity;
import semi.project.practice.model.vo.PageInfo;
import semi.project.practice.model.vo.Practice;

@Service
@RequiredArgsConstructor
public class PracticeService {

    private final PracticeMapper mapper;
    private final BadgeService bService;
    private final MemberGradeService gService;
    
    // 실천활동별 일일 포인트 적립 수량 한도
    public double getDailyLimit(int activityNo) {
    	
    	switch(activityNo) {
    		case 1: return 1;
    		case 2: return 100;
    		case 3: return 5;
    		case 4: return 5;
    		case 5: return 10;
    		case 6: return 5;
    		case 7: return 3;
    		case 8: return 20;
    		case 9: return 10;
    		case 10: return 1;
    		case 11: return 3;
    		case 12: return 2;
    		case 13: return 20;
    		case 14: return 5;
    		case 15: return 5;
    		case 16: return 10;
    		default: return 0;
    	}
    }
    
    //당일 활동별 누적 실천 수량 조회
    public double selectDailyPracticeCount(int memberNo, int activityNo) {
    	return mapper.selectDailyPracticeCount(memberNo, activityNo);
    }
    
    // 당일 활동별 누적 적립 포인트 조회
    public int selectDailyActivityPoint(int memberNo, int activityNo) {
    	return mapper.selectDailyActivityPoint(memberNo, activityNo);
    }
    
    // 해당 날짜의 실천활동 적립 포인트 재계산
    private boolean recalculateDailyPoint(int memberNo, int activityNo, Date practiceDate) {

        // 실천활동 정보 조회
        Activity a = mapper.selectActivityOne(activityNo);

        if (a == null) {
            return false;
        }

        // 해당 날짜의 유효한 실천기록 조회
        ArrayList<Practice> practiceList =
                mapper.selectDailyPracticeList(memberNo, activityNo, practiceDate);

        // 일일 적립 수량 한도
        double dailyLimit = getDailyLimit(activityNo);

        // 재계산 대상 기록의 기존 적립 포인트 합계
        int oldDailyPoint = 0;

        for (Practice p : practiceList) {
            oldDailyPoint += p.getPracticePoint();
        }

        // 이번 달 전체 적립 포인트 조회
        int monthlyPoint = mapper.selectMonthlyPoint(memberNo);

        // 재계산 대상 기록의 기존 포인트를 제외한 월간 적립 포인트
        int otherMonthlyPoint = monthlyPoint - oldDailyPoint;

        // 재계산에 사용할 수 있는 월간 잔여 포인트
        int remainingMonthlyPoint = Math.max(0, 120000 - otherMonthlyPoint);

        // 누적 실천 수량
        double totalCount = 0;

        // 재계산 과정에서 이미 배정한 포인트
        int allocatedPoint = 0;

        // 등록 순서대로 포인트 재계산
        for (Practice p : practiceList) {

            // 실천 수량 누적
            totalCount += p.getPracticeCount();

            // 일일 적립 수량 한도 적용
            double eligibleCount = Math.min(totalCount, dailyLimit);

            // 누적 실천 수량에 따른 적립 가능 포인트
            int totalPoint = (int)Math.floor(
                    eligibleCount * a.getActivityPoint() + 0.000001);

            // 월간 적립 한도 적용
            totalPoint = Math.min(totalPoint, remainingMonthlyPoint);

            // 현재 기록에 배정할 포인트 계산
            int point = Math.max(0, totalPoint - allocatedPoint);

            // 기존 포인트와 달라진 경우에만 DB 갱신
            if (p.getPracticePoint() != point) {

                p.setPracticePoint(point);

                int result = mapper.updatePracticePoint(p);

                // 포인트 갱신 실패
                if (result != 1) {
                    return false;
                }
            }

            // 배정한 포인트 누적
            allocatedPoint += point;
        }

        return true;
    }
    
    // 실천기록 목록의 예상 적립 포인트 계산
    private int[] calculateExpectedDailyPoint(
            ArrayList<Practice> practiceList,
            int activityNo,
            int remainingMonthlyPoint,
            int targetPracticeNo) {

        Activity a = mapper.selectActivityOne(activityNo);

        double dailyLimit = getDailyLimit(activityNo);

        double totalCount = 0;

        int allocatedPoint = 0;

        int targetPoint = 0;

        for (Practice p : practiceList) {

            // 실천 수량 누적
            totalCount += p.getPracticeCount();

            // 일일 적립 수량 한도 적용
            double eligibleCount = Math.min(totalCount, dailyLimit);

            // 누적 실천 수량에 따른 포인트 계산
            int totalPoint = (int)Math.floor(
                    eligibleCount * a.getActivityPoint() + 0.000001);

            // 월간 적립 한도 적용
            totalPoint = Math.min(totalPoint, remainingMonthlyPoint);

            // 현재 기록에 배정할 포인트 계산
            int point = Math.max(0, totalPoint - allocatedPoint);

            // 수정 대상 기록의 예상 포인트 저장
            if (p.getPracticeNo() == targetPracticeNo) {
                targetPoint = point;
            }

            allocatedPoint += point;
        }

        // 전체 적립 포인트와 수정 대상 기록의 포인트 반환
        return new int[] {allocatedPoint, targetPoint};
    }
    
    // 실천기록 수정 후 예상 포인트 조회
    public int[] selectUpdateExpectedPoint(
            int memberNo, int practiceNo,
            int activityNo, double practiceCount) {

        // 수정 대상 기존 기록 조회
        Practice oldPractice =
                mapper.selectPracticeOne(practiceNo, memberNo);

        if (oldPractice == null) {
            return null;
        }

        // 변경할 실천활동 정보 조회
        Activity a = mapper.selectActivityOne(activityNo);

        if (a == null) {
            return null;
        }

        // 실천 수량 검증
        if (!Double.isFinite(practiceCount) || practiceCount <= 0) {
            return null;
        }

        String unit = a.getActivityUnit();

        if (!"km".equals(unit) && !"kWh".equals(unit)
                && !"m³".equals(unit) && !"kg".equals(unit)) {

            if (practiceCount % 1 != 0) {
                return null;
            }

        } else {

            if (practiceCount < 0.01
                    || Math.abs(practiceCount * 100
                    - Math.round(practiceCount * 100)) > 0.000001) {

                return null;
            }
        }

        int oldActivityNo = oldPractice.getActivityNo();

        Date practiceDate = oldPractice.getPracticeDate();

        // 이번 달 전체 적립 포인트 조회
        int monthlyPoint = mapper.selectMonthlyPoint(memberNo);

        // 수정 전 실천활동의 기록 조회
        ArrayList<Practice> oldList =
                mapper.selectDailyPracticeList(
                        memberNo, oldActivityNo, practiceDate);

        // 기존 활동의 적립 포인트 합계
        int oldDailyPoint = 0;

        for (Practice p : oldList) {
            oldDailyPoint += p.getPracticePoint();
        }

        // 실천활동 종류를 변경하지 않은 경우
        if (oldActivityNo == activityNo) {

            for (Practice p : oldList) {

                if (p.getPracticeNo() == practiceNo) {
                    p.setPracticeCount(practiceCount);
                    break;
                }
            }

            int remainingPoint = Math.max(
                    0, 120000 - (monthlyPoint - oldDailyPoint));

            int[] expected = calculateExpectedDailyPoint(
                    oldList, activityNo,
                    remainingPoint, practiceNo);

            int difference = expected[0] - oldDailyPoint;

            return new int[] {expected[1], difference};
        }

        // 변경할 실천활동의 기존 기록 조회
        ArrayList<Practice> newList =
                mapper.selectDailyPracticeList(
                        memberNo, activityNo, practiceDate);

        int newDailyPoint = 0;

        for (Practice p : newList) {
            newDailyPoint += p.getPracticePoint();
        }

        // 기존 활동 목록에서 수정 대상 기록 제외
        for (int i = 0; i < oldList.size(); i++) {

            if (oldList.get(i).getPracticeNo() == practiceNo) {
                oldList.remove(i);
                break;
            }
        }

        // 수정 후 실천기록 정보 생성
        Practice newPractice = new Practice();

        newPractice.setPracticeNo(practiceNo);
        newPractice.setActivityNo(activityNo);
        newPractice.setMemberNo(memberNo);
        newPractice.setPracticeDate(practiceDate);
        newPractice.setPracticeCount(practiceCount);
        newPractice.setPracticePoint(0);

        // 기존 기록번호 순서에 맞게 추가
        int index = 0;

        while (index < newList.size()
                && newList.get(index).getPracticeNo() < practiceNo) {

            index++;
        }

        newList.add(index, newPractice);

        // 실제 수정 직후의 월간 적립 포인트
        int currentMonthlyPoint =
                monthlyPoint - oldPractice.getPracticePoint();

        // 기존 활동에 남아 있는 포인트
        int remainingOldDailyPoint =
                oldDailyPoint - oldPractice.getPracticePoint();

        // 기존 활동 재계산에 사용할 월간 한도
        int oldRemainingPoint = Math.max(
                0, 120000 - (currentMonthlyPoint - remainingOldDailyPoint));

        // 기존 활동의 예상 포인트 계산
        int[] oldExpected = calculateExpectedDailyPoint(
                oldList, oldActivityNo, oldRemainingPoint, practiceNo);

        // 기존 활동 재계산 결과 반영
        currentMonthlyPoint = currentMonthlyPoint
                - remainingOldDailyPoint + oldExpected[0];

        // 변경할 활동의 월간 잔여 한도 계산
        int newRemainingPoint = Math.max(
                0, 120000 - (currentMonthlyPoint - newDailyPoint));

        // 변경할 활동의 예상 포인트 계산
        int[] newExpected = calculateExpectedDailyPoint(
                newList, activityNo, newRemainingPoint, practiceNo);

        // 수정으로 인한 전체 적립 포인트 변동량
        int difference = oldExpected[0] + newExpected[0]
                - oldDailyPoint - newDailyPoint;

        return new int[] {newExpected[1], difference};
    }
    
    // 실천기록 삭제 후 예상 포인트 변동량 조회
    public int[] selectDeleteExpectedPoint(
            int[] practiceNo, int memberNo) {

        // 삭제 대상 기록이 없는 경우
        if (practiceNo == null || practiceNo.length == 0) {
            return null;
        }

        // 삭제 대상 실천기록 목록
        ArrayList<Practice> deleteList = new ArrayList<>();

        // 포인트 재계산 대상 목록
        ArrayList<Practice> recalculateList = new ArrayList<>();

        // 삭제할 기록의 기존 적립 포인트 합계
        int totalDeletePoint = 0;

        // 삭제 대상 실천기록 조회
        for (int no : practiceNo) {

            // 동일 기록의 중복 선택 방지
            for (Practice p : deleteList) {

                if (p.getPracticeNo() == no) {
                    return null;
                }
            }

            Practice oldPractice =
                    mapper.selectPracticeOne(no, memberNo);

            // 삭제할 수 없는 실천기록인 경우
            if (oldPractice == null) {
                return null;
            }

            deleteList.add(oldPractice);

            totalDeletePoint += oldPractice.getPracticePoint();

            // 동일 날짜, 동일 활동의 중복 재계산 방지
            boolean duplicate = false;

            for (Practice p : recalculateList) {

                if (p.getActivityNo() == oldPractice.getActivityNo()
                        && p.getPracticeDate().toLocalDate().equals(
                                oldPractice.getPracticeDate().toLocalDate())) {

                    duplicate = true;
                    break;
                }
            }

            // 중복되지 않는 재계산 대상만 저장
            if (!duplicate) {
                recalculateList.add(oldPractice);
            }
        }

        // 삭제 전 이번 달 전체 적립 포인트
        int monthlyPoint = mapper.selectMonthlyPoint(memberNo);

        // 선택한 실천기록이 삭제되었다고 가정
        int currentMonthlyPoint = monthlyPoint - totalDeletePoint;

        // 삭제된 날짜 및 활동별 예상 포인트 계산
        for (Practice target : recalculateList) {

            ArrayList<Practice> dailyList =
                    mapper.selectDailyPracticeList(
                            memberNo,
                            target.getActivityNo(),
                            target.getPracticeDate());

            // 삭제 대상 기록을 계산 목록에서 제외
            for (int i = dailyList.size() - 1; i >= 0; i--) {

                for (Practice deleted : deleteList) {

                    if (dailyList.get(i).getPracticeNo()
                            == deleted.getPracticeNo()) {

                        dailyList.remove(i);
                        break;
                    }
                }
            }

            // 삭제 후 남은 기록의 기존 포인트 합계
            int oldDailyPoint = 0;

            for (Practice p : dailyList) {

                oldDailyPoint += p.getPracticePoint();
            }

            // 재계산에 사용할 수 있는 월간 잔여 포인트
            int remainingPoint = Math.max(
                    0, 120000 - (currentMonthlyPoint - oldDailyPoint));

            // 삭제 후 예상 적립 포인트 계산
            int[] expected = calculateExpectedDailyPoint(
                    dailyList,
                    target.getActivityNo(),
                    remainingPoint,
                    0);

            // 포인트 재분배 결과 반영
            currentMonthlyPoint = currentMonthlyPoint
                    - oldDailyPoint + expected[0];
        }

        // 삭제 후 전체 적립 포인트 변동량
        int difference = currentMonthlyPoint - monthlyPoint;

        return new int[] {difference};
    }

    // 전체 실천활동 목록 조회
    public ArrayList<Activity> selectActivity() {
        return mapper.selectActivityList();
    }
    
    // 일일 적립 한도 정보가 포함된 실천활동 목록 조회
    public ArrayList<Activity> selectActivityWithDailyLimit(int memberNo) {

        ArrayList<Activity> list = mapper.selectActivityList();

        for (Activity a : list) {

            // 일일 적립 기준 수량 조회
            double dailyLimit = getDailyLimit(a.getActivityNo());

            // 일일 최대 적립 포인트 계산
            int dailyMaxPoint = (int)(dailyLimit * a.getActivityPoint());

            // 당일 누적 실천 수량 조회
            double dailyCount = selectDailyPracticeCount(
                    memberNo, a.getActivityNo());

            // 당일 누적 적립 포인트 조회
            int dailyPoint = selectDailyActivityPoint(
                    memberNo, a.getActivityNo());

            // 남은 일일 적립 가능 포인트 계산
            int dailyRemainingPoint = Math.max(0, dailyMaxPoint - dailyPoint);

            // 화면에 전달할 정보 저장
            a.setDailyLimit(dailyLimit);
            a.setDailyMaxPoint(dailyMaxPoint);
            a.setDailyCount(dailyCount);
            a.setDailyPoint(dailyPoint);
            a.setDailyRemainingPoint(dailyRemainingPoint);
        }

        return list;
    }
    
    // 실천기록 수정 시 일일 적립 한도 정보 조회
    public Activity selectUpdateDailyLimit(int memberNo, int activityNo, int practiceNo) {
		
    	// 수정할 기존 실천활동 기록 조회
    	Practice oldPractice = mapper.selectPracticeOne(practiceNo, memberNo);
    	
    	// 수정 가능한 실천기록인지 확인
    	if (oldPractice == null) {
    		return null;
    	}
    	
    	// 변경할 실천활동의 기준 정보 조회
    	Activity a = mapper.selectActivityOne(activityNo);
    	
    	// 존재하지 않는 실천활동인지 확인
    	if (a == null) {
    		return null;
    	}
    	
    	// 일일 적립 기준 수량 조회
    	double dailyLimit = getDailyLimit(activityNo);
    	
    	// 일일 최대 적립 포인트 계산
    	int dailyMaxPoint = (int)(dailyLimit * a.getActivityPoint());
    	
    	// 수정 대상 기록을 제외한 해당 날짜의 누적 실천 수량 조회
    	double dailyCount =mapper.selectUpdateDailyPracticeCount(memberNo, activityNo, practiceNo);
    	
    	// 수정 대상 기록을 제외한 해당 날짜의 누적 적립 포인트 조회
    	int dailyPoint = mapper.selectUpdateDailyActivityPoint(memberNo, activityNo, practiceNo);
    	
    	// 남은 일일 적립 가능 포인트 계산
    	int dailyRemainingPoint = Math.max(0, dailyMaxPoint - dailyPoint);
    	
    	// 수정 모달에 전달할 정보 저장
    	a.setDailyLimit(dailyLimit);
    	a.setDailyMaxPoint(dailyMaxPoint);
    	a.setDailyCount(dailyCount);
    	a.setDailyPoint(dailyPoint);
    	a.setDailyRemainingPoint(dailyRemainingPoint);
    	
    	return a;
	}

    // 특정 실천활동 조회
    public Activity selectActivityOne(int activityNo) {
        return mapper.selectActivityOne(activityNo);
    }
    
    // 이번 달 적립 포인트 조회
    public int selectMonthlyPoint(int memberNo) {
    	return mapper.selectMonthlyPoint(memberNo);
    }

    // 오늘 적립한 전체 포인트 조회
    public int selectTodayPoint(int memberNo) {
        return mapper.selectTodayPoint(memberNo);
    }

    // 전체 일일 최대 적립 포인트 계산
    public int getTotalDailyMaxPoint() {

        ArrayList<Activity> list = mapper.selectActivityList();

        int totalDailyMaxPoint = 0;

        for(Activity a : list){
            double dailyLimit = getDailyLimit(a.getActivityNo());

            totalDailyMaxPoint += (int)(dailyLimit * a.getActivityPoint());
        }

        return totalDailyMaxPoint;
    }

    // 검색 조건에 따른 일별 적립 포인트 조회
    public ArrayList<Practice> selectSearchDailyPointList(
            int memberNo, String startDate,
            String endDate, Integer activityNo) {

        return mapper.selectSearchDailyPointList(
                memberNo, startDate, endDate, activityNo);
    }

    // 실천활동 기록 등록
    @Transactional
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

        // 실천기록 최초 등록 시 포인트를 0P로 설정
        p.setPracticePoint(0);

        // 실천활동 기록 등록
        int result = mapper.insertPractice(p);

        // 실천기록 등록 실패
        if (result != 1) {
            TransactionAspectSupport.currentTransactionStatus()
                    .setRollbackOnly();

            return 0;
        }

        // 방금 등록한 실천기록 조회
        Practice newPractice = mapper.selectPracticeOne(
                p.getPracticeNo(), p.getMemberNo());

        // 등록한 실천기록 조회 실패
        if (newPractice == null) {
            TransactionAspectSupport.currentTransactionStatus()
                    .setRollbackOnly();

            return 0;
        }

        // 등록한 날짜의 실천활동 포인트 재계산
        boolean recalculateResult = recalculateDailyPoint(
                newPractice.getMemberNo(),
                newPractice.getActivityNo(),
                newPractice.getPracticeDate());

        // 포인트 재계산 실패 시 등록 취소
        if (!recalculateResult) {
            TransactionAspectSupport.currentTransactionStatus()
                    .setRollbackOnly();

            return 0;
        }
        
        // 실천활동 포인트 재계산 후 회원 등급 평가
        gService.evaluateGrade(p.getMemberNo());
        
        // 실천활동 포인트 재계산 후 획득 조건을 충족한 미보유 배지 자동 지급
        bService.checkAndGrantBadges(p.getMemberNo());
        
        return result;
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
    
    // 최근 6개월 월별 적립 포인트 조회
    public List<Practice> selectMonthlyPointList(int memberNo){
    	return mapper.selectMonthlyPointList(memberNo);
    }
    
    //회원의 전체 실천 날짜 조회
    public List<java.sql.Date> selectPracticeDates(int memberNo){
    	return mapper.selectPracticeDates(memberNo);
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
	
	// 지정한 활동 번호에 해당하는 누적 실천 기록 수 조회
	public int selectPracticeCountByActivityNos(int memberNo, List<Integer> activityNos) {
		return mapper.selectPracticeCountByActivityNos(memberNo, activityNos);
	}
	
	// 검색 조건에 따른 개인별 실천활동 기록 조회
	public ArrayList<Practice> selectSearchPracticeList(int memberNo, PageInfo pi, String startDate,
			String endDate, Integer activityNo) {
		
		int offset = (pi.getCurrentPage() -1) * pi.getBoardLimit();
		
		RowBounds rowBounds = new RowBounds(offset, pi.getBoardLimit());
		
		return mapper.selectSearchPracticeList(memberNo, startDate, endDate, activityNo, rowBounds);
	}

	// 실천활동 기록 수정
	@Transactional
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

	    // 수정 전 실천활동 번호 저장
	    int oldActivityNo = oldPractice.getActivityNo();

	    // 수정 후 실천활동 번호 저장
	    int newActivityNo = p.getActivityNo();

	    // 기존 실천 날짜 저장
	    Date practiceDate = oldPractice.getPracticeDate();

	    // 포인트 재계산 전 0P로 설정
	    p.setPracticePoint(0);

	    // 실천활동 기록 수정
	    int result = mapper.updatePractice(p);

	    // 실천기록 수정 실패
	    if (result != 1) {
	        TransactionAspectSupport.currentTransactionStatus()
	                .setRollbackOnly();

	        return 0;
	    }

	    // 실천활동 종류가 변경된 경우
	    if (oldActivityNo != newActivityNo) {

	        // 수정 전 실천활동의 포인트 재계산
	        boolean oldResult = recalculateDailyPoint(
	                p.getMemberNo(),
	                oldActivityNo,
	                practiceDate);

	        // 포인트 재계산 실패 시 수정 취소
	        if (!oldResult) {
	            TransactionAspectSupport.currentTransactionStatus()
	                    .setRollbackOnly();

	            return 0;
	        }
	    }

	    // 수정 후 실천활동의 포인트 재계산
	    boolean newResult = recalculateDailyPoint(
	            p.getMemberNo(),
	            newActivityNo,
	            practiceDate);

	    // 포인트 재계산 실패 시 수정 취소
	    if (!newResult) {
	        TransactionAspectSupport.currentTransactionStatus()
	                .setRollbackOnly();

	        return 0;
	    }
	    
	    // 실천활동 포인트 재계산 후 회원 등급 평가
	    gService.evaluateGrade(p.getMemberNo());
	    
	    // 실천활동 수정 후 배지 획득 조건 검사 및 자동 지급
	    bService.checkAndGrantBadges(p.getMemberNo());

	    return result;
	}
	
	// 실천활동 기록 삭제
	@Transactional
	public int deletePractice(int[] practiceNo, int memberNo) {

	    // 삭제 대상 기록이 없는 경우
	    if (practiceNo == null || practiceNo.length == 0) {
	        return 0;
	    }

	    // 포인트 재계산 대상 기록을 저장할 목록
	    ArrayList<Practice> recalculateList = new ArrayList<>();

	    // 삭제 전 실천기록 정보 조회
	    for (int no : practiceNo) {

	        Practice oldPractice = mapper.selectPracticeOne(
	                no, memberNo);

	        // 삭제할 수 없는 실천기록인 경우
	        if (oldPractice == null) {
	            return 0;
	        }

	        // 동일 날짜, 동일 활동의 중복 재계산 방지
	        boolean duplicate = false;

	        for (Practice p : recalculateList) {

	            if (p.getActivityNo() == oldPractice.getActivityNo()
	                    && p.getPracticeDate().toLocalDate().equals(
	                            oldPractice.getPracticeDate().toLocalDate())) {

	                duplicate = true;
	                break;
	            }
	        }

	        // 중복되지 않는 재계산 대상만 저장
	        if (!duplicate) {
	            recalculateList.add(oldPractice);
	        }
	    }

	    // 선택한 실천활동 기록 삭제
	    int result = mapper.deletePractice(practiceNo, memberNo);

	    // 선택한 기록이 모두 삭제되지 않은 경우
	    if (result != practiceNo.length) {
	        TransactionAspectSupport.currentTransactionStatus()
	                .setRollbackOnly();

	        return 0;
	    }

	    // 삭제된 날짜 및 활동별 포인트 재계산
	    for (Practice p : recalculateList) {

	        boolean recalculateResult = recalculateDailyPoint(
	                memberNo,
	                p.getActivityNo(),
	                p.getPracticeDate());

	        // 포인트 재계산 실패 시 전체 삭제 취소
	        if (!recalculateResult) {
	            TransactionAspectSupport.currentTransactionStatus()
	                    .setRollbackOnly();

	            return 0;
	        }
	    }

	    return result;
	}
	
	// 달력 표시용 월별 실천기록 조회
	public ArrayList<Practice> selectCalendarPracticeList(
			int memberNo, String monthStartDate) {
		return mapper.selectCalendarPracticeList(memberNo, monthStartDate);
	}

	
	// 이번 달 일별 적립 포인트 조회
	public ArrayList<Practice> selectDailyPointList(int memberNo) {
		return mapper.selectDailyPointList(
				memberNo);
	}
	
	// 활동별 적립 포인트 조회
	public ArrayList<Practice> selectActivityPointList(
			int memberNo, String startDate, String endDate, Integer activityNo) {
		return mapper.selectActivityPointList(
				memberNo, startDate, endDate, activityNo);
	}
	
	// 검색 조건에 따른 활동별 적립 포인트 조회
	public ArrayList<Practice> selectSearchActivityPointList(
	        int memberNo, String startDate, String endDate, Integer activityNo) {

	    return mapper.selectSearchActivityPointList(
	            memberNo, startDate, endDate, activityNo);
	}

	// 실천활동 기록 일괄 등록
	@Transactional
	public int insertPracticeList(ArrayList<Practice> practiceList) {

	    int result = 0;
	    
	    // 일괄 등록 번호 발급
	    int practiceBatchNo = mapper.selectPracticeBatchNo();

	    // 활동별 실천기록 등록
	    for (Practice p : practiceList) {
	    	
	    	// 동일한 일괄 등록 번호 설정
	    	p.setPracticeBatchNo(practiceBatchNo);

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