package semi.project.practice.model.mapper;

import java.sql.Date;
import java.util.ArrayList;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.session.RowBounds;

import semi.project.practice.model.vo.Activity;
import semi.project.practice.model.vo.Practice;

@Mapper
public interface PracticeMapper {

    // 전체 실천활동 목록 조회
    ArrayList<Activity> selectActivityList();

    // 특정 실천활동 조회
    Activity selectActivityOne(int activityNo);
    
    // 일괄 등록 번호 발급
	int selectPracticeBatchNo();
    
    // 실천활동 기록 등록
	int insertPractice(Practice p);
	
	// 이번 달 적립 포인트 조회
	int selectMonthlyPoint(int memberNo);
	
	// 오늘 적립한 전체 포인트 조회
	int selectTodayPoint(int memberNo);
	
	// 검색 조건에 따른 일별 적립 포인트 조회
	ArrayList<Practice> selectSearchDailyPointList(
			@Param("memberNo") int memberNo,
			@Param("startDate") String startDate,
			@Param("endDate") String endDate,
			@Param("activityNo") Integer activityNo);
	
	// 최근 6개월 월별 적립 포인트 조회
	List<Practice> selectMonthlyPointList(int memberNo);
	
	// 개인별 실천활동 기록 조회
	ArrayList<Practice> selectPracticeList(int memberNo, RowBounds rowBounds);
	
	// 총 실천기록 수 조회
	int selectTotalPracticeCount(int memberNo);
	
	// 이번 달 실천기록 수 조회
	int selectMonthlyPracticeCount(int memberNo);
	
	// 총 적립 포인트 조회
	int selectTotalPoint(int memberNo);
	
	// 검색 조건에 해당하는 실천기록 수 조회
	int selectSearchPracticeCount(@Param("memberNo") int memberNo, @Param("startDate") String startDate, @Param("endDate") String endDate,
			@Param("activityNo") Integer activityNo);
	
	// 검색 조건에 따른 개인별 실천활동 기록 조회
	ArrayList<Practice> selectSearchPracticeList(@Param("memberNo") int memberNo, @Param("startDate") String startDate, @Param("endDate") String endDate,
			@Param("activityNo") Integer activityNo, RowBounds rowBounds);
	
	// 수정할 기존 실천활동 기록 조회
	Practice selectPracticeOne(@Param("practiceNo") int practiceNo, @Param("memberNo") int memberNo);
	
	// 포인트 재계산 대상 실천기록 조회
	ArrayList<Practice> selectDailyPracticeList(
			@Param("memberNo") int memberNo,
			@Param("activityNo") int activityNo,
			@Param("practiceDate") Date practiceDate);
	
	// 실천활동 기록 수정
	int updatePractice(Practice p);
	
	// 실천기록 적립 포인트 재계산 결과 반영
	int updatePracticePoint(Practice p);
	
	// 실천활동 기록 삭제
	int deletePractice(@Param("practiceNo") int[] practiceNo, @Param("memberNo") int memberNo);
	
	// 달력 표시용 월별 실천기록 조회
	ArrayList<Practice> selectCalendarPracticeList(@Param("memberNo") int memberNo, @Param("monthStartDate")String monthStartDate);
	
	// 이번 달 일별 적립 포인트 조회
	ArrayList<Practice> selectDailyPointList(int memberNo);
	
	// 활동별 적립 포인트 조회
	ArrayList<Practice> selectActivityPointList(@Param("memberNo") int memberNo, @Param("startDate") String startDate, @Param("endDate") String endDate, @Param("activityNo") Integer activityNo);

	// 검색 조건에 따른 활동별 적립 포인트 조회
	ArrayList<Practice> selectSearchActivityPointList(
	        @Param("memberNo") int memberNo,
	        @Param("startDate") String startDate,
	        @Param("endDate") String endDate,
	        @Param("activityNo") Integer activityNo);
	
	// 당일 활동별 누적 실천 수량 조회
	double selectDailyPracticeCount(@Param("memberNo") int memberNo, @Param("activityNo") int activityNo);

	// 수정 대상 기록을 제외한 해당 날짜의 활동별 누적 수량 조회
	double selectUpdateDailyPracticeCount(@Param("memberNo") int memberNo, @Param("activityNo") int activityNo, @Param("practiceNo") int practiceNo);

	// 당일 활동별 누적 적립 포인트 조회
	int selectDailyActivityPoint(@Param("memberNo") int memberNo, @Param("activityNo") int activityNo);

	// 수정 대상 기록을 제외한 해당 날짜의 활동별 누적 적립 포인트 조회
	int selectUpdateDailyActivityPoint(@Param("memberNo") int memberNo, @Param("activityNo") int activityNo, @Param("practiceNo")int practiceNo);

	// 연속 실천 배지 계산을 위한 실천 날짜 조회
	List<java.sql.Date> selectPracticeDates(int memberNo);

	// 지정한 활동 번호에 해당하는 누적 실천 기록 수 조회
	int selectPracticeCountByActivityNos(
			@Param("memberNo") int memberNo, 
			@Param("activityNos") List<Integer> activityNos);
	
	// 회원이 실천한 활동 종류 수 조회
	int selectDistinctActivityCount(int memberNo);
	
	// 하루 동안 실천한 분야 수의 최댓값 조회
	int selectMaxDailyCategoryCount(int memberNo);
	
	// 날짜별 실천활동 종류 조회
	List<Practice> selectPracticeDaysAndActivities(int memberNo);
	
	

	
}
