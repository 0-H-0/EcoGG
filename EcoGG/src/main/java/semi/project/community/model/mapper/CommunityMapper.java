package semi.project.community.model.mapper;

import java.util.ArrayList;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import semi.project.community.model.vo.Board;
import semi.project.community.model.vo.BoardImage;
import semi.project.community.model.vo.CommunityCategory;
import semi.project.community.model.vo.Reply;

@Mapper
public interface CommunityMapper {

	ArrayList<CommunityCategory> selectCategoryList();

	Board selectBoardDetail(@Param("boardNo") int boardNo);

	int insertBoard(Board board);

	int insertBoardImage(BoardImage boardImage);

	ArrayList<BoardImage> selectBoardImageList(@Param("boardNo") int boardNo);

	int updateBoard(Board board);

	int deleteBoardImage(@Param("imageNo") int imageNo, @Param("boardNo") int boardNo);

	int deleteBoard(@Param("boardNo") int boardNo, @Param("memberNo") int memberNo);

	ArrayList<Board> selectBoardList(@Param("categoryNo") Integer categoryNo, @Param("startRow") int startRow,
			@Param("endRow") int endRow, @Param("condition") String condition, @Param("keyword") String keyword,
			@Param("region") String region);

	int selectBoardCount(@Param("categoryNo") Integer categoryNo, @Param("condition") String condition,
			@Param("keyword") String keyword, @Param("region") String region);

	int updateBoardCount(@Param("boardNo") int boardNo);

	ArrayList<Reply> selectReplyList(@Param("boardNo") int boardNo, @Param("startRow") int startRow,
			@Param("endRow") int endRow, @Param("viewerMemberNo") Integer viewerMemberNo);

	Reply selectPinnedReply(@Param("boardNo") int boardNo, @Param("viewerMemberNo") Integer viewerMemberNo);

	int selectReplyCount(@Param("boardNo") int boardNo);

	// 일반 댓글 개수 조회 (페이지 계산용)
	int selectParentReplyCount(@Param("boardNo") int boardNo);

	// 특정 댓글의 답글 목록 조회
	ArrayList<Reply> selectChildReplyList(@Param("boardNo") int boardNo, @Param("parentReplyNo") int parentReplyNo,
			@Param("startRow") int startRow, @Param("endRow") int endRow,
			@Param("viewerMemberNo") Integer viewerMemberNo);

	Reply selectReportReply(@Param("replyNo") int replyNo, @Param("boardNo") int boardNo);

	int insertReply(Reply reply);

	int updateReply(Reply reply);

	int deleteReply(@Param("replyNo") int replyNo, @Param("boardNo") int boardNo, @Param("memberNo") int memberNo);

	// 게시글 작성자의 고정댓글 설정 및 해제
	int updatePinnedReply(@Param("boardNo") int boardNo, @Param("replyNo") Integer replyNo,
			@Param("memberNo") int memberNo);

	// 댓글 삭제 시 해당 댓글이 고정되어 있으면 고정 해제
	int clearPinnedReply(@Param("boardNo") int boardNo, @Param("replyNo") int replyNo);

	int insertBoardLike(@Param("memberNo") int memberNo, @Param("boardNo") int boardNo);

	int deleteBoardLike(@Param("memberNo") int memberNo, @Param("boardNo") int boardNo);

	int selectBoardLikeCount(@Param("boardNo") int boardNo);

	int selectBoardLike(@Param("memberNo") int memberNo, @Param("boardNo") int boardNo);

	ArrayList<String> selectBoardLikeMember(@Param("boardNo") int boardNo);

	int updateShareStatus(@Param("boardNo") int boardNo, @Param("memberNo") int memberNo,
			@Param("shareStatus") String shareStatus);

	BoardImage selectEditorImage(@Param("imageRename") String imageRename);

}