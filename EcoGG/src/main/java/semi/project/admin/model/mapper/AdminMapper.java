package semi.project.admin.model.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;

import semi.project.community.model.vo.Board;
import semi.project.member.model.vo.Member;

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

	int getTodayJoinMemberCount();

	int getStopMemberCount();

	List<Member> getMemberList();

}
