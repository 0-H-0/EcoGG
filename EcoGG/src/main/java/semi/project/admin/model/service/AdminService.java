package semi.project.admin.model.service;

import java.util.List;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import semi.project.admin.model.mapper.AdminMapper;
import semi.project.community.model.vo.Board;
import semi.project.member.model.vo.Member;


@Service
@RequiredArgsConstructor
public class AdminService {
	
	private final AdminMapper mapper;
	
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
	public int suspendMember(int memberNo) {
		return mapper.suspendMember(memberNo);
	}
	
	// 회원 정지 해제
	public int releaseMember(int memberNo) {
		return mapper.releaseMember(memberNo);
	}
	

	
	

}
