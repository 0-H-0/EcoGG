package semi.project.practice.model.mapper;

import java.util.ArrayList;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.session.RowBounds;

import semi.project.practice.model.vo.Activity;
import semi.project.practice.model.vo.Practice;

@Mapper
public interface PracticeMapper {

    // 전체 실천활동 목록 조회
    ArrayList<Activity> selectActivityList();

    // 특정 실천활동 조회
    Activity selectActivityOne(int activityNo);
    
    // 실천활동 기록 등록
	int insertPractice(Practice p);
	
	// 이번 달 적립 포인트 조회
	int selectMonthlyPoint(int memberNo);
	
	// 개인별 실천활동 기록 조회
	ArrayList<Practice> selectPracticeList(int memberNo, RowBounds rowBounds);
	
	// 총 실천기록 수 조회
	int selectTotalPracticeCount(int memberNo);
	
	// 이번 달 실천기록 수 조회
	int selectMonthlyPracticeCount(int memberNo);
	
	// 총 적립 포인트 조회
	int selectTotalPoint(int memberNo);
	
}
