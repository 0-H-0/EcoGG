package semi.project.member.service;

import java.time.LocalDateTime;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import lombok.RequiredArgsConstructor;
import semi.project.common.service.S3Service;
import semi.project.member.exception.MemberException;
import semi.project.member.model.mapper.MemberMapper;
import semi.project.member.model.vo.Badge;
import semi.project.member.model.vo.Member;
import semi.project.member.model.vo.PasswordResetToken;
import semi.project.member.model.vo.SanctionInfo;

@Service
@RequiredArgsConstructor
public class MemberService {

	private final BCryptPasswordEncoder bcrypt;	
	private final MemberMapper mapper;
	private final S3Service sService;
	
	// 로그인 회원 정보 조회
	public Member login(Member member) {
		return mapper.login(member);
	}
	
	
	// 아이디 및 닉네임 중복 확인
	public int checkValue(HashMap<String, String> map) {
		return mapper.checkValue(map);
	}
	
	/** 신규 회원 정보 및 최초 등급 평가 이력 등록
	 * 회원 정보와 등급 평가 이력 등록을 하나의 트랜잭션으로 처리한다.
	 * @param member 신규 회원 정보
	 * @return 1: 회원가입 성공, 0: 회원가입 실패
	 * @throws IllegalStateException 회원 정보 또는 등급 평가 이력 등록 오류
	 */
	@Transactional
	public int insertMember(Member member) {
		// 신규 회원 정보 등록
		int result = mapper.insertMember(member);
		if(result == 0) return 0;
		if(result != 1) throw new IllegalStateException("회원 정보 등록 오류");
		
		// 신규 회원의 최초 1등급 평가 이력 등록
		int historyResult = mapper.insertGradeHistory(member.getMemberNo());
		
		// 등급 평가 이력 등록 실패 시 회원 정보 등록까지 롤백
		if(historyResult != 1) throw new IllegalStateException("최초 등급 평가 이력 등록 실패");
		
		return 1;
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
		
		// 행 잠금 이후 회원 상태를 재검증하여 탈퇴 회원의 비밀번호 재설정 차단
		Member dbMember = mapper.getMemberSessionInfo(memberNo);
		String memberStatus = dbMember == null ? null : dbMember.getMemberStatus();
		if(!("ACTIVE".equals(memberStatus) || "SUSPENDED".equals(memberStatus))) return false;
			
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
	
	/** 비밀번호 재설정 토큰의 유효성 확인
	 * @param tokenHash SHA-256으로 해시 처리된 토큰
	 * @return 유효한 토큰의 개수 (1: 유효, 0: 유효하지 않음)
	 */
	public int checkValidResetToken(String tokenHash) {
		return mapper.checkValidResetToken(tokenHash);
	}

	/** 토큰 사용 처리와 비밀번호 변경을 하나의 트랜잭션으로 관리한다.
	 * @param tokenHash SHA-256으로 해시 처리된 토큰
	 * @param memberPwd 회원이 입력한 새로운 비밀번호
	 * @return 1: 비밀번호 변경 성공, 0: 유효하지 않은 토큰 또는 비밀번호 재설정이 불가능한 회원
	 * @throws IllegalStateException 토큰 사용 처리 또는 비밀번호 변경에 실패한 경우
	 */
	@Transactional
	public int resetPassword(String tokenHash, String memberPwd) {
		// 토큰 해시값을 통해 비밀번호를 변경할 회원 조회
		Integer memberNo = mapper.findMemberNoByTokenHash(tokenHash);
		if(memberNo == null) return 0;
		
		// 동일 회원의 토큰 발급 및 비밀번호 변경 요청을 순차적으로 처리하기 위해 회원 행 잠금
		Integer lockedMemberNo = mapper.lockMember(memberNo);
		if(lockedMemberNo == null) return 0;
		
		// 행 잠금 이후 회원 상태를 재검증하여 탈퇴 회원의 비밀번호 재설정 차단
		Member dbMember = mapper.getMemberSessionInfo(memberNo);
		String memberStatus = dbMember == null ? null : dbMember.getMemberStatus();
		if(!("ACTIVE".equals(memberStatus) || "SUSPENDED".equals(memberStatus))) return 0;
		
		// 토큰의 만료, 사용 및 폐기 여부를 재검증하면서 토큰 사용 처리
		int result = mapper.consumeResetToken(tokenHash, memberNo);
		if(result == 0) return 0;
		
		// 비정상적인 토큰 처리 결과 발생 시 예외를 발생시켜 트랜잭션 롤백
		if(result != 1) throw new IllegalStateException("토큰 사용 처리 오류");
		
		// 새로운 비밀번호를 BCrypt 방식으로 해시 처리
		String encodedPwd = bcrypt.encode(memberPwd);
		
		// 비밀번호 변경에 필요한 회원 정보 설정
		Member member= new Member();
		member.setMemberNo(memberNo);
		member.setMemberPwd(encodedPwd);
		
		// 회원 비밀번호 변경
		int updateResult = mapper.updatePassword(member);
		
		// 비밀번호 변경 실패 시 토큰 사용 처리까지 함께 롤백
		if(updateResult != 1) throw new IllegalStateException("비밀번호 변경 처리 실패");
		return 1;
		
	}
	
	// 회원의 현재 상태 조회
	// 로그인 세션 갱신을 위한 최신 회원 정보 조회
	public Member getMemberSessionInfo(int memberNo) {
		return mapper.getMemberSessionInfo(memberNo);
	}
	
	// 회원의 현재 제재 정보 조회
	public SanctionInfo getSanctionInfo(int memberNo) {
		return mapper.getSanctionInfo(memberNo);
	}
	
	// 회원 번호를 기준으로 현재 비밀번호 해시 조회
	public String findMemberPwd (int memberNo) {
		return mapper.findMemberPwd(memberNo);
	}

	// 회원 번호를 기준으로 마지막 닉네임 변경 일시 조회
	public Date findNicknameUpdateDate(int memberNo) {
		return mapper.findNicknameUpdateDate(memberNo);
	}

	// 회원 번호를 기준으로 현재 회원 정보 조회
	public Member findMemberByNo(int memberNo) {
		return mapper.findMemberByNo(memberNo);
	}

	// 회원 기본 정보 수정
	public int updateMember(Member member) {
		return mapper.updateMember(member);
	}

	/** 로그인 회원의 비밀번호 변경 및 기존 비밀번호 재설정 토큰 폐기
	 * 회원 행을 잠근 후 본인 확인 당시의 비밀번호와 현재 비밀번호를 비교하여 검증한다.
	 * 비밀번호 변경과 재설정 토큰 폐기를 하나의 트랜잭션으로 처리한다.
	 * @param memberNo 비밀번호를 변경할 회원 번호
	 * @param memberPwd 변경할 새 비밀번호 원문
	 * @param verifiedPwd 본인 확인 당시의 비밀번호 해시값
	 * @return 1: 변경 성공, -2: 기존 비밀번호와 동일, -3: 본인 확인 이후 비밀번호 변경,
	 * 			-4: 유효하지 않은 회원 상태 또는 회원 및 비밀번호 정보 없음
	 * @throws IllegalStateException 비밀번호 변경 처리 결과가 1이 아닌 경우
	 */
	@Transactional
	public int changePassword(int memberNo, String memberPwd, String verifiedPwd) {
		// 동시에 비밀번호가 변경되는 것을 방지하기 위해 회원 행 잠금
		Integer lockedMemberNo = mapper.lockMember(memberNo);
		if(lockedMemberNo == null) return -4;
		
		// 행 잠금 이후 정상 회원 여부를 재검증하여 이용정지 및 탈퇴 회원의 비밀번호 변경 차단
		Member dbMember = mapper.getMemberSessionInfo(memberNo);
		String memberStatus = dbMember == null ? null : dbMember.getMemberStatus();
		if(!"ACTIVE".equals(memberStatus)) return -4;
		
		// DB에 저장된 현재 비밀번호 해시값 조회
		String encodedPwd = mapper.findMemberPwd(memberNo);
		if(encodedPwd == null) return -4;
		
		// 본인 확인 이후 비밀번호가 변경되었는지 검증
		if(!encodedPwd.equals(verifiedPwd)) return -3;
		
		// 새 비밀번호와 기존 비밀번호의 동일 여부 검증
		if(bcrypt.matches(memberPwd, encodedPwd)) return -2;
		
		// 새 비밀번호 BCrypt 암호화
		String newEncodedPwd = bcrypt.encode(memberPwd);
		
		// 비밀번호 변경에 필요한 회원 정보 설정
		Member member = new Member();
		member.setMemberNo(memberNo);
		member.setMemberPwd(newEncodedPwd);
		
		// DB 비밀번호 변경
		int updateResult = mapper.updatePassword(member);
		
		// 비밀번호 변경 실패 시 예외를 발생시켜 트랜잭션 롤백
		if(updateResult != 1) throw new IllegalStateException("비밀번호 변경 처리 실패");
		
		// 기존에 발급된 유효한 비밀번호 재설정 토큰 폐기
		mapper.revokeResetTokens(memberNo);
		return 1;
	}

	/** 회원 탈퇴 및 기존 비밀번호 재설정 토큰 무효화
	 * @param member 탈퇴할 회원 번호 및 검증된 비밀번호 해시
	 * @return 1: 탈퇴 성공, 0: 탈퇴 조건 불충족
	 * @throws IllegalStateException 예상하지 못한 회원 상태 변경 결과 발생
	 */
	@Transactional
	public int withdrawMember(Member member) {
		// 회원 개인정보 제거 및 회원 상태를 INACTIVE로 변경
		int withdrawResult = mapper.withdrawMember(member);
		
		// 탈퇴 처리 결과 확인
		if(withdrawResult == 0) return withdrawResult;
		if(withdrawResult != 1) throw new IllegalStateException("회원 탈퇴 처리 실패");
		
		// 기존 비밀번호 재설정 토큰 무효화
		mapper.revokeResetTokens(member.getMemberNo());
		
		return withdrawResult;
	}
	
	// 문의 접수 시점을 기준으로 가장 최근 회원 제재 사유 조회
	public String findInquirySanctionReason(int memberNo, LocalDateTime inquiryDate) {
		return mapper.findInquirySanctionReason(memberNo, inquiryDate);
	}


	/** 회원 프로필 설정 변경
	 * @param member 변경할 프로필 정보
	 * @return 프로필 설정 변경 결과
	 */
	@Transactional
	public int updateProfile(Member member, MultipartFile photo) {
		mapper.lockMember(member.getMemberNo());
		Member oldMember = mapper.findMemberByNo(member.getMemberNo());
		if(oldMember == null) return 0;
		String newPhotoKey = null;
		// 현재 회원 등급 조회
		String memberGrade = oldMember.getSeparateMem();
		
		// 회원 등급 조회 실패
		if(memberGrade == null) return 0;
		
		// 일반 회원의 프로필 테두리 사용 권한 검증
		if(member.getProfileBorder() != null && !"Y".equals(memberGrade)) {
			if(member.getProfileBorder() > Integer.parseInt(memberGrade)) return -2;
		}
		
		// 대표 뱃지 보유 여부 검증
		if(member.getRepresentativeBadgeNo() != null) {
			int badgeCount = mapper.checkMemberBadge(member.getMemberNo(), member.getRepresentativeBadgeNo());
			if(badgeCount == 0) return -2;
		}
		if("PHOTO".equals(member.getProfileType()) && photo == null) {
			if(!"PHOTO".equals(oldMember.getProfileType())) return -2;
			member.setProfileImage(oldMember.getProfileImage());
		}
		if("PHOTO".equals(member.getProfileType()) && photo != null && !photo.isEmpty()) {
			String extension; 
			if(photo.getContentType() == null) return -4;
			switch(photo.getContentType()) {
			case "image/jpeg" : extension = "jpg"; break;
			case "image/png" : extension = "png"; break;
			case "image/gif" : extension = "gif"; break;
			default : return -4;
			}
			String fileName = (UUID.randomUUID() + "." + extension);
			String key = "profile/" + member.getMemberNo() + "/" + fileName;
			try {
				sService.uploadImage(key, photo);
				member.setProfileImage(key);
				newPhotoKey = key;
			} catch(RuntimeException e) {
				e.printStackTrace();
				deleteProfileImageSafely(key);
				throw e;
			}
		}
		boolean shouldDeleteOldPhoto = "PHOTO".equals(oldMember.getProfileType()) && !Objects.equals(oldMember.getProfileImage(), member.getProfileImage());
		final String uploadedPhotoKey = newPhotoKey;
		boolean synchronizationRegistered = false;
		try {
			int result = mapper.updateProfile(member); 
			TransactionSynchronizationManager.registerSynchronization(
					new TransactionSynchronization() {
						@Override
						public void afterCommit() {
							if(shouldDeleteOldPhoto && result > 0) {
								deleteProfileImageSafely(oldMember.getProfileImage());
							}
						}
						@Override
						public void afterCompletion(int status) {
							if(status == STATUS_ROLLED_BACK && uploadedPhotoKey != null) {
								deleteProfileImageSafely(uploadedPhotoKey);
							}
						}
					}
					);
			synchronizationRegistered = true;
			if(result <= 0 && newPhotoKey != null) deleteProfileImageSafely(newPhotoKey);
			return result;
		} catch(RuntimeException e) {
			e.printStackTrace();
			if(!synchronizationRegistered) deleteProfileImageSafely(newPhotoKey);
			throw e;
		}
	}
	
	private void deleteProfileImageSafely(String key) {
		if(key == null || key.isBlank()) return;
		try {
			sService.deleteImage(key);
		} catch(RuntimeException e) {
			e.printStackTrace();
		}
	}

	// 전체 뱃지 목록 및 회원의 획득 여부 조회
	public List<Badge> selectBadges(int memberNo) {
		return mapper.selectBadges(memberNo);
	}
	
	public Badge selectRepresentativeBadge(int memberNo) {
		return mapper.selectRepresentativeBadge(memberNo);
	}

	// 회원이 획득한 최근 명예뱃지 최대 5개 조회
	public List<Badge> selectRecentAcquiredBadges(int memberNo) {
		return mapper.selectRecentAcquiredBadges(memberNo);
	}
	
	// 최근 6개월 월별 누적 탄소 감축량 조회
	public List<Double> selectMonthlyCarbonList(int memberNo){
		return mapper.selectMonthlyCarbonList(memberNo);
	}
}
