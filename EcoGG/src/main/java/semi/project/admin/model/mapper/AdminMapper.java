package semi.project.admin.model.mapper;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import semi.project.admin.model.vo.SanctionReason;
import semi.project.admin.model.vo.WithdrawMember;
import semi.project.community.model.vo.Board;
import semi.project.community.model.vo.Reply;
import semi.project.member.model.vo.Member;
import semi.project.practice.model.vo.PageInfo;

@Mapper
public interface AdminMapper {

	// 회원 전체 조회
	int getMemberCount();
	
	// 게시글 수 전체 조회
	int getBoardCount();
	
	// 댓글 수 전체 조회
	int getReplyCount();
	
	// 최신 공지사항 조회
	List<Board> selectRecentNoticeList();
	
	// 오늘 가입 회원 수 조회
	int getTodayJoinMemberCount();
	
	// 정지 회원 수 조회
	int getStopMemberCount();
	
	// 전체 회원 목록 조회
	List<Member> getMemberList();
	
	// 신고 대상 회원 현재 상태 조회
	Member getReportMemberStatus(@Param("memberNo") int memberNo);
	
	// 신고 관련 회원 닉네임 조회
	List<Member> getReportMemberList(@Param("memberNos") List<Integer> memberNos);
	
	// 회원 정지
	int suspendMember(int memberNo);
	
	// 회원 정지 해제
	int releaseMember(int memberNo);
	
	// 정지 사유 전체 조회
	List<SanctionReason> getSanctionReasonList();
	
	// 정지 사유 검증
	int checkSanctionReason(int reasonNo);
	
	// 제재 이력 저장
	int insertSanction(@Param("memberNo") int memberNo, 
					   @Param("reasonNo") int reasonNo, 
					   @Param("sanctionDays")int sanctionDays);
	
	// 제재 이력 상태 변경
	int releaseSanction(int memberNo);
	
	// 자동 정지 해제 기준 시간 조회
	Timestamp getSanctionCutoff();
	
	// 정지 기간 만료 회원 자동 해제
	int releaseExpiredMembers(@Param("cutoff") Timestamp cutoff);
	
	// 만료된 제재 이력 상태 변경
	int expireSanctions(@Param("cutoff") Timestamp cutoff);
	
	// 탈퇴 회원 목록 조회
	List<WithdrawMember> getWithdrawMemberList();
	
	// 영구 삭제 가능 회원 수 조회
	int getDeletableMemberCount();
	
	// 영구 삭제 대상 회원 확인 및 행 잠금
	Integer lockDeletableMember(int memberNo);
	
	// 영구 삭제 대상 회원의 데이터 연결 해제
	int detachMember(@Param("tableName") String tableName, 
					 @Param("memberNo") int memberNo);
	
	// 영구 삭제 대상 회원의 대표 뱃지 연결 해제
	int clearRepresentativeBadge(int memberNo);
	
	// 영구 삭제 대상 회원의 관련 기록 삭제
	int deleteMemberRecords(@Param("tableName") String tableName, 
							@Param("memberNo") int memberNo);
	
	// 보관 기간이 만료된 탈퇴 회원 영구 삭제
	int deleteWithdrawMember(int memberNo);
	
	// 전체 게시글 수 조회
	int getTotalBoardCount();
	
	// 오늘 작성된 게시글 수 조회
	int getTodayBoardCount();
	
	// 삭제 게시글 수 조회
	int getDeletedBoardCount();
	
	// 관리자 게시글 목록 조회
	ArrayList<Board> getAdminBoardList(@Param("categoryNo") Integer categoryNo, 
									   @Param("searchType")	String searchType, 
									   @Param("keyword") String keyword, 
									   @Param("boardStatus") String boardStatus, 
									   @Param("sortBy") String sortBy, 
									   @Param("sortOrder") String sortOrder, 
									   @Param("offset") int offset, 
									   @Param("limit") int limit);
	
	// 검색 조건에 해당하는 전체 게시글 수 조회
	int getAdminBoardListCount(@Param("categoryNo") Integer categoryNo, 
							   @Param("searchType")	String searchType, 
							   @Param("keyword") String keyword, 
							   @Param("boardStatus") String boardStatus);
	
	// 관리자 게시글 상세 조회
	Board getAdminBoardDetail(@Param("boardNo") int boardNo);

	// 관리자 게시글 수정
	int updateAdminBoard(Board board);
	
	// 관리자 게시글 삭제 및 복구
	int updateAdminBoardStatus(@Param("boardNo") int boardNo, 
							   @Param("boardStatus") String boardStatus);
	
	// 관리자 게시글 일괄 삭제 및 복구
	int updateAdminBoardStatusList(@Param("boardNos") ArrayList<Integer> boardNos, 
								   @Param("boardStatus") String boardStatus);
	
	// 전체 댓글 수 조회
	int getTotalReplyCount();
	
	// 오늘 작성된 댓글 수 조회
	int getTodayReplyCount();
	
	// 삭제된 댓글 수 조회
	int getDeletedReplyCount();
	
	// 검색 조건에 따른 댓글 목록 조회
	ArrayList<Reply> getAdminReplyList(@Param("categoryNo") Integer categoryNo,
									   @Param("searchType") String searchType,
									   @Param("keyword") String keyword,
									   @Param("replyStatus") String replyStatus,
									   @Param("sortOrder") String sortOrder,
									   @Param("offset") int offset,
									   @Param("limit") int limit);
	
	// 검색 조건에 해당하는 전체 댓글 수 조회
	int getAdminReplyListCount(@Param("categoryNo") Integer categoryNo,
							   @Param("searchType") String searchType,
							   @Param("keyword") String keyword,
							   @Param("replyStatus") String replyStatus);
	
	// 관리자 댓글 상세보기
	Reply getAdminReplyDetail(@Param("replyNo") int replyNo);
	
	// 관리자 댓글 개별 삭제 및 복구
	int updateAdminReplyStatus(@Param("replyNo") int replyNo,
							   @Param("replyStatus") String replyStatus);

	// 관리자 댓글 일괄 삭제 및 복구
	int updateAdminReplyStatusList(@Param("replyNos") ArrayList<Integer> replyNos,
								   @Param("replyStatus") String replyStatus);
	
	//환경 보호 활동 카테고리별 실천 건수 조회
	List<Integer> getActivityCounts();

}
