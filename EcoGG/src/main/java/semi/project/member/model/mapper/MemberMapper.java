package semi.project.member.model.mapper;

import java.time.LocalDateTime;
import java.util.Date;
import java.util.HashMap;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import semi.project.member.model.vo.Badge;
import semi.project.member.model.vo.Member;
import semi.project.member.model.vo.MemberGradeHistory;
import semi.project.member.model.vo.PasswordResetToken;
import semi.project.member.model.vo.SanctionInfo;

@Mapper
public interface MemberMapper {

	// 로그인 회원 정보 조회
	Member login(Member member);

	// 아이디 및 닉네임 중복 확인
	int checkValue(HashMap<String, String> map);

	// 신규 회원 정보 삽입
	int insertMember(Member member);
	
	// 신규 회원 최초 등급 평가 이력 등록
	int insertGradeHistory(int memberNo);
	
	// 아이디 찾기를 위한 회원 정보 일치 여부 확인
	int checkMemberInfo(Member member);
	
	// 아이디 찾기 인증 완료 후 회원 아이디 조회
	String findMemberId (Member member);

	// 아이디, 이름, 이메일과 일치하는 회원번호 조회
	Integer findMemberNo(Member member);
	
	// 지정된 시간(분) 이내의 토큰 발급 횟수 조회
	int countRecentResetTokens(@Param("memberNo") Integer memberNo, @Param("minutes") int minutes);

	// 미사용 상태이며 무효화되지 않은 기존 토큰 무효화
	int revokeResetTokens(Integer memberNo);

	// 신규 비밀번호 재설정 토큰 저장
	int insertResetToken(PasswordResetToken resetToken);

	// 동일 회원의 동시 토큰 발급 요청을 순차적으로 처리하기 위한 회원 행 잠금
	Integer lockMember(int memberNo);
	
	// 비밀번호 재설정 토큰의 유효성 확인
	int checkValidResetToken(String tokenHash);

	// 토큰 해시값에 해당하는 회원 번호 조회
	Integer findMemberNoByTokenHash(String tokenHash);

	// 토큰 유효성 재검증 및 사용 처리
	int consumeResetToken(@Param("tokenHash") String tokenHash, @Param("memberNo") Integer memberNo);

	// 회원 비밀번호 및 수정일 변경
	int updatePassword(Member member);
	
	// 회원 현재 상태 조회
	// 로그인 세션 갱신을 위한 회원 상태, 등급 및 프로필 테두리 조회
	Member getMemberSessionInfo(@Param("memberNo") int memberNo);
	
	// 회원의 현재 제재 정보 조회
	SanctionInfo getSanctionInfo(int memberNo);
	
	// 회원 번호를 기준으로 현재 비밀번호 해시 조회
	String findMemberPwd(int memberNo);

	// 회원 번호를 기준으로 마지막 닉네임 변경 일시 조회
	Date findNicknameUpdateDate(int memberNo);

	// 회원 번호를 기준으로 현재 회원 정보 조회
	Member findMemberByNo(int memberNo);

	// 회원 기본 정보 수정
	int updateMember(Member member);

	// 회원 상태를 INACTIVE로 변경하여 논리적 삭제 처리
	int withdrawMember(Member member);
	
	// 문의 접수 시점 이전의 가장 최근 회원 제재 사유 조회
	String findInquirySanctionReason(@Param("memberNo") int memberNo, @Param("inquiryDate") LocalDateTime inquiryDate);

	// 현재 회원 등급 조회
	String selectMemberGrade(int memberNo);
	
	// 회원 뱃지 보유 여부 확인
	int checkMemberBadge(@Param("memberNo") int memberNo, @Param("badgeNo") int badgeNo);

	// 회원 프로필 설정 변경
	int updateProfile(Member member);

	// 전체 뱃지 목록 및 회원의 획득 여부 조회
	List<Badge> selectBadges(int memberNo);

	// 회원이 획득한 최근 명예뱃지 최대 5개 조회
	List<Badge> selectRecentAcquiredBadges(@Param("memberNo") int memberNo);
	
	Badge selectRepresentativeBadge(int memberNo);
	
	int insertMemberBadge(@Param("memberNo") int memberNo, @Param("badgeNo") int badgeNo);
	
	int countMaintainedGrade(@Param("memberNo") int memberNo, @Param("grade") int grade);
	
	// 강등 이후 재승급한 평가 이력 수 조회
	int countRepromotions(int memberNo);
	
	// 회원의 현재 등급 평가 이력 조회
	MemberGradeHistory selectCurrentGradeHistory(int memberNo);
	
	// 현재 등급 평가 기간 내 획득 포인트 조회
	int selectEvaluationPoint(MemberGradeHistory gradeHistory);
	
	// 기존 회원 등급 평가 이력 종료
	int completeGradeHistory(MemberGradeHistory gradeHistory);
	
	// 회원 등급 변경
	int updateMemberGrade(@Param("memberNo") int memberNo, @Param("nextGrade") int nextGrade);
	
	// 새로운 회원 등급 평가 이력 생성
	int insertNextGradeHistory(@Param("memberNo") int memberNo, @Param("nextGrade") int nextGrade);
	
	// 평가 기간이 만료되었지만 아직 평가가 완료되지 않은 회원의 번호 조회
	List<Integer> selectExpiredGradeMembers();
	
	// 최근 6개월 월별 누적 탄소 감축량 조회
	List<Double> selectMonthlyCarbonList(int memberNo);
}
