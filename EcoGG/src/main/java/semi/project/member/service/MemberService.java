package semi.project.member.service;

import java.util.HashMap;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import semi.project.member.exception.MemberException;
import semi.project.member.model.mapper.MemberMapper;
import semi.project.member.model.vo.Member;
import semi.project.member.model.vo.PasswordResetToken;

@Service
@RequiredArgsConstructor
public class MemberService {

	private final MemberMapper mapper;
	
	// 로그인 회원 정보 조회
	public Member login(Member member) {
		return mapper.login(member);
	}
	
	// 아이디 및 닉네임 중복 확인
	public int checkValue(HashMap<String, String> map) {
		return mapper.checkValue(map);
	}
	
	// 신규 회원 등록
	public int insertMember(Member member) {
		return mapper.insertMember(member);
	}
	
	
	// 아이디 찾기를 위한 회원 정보 일치 여부 확인
	public int checkMemberInfo(Member member) {
		return mapper.checkMemberInfo(member);
	}
	
	// 아이디 찾기 인증 완료 후 회원 아이디 조회
	public String findMemberId(Member member) {
		return mapper.findMemberId(member);
	}

	/** 아이디, 이름, 이메일과 일치하는 회원의 번호 조회
	 * @param member 사용자가 입력한 회원 정보
	 * @return 회원번호, 일치하는 회원이 없으면 null
	 */
	public Integer findMemberNo(Member member) {
		return mapper.findMemberNo(member);
	}
	
	/** 비밀번호 재설정 토큰 발급
	 * 회원 단위 잠금과 발급 제한을 적용하며, 기존 토큰 무효화와 신규 토큰 저장을 하나의 트랜잭션으로 처리한다.
	 * @param resetToken 회원번호 및 토큰 해시 정보 
	 * @return true : 발급 성공, false : 발급 조건 미충족
	 */
	@Transactional
	public boolean issueResetToken(PasswordResetToken resetToken) {
		int memberNo = resetToken.getMemberNo();
		
		// 동일 회원의 동시 발급 요청을 순차적으로 처리하기 위해 회원 행 잠금
		// 트랜잭션 종료 시 잠금 해제
		Integer lockedMemberNo = mapper.lockMember(memberNo);
		if(lockedMemberNo == null) return false;
		
		// 1분 이내 발급 이력이 있는 경우 재발급 제한
		int recentMinuteTokenCount = mapper.countRecentResetTokens(memberNo, 1);
		if(recentMinuteTokenCount > 0) return false;
		
		//1시간 이내 최대 5회까지 발급 허용
		int recentHourTokenCount = mapper.countRecentResetTokens(memberNo, 60);
		if(recentHourTokenCount >= 5) return false;
		
		// 가장 최근에 발급된 토큰만 사용할 수 있도록 기존 토큰 무효화
		mapper.revokeResetTokens(memberNo);
		
		// 신규 토큰 저장(유효시간 15분)
		int insertedTokenCount = mapper.insertResetToken(resetToken);
		
		if(insertedTokenCount == 1) {
			return true;
		} else {
			// 토큰 저장 실패 시 예외를 발생시켜 기존 토큰 무효화 작업까지 롤백
			throw new MemberException("비밀번호 재설정 과정 중 오류가 발생했습니다.");
		}
	}
	
	public int checkValidResetToken(String tokenHash) {
		return mapper.checkValidResetToken(tokenHash);
	}
}
