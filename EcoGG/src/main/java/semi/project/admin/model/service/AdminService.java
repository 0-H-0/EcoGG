package semi.project.admin.model.service;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import semi.project.admin.model.mapper.AdminMapper;
import semi.project.admin.model.vo.SanctionReason;
import semi.project.admin.model.vo.WithdrawMember;
import semi.project.common.service.S3Service;
import semi.project.community.model.vo.Board;
import semi.project.community.model.vo.Reply;
import semi.project.member.model.vo.Member;
import semi.project.practice.model.vo.PageInfo;


@Service
@RequiredArgsConstructor
@Transactional
public class AdminService {
	
	private final AdminMapper mapper;
	private final S3Service s3Service;
	
	// 회원 전체 조회
	public int getMemberCount() {
		return mapper.getMemberCount();
	}
	
	// 게시글 수 전체 조회
	public int getBoardCount() {
		return mapper.getBoardCount();
	}
	
	// 댓글 수 전체 조회
	public int getReplyCount() {
		return mapper.getReplyCount();
	}
	
	// 전체 신고 접수 수 조회
	public int getReportCount() {
		return (int) s3Service.listKeys("reports/")
				.stream()
				.filter(key -> key.endsWith(".json"))
				.count();
	}

	// 최신 공지사항 조회
	public List<Board> selectRecentNoticeList() {
		return mapper.selectRecentNoticeList();
	}
	
	// 오늘 가입 회원 수 조회
	public int getTodayJoinMemberCount() {
		return mapper.getTodayJoinMemberCount();
	}
	
	// 정지 회원 수 조회
	public int getStopMemberCount() {
		return mapper.getStopMemberCount();
	}
	
	// 전체 회원 목록 조회
	public List<Member> getMemberList() {
		return mapper.getMemberList();
	}
	
	// 회원 정지
	public int suspendMember(int memberNo, int reasonNo, int sanctionDays) {
		
		// 1. 정지 기간 검증
		if(sanctionDays != 0 && sanctionDays != 1
		   && sanctionDays !=3 && sanctionDays != 7 && sanctionDays != 30) {
			throw new IllegalArgumentException("잘못된 정지 기간입니다.");
		}
		
		// 2. 정지 사유 검증
		if(mapper.checkSanctionReason(reasonNo) != 1) {
			throw new IllegalArgumentException("잘못된 정지 사유입니다.");
		}
		
		// 3. 회원 상태 변경
		int result = mapper.suspendMember(memberNo);
		
		// 4. 제재 이력 저장
		if(result == 1) {
			int sanctionResult = mapper.insertSanction(
					memberNo, reasonNo, sanctionDays);
			if(sanctionResult != 1) {
				throw new IllegalStateException("제재 이력 저장 실패");
			}
		}
		
		return result;
	}
	
	// 회원 정지 해제
	public int releaseMember(int memberNo) {
		
		// 1. 회원 상태 정상으로 변경
		int result = mapper.releaseMember(memberNo);
		
		// 2 제제 이력 상태 변경
		if(result == 1) {
			mapper.releaseSanction(memberNo);
		}
		
		return result;
	}
	
	// 정지 사유 전체 조회
	public List<SanctionReason> getSanctionReasonList() {
		return mapper.getSanctionReasonList();
	}

	public void releaseExpiredMembers() {
		
		// 1. 자동 정지 해제 기준 시간 조회
		Timestamp cutoff = mapper.getSanctionCutoff();
		
		// 2. 정지 기간이 만료된 회원 상태 변경
		int memberResult = mapper.releaseExpiredMembers(cutoff);
		
		// 3. 만료된 제재 이력 상태 변경
		int sanctionResult = mapper.expireSanctions(cutoff);
		
		// 4. 처리 결과 확인
//		if(memberResult > 0 || sanctionResult > 0) {
//			System.out.println("자동 정지 해제 회원 수 : " + memberResult);
//			System.out.println("만료된 제재 이력 수 : " + sanctionResult);
//		}
	}
	
	// 탈퇴 회원 목록 조회
	public List<WithdrawMember> getWithdrawMemberList() {
		return mapper.getWithdrawMemberList();
	}
	
	// 영구 삭제 가능 회원 수 조회
	public int getDeletableMemberCount() {
		return mapper.getDeletableMemberCount();
	}
	
