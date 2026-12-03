package semi.project.admin.model.mapper;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AdminMapper {

	// 회원 전체 조회
	int getMemberCount();
	
	// 게시글 수 전체 조회
	int getBoardCount();
	
	// 댓글 수 전체 조회
	int getReplyCount();

}
