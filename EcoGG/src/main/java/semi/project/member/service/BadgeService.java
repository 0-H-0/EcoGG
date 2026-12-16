package semi.project.member.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import semi.project.member.model.mapper.MemberMapper;
import semi.project.member.model.vo.Badge;
import semi.project.practice.model.mapper.PracticeMapper;
import semi.project.practice.model.vo.Practice;

@Service
@RequiredArgsConstructor
public class BadgeService {
	
	private final MemberMapper mem;
	private final PracticeMapper prac;
	
	@Transactional
	public void checkAndGrantBadges(int memberNo) {
		mem.lockMember(memberNo);
		List<Badge> badges = mem.selectBadges(memberNo);
		int totalCount = prac.selectTotalPracticeCount(memberNo);
		int totalPoint = prac.selectTotalPoint(memberNo);
		// 회원의 실천 날짜 조회
		List<java.sql.Date> dates = prac.selectPracticeDates(memberNo);
		// 최장 연속 실천 일수 계산
		int longestStreak = getLongestStreak(dates);
		// 분야별 누적 실천기록 수 조회
		int energyCount = prac.selectPracticeCountByActivityNos(memberNo, List.of(1));
		int carCount = prac.selectPracticeCountByActivityNos(memberNo, List.of(16));
		int greenCount = prac.selectPracticeCountByActivityNos(memberNo, List.of(2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15));
		// 이번 달 실천기록 수 조회
		int monthlyCount = prac.selectMonthlyPracticeCount(memberNo);
		// 현재 회원 등급 조회
		String memberGrade = mem.selectMemberGrade(memberNo);
		// 회원이 실천한 활동 종류 수 조회
		int activityCount = prac.selectDistinctActivityCount(memberNo);
		// 하루 동안 실천한 분야 수의 최댓값 조회
		int maxDailyCategoryCount = prac.selectMaxDailyCategoryCount(memberNo);
		// 날짜별 실천활동 조회
		List<Practice> records = prac.selectPracticeDaysAndActivities(memberNo);
		
		for(Badge badge : badges) {
			if(badge.isOwned()) continue;
			boolean isEligible = false;
			if("TOTAL_COUNT".equals(badge.getConditionType())) {
				isEligible = totalCount >= badge.getConditionValue();
			} else if("TOTAL_POINT".equals(badge.getConditionType())) {
				isEligible = totalPoint >= badge.getConditionValue();
			} else if("STREAK".equals(badge.getConditionType())) {
				isEligible = longestStreak >= badge.getConditionValue();
			} else if ("ENERGY_COUNT".equals(badge.getConditionType())) {
			    isEligible = energyCount >= badge.getConditionValue();
			} else if ("CAR_COUNT".equals(badge.getConditionType())) {
			    isEligible = carCount >= badge.getConditionValue();
			} else if ("GREEN_COUNT".equals(badge.getConditionType())) {
			    isEligible = greenCount >= badge.getConditionValue();
			} else if ("ALL_CATEGORY_COUNT".equals(badge.getConditionType())) {
			    isEligible = energyCount >= badge.getConditionValue() && carCount >= badge.getConditionValue() && greenCount >= badge.getConditionValue();
			} else if ("MONTHLY_GOAL".equals(badge.getConditionType())) {
			    isEligible = monthlyCount >= badge.getConditionValue();
			} else if ("GRADE_REACH".equals(badge.getConditionType())) {
			    isEligible = String.valueOf(badge.getConditionValue()).equals(memberGrade);
			} else if ("ALL_ACTIVITY".equals(badge.getConditionType())) {
			    isEligible = activityCount >= badge.getConditionValue();
			} else if ("DAILY_ALL_CATEGORY".equals(badge.getConditionType())) {
			    isEligible = maxDailyCategoryCount >= badge.getConditionValue();
			} else if ("EXACT_COUNT".equals(badge.getConditionType())) {
			    isEligible = totalCount >= badge.getConditionValue();
			} else if ("PERFECT_WEEK".equals(badge.getConditionType())) {
			    isEligible = hasPerfectWeek(records, badge.getConditionValue());
			} else if ("GRADE_MAINTAIN".equals(badge.getConditionType())) {
			    isEligible = mem.countMaintainedGrade(memberNo, badge.getConditionValue()) > 0;
		    } else if ("REPROMOTION".equals(badge.getConditionType())) {
		        isEligible = mem.countRepromotions(memberNo) > 0;
		    }
			
			
			if(isEligible) {
				mem.insertMemberBadge(memberNo, badge.getBadgeNo());
			}
		}
	}
	
	private int getLongestStreak(List<java.sql.Date> dates) {
		int streak = 0;
		int maxStreak = 0;
		LocalDate previousDate = null;
		
		for(java.sql.Date date : dates) {
			LocalDate currentDate = date.toLocalDate();
			// 연속된 날짜인지 확인
			if(previousDate != null && currentDate.equals(previousDate.plusDays(1))) {
				streak++;
			} else {
				streak = 1;
			}
			// 최장 연속 일수 갱신
			maxStreak = Math.max(streak, maxStreak);
			// 이전 날짜 저장
			previousDate = currentDate;
		}
		
		return maxStreak;
	}
	
	private boolean hasPerfectWeek(List<Practice> records, int requiredDays) {

	    if (requiredDays <= 0) return false;

	    for (int i = 0; i < records.size(); i++) {

	        LocalDate start = records.get(i).getPracticeDate().toLocalDate();

	        // 같은 날짜를 시작일로 중복 검사하지 않음
	        if (i > 0 && start.equals(
	                records.get(i - 1).getPracticeDate().toLocalDate())) {
	            continue;
	        }

	        LocalDate end = start.plusDays(requiredDays - 1);
	        LocalDate previousDate = null;

	        int dayCount = 0;
	        boolean energy = false;
	        boolean car = false;
	        boolean green = false;

	        for (int j = i; j < records.size(); j++) {

	            Practice record = records.get(j);
	            LocalDate date = record.getPracticeDate().toLocalDate();

	            if (date.isAfter(end)) break;

	            // 같은 날은 하루로 계산
	            if (!date.equals(previousDate)) {
	                dayCount++;
	                previousDate = date;
	            }

	            int activityNo = record.getActivityNo();

	            if (activityNo == 1) energy = true;
	            else if (activityNo == 16) car = true;
	            else if (activityNo >= 2 && activityNo <= 15) green = true;
	        }

	        if (dayCount == requiredDays && energy && car && green) {
	            return true;
	        }
	    }

	    return false;
	}
}