	// 탈퇴 회원 영구 삭제
	@Transactional
	public int deleteWithdrawMember(int memberNo) {
		// 영구 삭제 대상 회원 확인 및 행 잠금
		Integer lockedMemberNo = mapper.lockDeletableMember(memberNo);
		if(lockedMemberNo == null) {
			return 0;
		}
		
		// 게시글, 댓글, 실천 활동, 대표 뱃지 회원 연결 해제
		mapper.detachMember("BOARD", memberNo);
		mapper.detachMember("REPLY", memberNo);
		mapper.detachMember("PRACTICE", memberNo);
		mapper.clearRepresentativeBadge(memberNo);
		
		// 좋아요, 비밀번호 재설정 토큰, 제재 기록 삭제
		mapper.deleteMemberRecords("BOARD_LIKE", memberNo);
		mapper.deleteMemberRecords("PASSWORD_RESET_TOKEN", memberNo);
		mapper.deleteMemberRecords("SANCTION", memberNo);
		// 획득 뱃지 및 등급 평가 이력 삭제
		mapper.deleteMemberRecords("MEMBER_BADGE", memberNo);
		mapper.deleteMemberRecords("MEMBER_GRADE_HISTORY", memberNo);
		
		// 탈퇴 회원 영구 삭제 및 결과 확인
		int result = mapper.deleteWithdrawMember(memberNo);
		if(result != 1) {
			throw new IllegalStateException("탈퇴 회원 영구 삭제에 실패했습니다.");
		}
		return result;
	}
	
	// 전체 게시글 수 조회
	public int getTotalBoardCount() {
		return mapper.getTotalBoardCount();
	}
	
	// 오늘 작성된 게시글 수 조회
	public int getTodayBoardCount() {
		return mapper.getTodayBoardCount();
	}
	
	// 삭제 게시글 수 조회
	public int getDeletedBoardCount() {
		return mapper.getDeletedBoardCount();
	}
	
	// 관리자 게시글 목록 조회 및 검색(페이징)
	public ArrayList<Board> getAdminBoardList(Integer categoryNo, String searchType, String keyword, String boardStatus, String sortBy, String sortOrder, PageInfo pi) {
		
		int offset = (pi.getCurrentPage() - 1) * pi.getBoardLimit();
		int limit = pi.getBoardLimit();
		
		return mapper.getAdminBoardList(categoryNo, searchType, keyword, boardStatus, sortBy, sortOrder, offset, limit);
	}
	
	// 검색 조건에 해당하는 전체 게시글 수 조회
	public int getAdminBoardListCount(Integer categoryNo, String searchType, String keyword, String boardStatus) {
		return mapper.getAdminBoardListCount(categoryNo, searchType, keyword, boardStatus);
	}
	
	// 관리자 게시글 상세 조회
	public Board getAdminBoardDetail(int boardNo) {
		return mapper.getAdminBoardDetail(boardNo);
	}
	
	// 관리자 게시글 수정
	public int updateAdminBoard(Board board) {
		return mapper.updateAdminBoard(board);
	}
	
	// 관리자 게시글 삭제 및 복구
	public int updateAdminBoardStatus(int boardNo, String boardStatus) {
		return mapper.updateAdminBoardStatus(boardNo, boardStatus);
	}
	
	// 관리자 게시글 일괄 삭제 및 복구
	public int updateAdminBoardStatusList(ArrayList<Integer> boardNos, String boardStatus) {
		return mapper.updateAdminBoardStatusList(boardNos, boardStatus);
	}
	
	// 전체 댓글 수 조회
	public int getTotalReplyCount() {
		return mapper.getTotalReplyCount();
	}
	
	// 오늘 작성된 댓글 수 조회
	public int getTodayReplyCount() {
		return mapper.getTodayReplyCount();
	}
	
	// 삭제된 댓글 수 조회
	public int getDeletedReplyCount() {
		return mapper.getDeletedReplyCount();
	}
	
	// 검색 조건에 따른 댓글 목록 조회 (페이징)
	public ArrayList<Reply> getAdminReplyList(Integer categoryNo, String searchType, String keyword, String replyStatus, String sortOrder, PageInfo pi) {
		int offset = (pi.getCurrentPage() - 1) * pi.getBoardLimit();
		int limit = pi.getBoardLimit();
		
		return mapper.getAdminReplyList(categoryNo, searchType, keyword, replyStatus, sortOrder, offset, limit);
	}
	
	// 검색 조건에 해당하는 전체 댓글 수 조회
	public int getAdminReplyListCount(Integer categoryNo, String searchType, String keyword, String replyStatus) {
		return mapper.getAdminReplyListCount(categoryNo, searchType, keyword, replyStatus);
	}
	
	// 관리자 댓글 상세보기
	public Reply getAdminReplyDetail(int replyNo) {
		return mapper.getAdminReplyDetail(replyNo);
	}
	
	// 관리자 댓글 개별 삭제 및 복구
	public int updateAdminReplyStatus(int replyNo, String replyStatus) {
		return mapper.updateAdminReplyStatus(replyNo, replyStatus);
	}
	
	// 관리자 댓글 일괄 삭제 및 복구
	public int updateAdminReplyStatusList(ArrayList<Integer> replyNos, String replyStatus) {
		return mapper.updateAdminReplyStatusList(replyNos, replyStatus);
	}
	
	
}
