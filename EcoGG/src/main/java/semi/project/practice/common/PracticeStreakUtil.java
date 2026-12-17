package semi.project.practice.common;

import java.time.LocalDate;
import java.util.List;

public class PracticeStreakUtil {

	public static int getLongestStreak(List<java.sql.Date> dates) {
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
	
	// 현재 연속 실천 일수 계산
	public static int getCurrentStreak(List<java.sql.Date> dates) {
		int streak = 0;
		LocalDate targetDate = LocalDate.now();
		
		// 오늘 실천하지 않았다면 어제부터 확인
		if(!dates.contains(java.sql.Date.valueOf(targetDate))) {
			targetDate = targetDate.minusDays(1);
		}
		
		// 연속된 실천 날짜 확인
		for(int i = dates.size()-1; i >= 0; i--) {
			if(!dates.get(i).toLocalDate().equals(targetDate)) {
				break;
			}
			streak++;
			targetDate = targetDate.minusDays(1);
		}
		
		return streak;
	}
}
