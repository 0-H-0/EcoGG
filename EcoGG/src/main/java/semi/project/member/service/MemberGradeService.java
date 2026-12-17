package semi.project.member.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import semi.project.member.model.mapper.MemberMapper;
import semi.project.member.model.vo.MemberGradeHistory;

@Service
@RequiredArgsConstructor
public class MemberGradeService {
	
	private final MemberMapper mapper;
	
	// 현재 회원 등급의 유지에 필요한 포인트 반환
	public int getMaintenancePoint(int memberGrade) {
		switch(memberGrade) {
		case 1 : return 0;
		case 2 : return 2000;
		case 3 : return 4000;
		case 4 : return 6000;
		case 5 : return 10000;
		default : throw new IllegalArgumentException("잘못된 등급입니다.");
		}
	}
	
	// 다음 회원 등급으로 승급하는 데 필요한 포인트 반환
	public int getPromotionPoint(int memberGrade) {
		switch(memberGrade) {
		case 1 : return 1000;
		case 2 : return 5000;
		case 3 : return 10000;
		case 4 : return 15000;
		case 5 : return -1;
		default : throw new IllegalArgumentException("잘못된 등급입니다.");
		}
	}
	
	// 회원의 평가 포인트 및 기간에 따른 등급 평가
	@Transactional
	public void evaluateGrade(int memberNo) {
		MemberGradeHistory currentGrade = mapper.selectCurrentGradeHistory(memberNo);
		if(currentGrade == null) return;
		// 현재 시각이 평가 종료 시각 이전이 아닌 경우
		boolean isExpired = !LocalDateTime.now().isBefore(currentGrade.getEndDate());
		// 현재 등급 평가 기간 내 획득 포인트 조회
		int evaluationPoint = mapper.selectEvaluationPoint(currentGrade);
		int memberGrade = currentGrade.getMemberGrade();
		// 현재 등급의 승급 기준 충족 여부 확인
		boolean canPromote = (memberGrade < 5) && (evaluationPoint >= getPromotionPoint(memberGrade));
		// 현재 등급의 유지 기준 충족 여부 확인
		boolean canMaintain = evaluationPoint >= getMaintenancePoint(memberGrade);
		int nextGrade;
		String evaluationResult;
		if(canPromote) {
			nextGrade = memberGrade + 1;
			evaluationResult = "PROMOTION";
		} else if(!isExpired) {
			return;
		} else if(canMaintain) {
			nextGrade = memberGrade;
			evaluationResult = "MAINTAIN";
		} else {
			nextGrade = Math.max(1, memberGrade - 1);
			evaluationResult = "DEMOTION";
		}
		currentGrade.setEvaluationPoint(evaluationPoint);
		currentGrade.setEvaluationResult(evaluationResult);
		int result = mapper.completeGradeHistory(currentGrade);
		if(result != 1) throw new IllegalStateException("기존 등급 평가 이력 종료에 실패했습니다.");
		
		if(memberGrade != nextGrade) {
			int updateResult = mapper.updateMemberGrade(memberNo, nextGrade);
			if(updateResult != 1) throw new IllegalStateException("회원 등급 변경에 실패했습니다.");
		}
		
		// 새로운 등급 평가 기간 시작
		int insertResult = mapper.insertNextGradeHistory(memberNo, nextGrade);
		if(insertResult != 1) throw new IllegalStateException("새로운 등급 평가 이력 생성에 실패했습니다.");
	}
	
	// 평가 기간이 만료되었지만 아직 평가가 완료되지 않은 회원 조회
	public List<Integer> selectExpiredGradeMembers(){
		return mapper.selectExpiredGradeMembers();
	}
	
	// 마이페이지에 표시할 현재 등급 평가 정보 및 평가 포인트 조회
	public MemberGradeHistory selectGradeProgress(int memberNo) {
		MemberGradeHistory currentGrade = mapper.selectCurrentGradeHistory(memberNo);
		if(currentGrade == null) return null;
		int evaluationPoint = mapper.selectEvaluationPoint(currentGrade);
		currentGrade.setEvaluationPoint(evaluationPoint);
		return currentGrade;
	}
}
