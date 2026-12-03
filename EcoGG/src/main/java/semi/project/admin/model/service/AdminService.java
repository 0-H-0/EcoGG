package semi.project.admin.model.service;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import semi.project.admin.model.mapper.AdminMapper;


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
	
	

}
