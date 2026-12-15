package semi.project.community.model.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import semi.project.community.model.mapper.CommunityMapper;
import semi.project.community.model.vo.Board;
import semi.project.community.model.vo.BoardImage;
import semi.project.community.model.vo.CommunityCategory;
import semi.project.community.model.vo.Reply;
import semi.project.member.model.vo.Member;

@Service
@RequiredArgsConstructor
public class CommunityService {

	private final CommunityMapper mapper;

	public static final int PAGE_SIZE = 10;
	public static final int REPLY_PAGE_SIZE = 10;
	public static final int CHILD_REPLY_PAGE_SIZE = 10;

	public ArrayList<CommunityCategory> selectCategoryList() {
		return mapper.selectCategoryList();

	}

	public ArrayList<Board> selectBoardList(Integer categoryNo, int page, String condition, String keyword,
			String region) {

		int startRow = (page - 1) * PAGE_SIZE + 1;
		int endRow = page * PAGE_SIZE;

		return mapper.selectBoardList(categoryNo, startRow, endRow, condition, keyword, region);
	}

	// 게시글 상세 조회
	public Board selectBoardDetail(int boardNo) {

		return mapper.selectBoardDetail(boardNo);
	}

	// 게시글 이미지 목록 조회
	public ArrayList<BoardImage> selectBoardImageList(int boardNo) {

		return mapper.selectBoardImageList(boardNo);
	}

	// 게시글 조회수 증가
	public int updateBoardCount(Board board, Member loginUser) {

		// 작성자 본인의 조회는 제외
		if (loginUser != null && Objects.equals(board.getMemberNo(), loginUser.getMemberNo())) {

			return 0;
		}

		return mapper.updateBoardCount(board.getBoardNo());
	}

	// 게시글 삭제
	@Transactional(rollbackFor = Exception.class)
	public int deleteBoard(int boardNo, int memberNo, List<BoardImage> imageList) {

		// 게시글 삭제
		int result = mapper.deleteBoard(boardNo, memberNo);

		if (result <= 0) {
			return result;
		}

		// 게시글 이미지 정보 삭제
		for (BoardImage image : imageList) {

			int imageResult = mapper.deleteBoardImage(image.getImageNo(), boardNo);

			if (imageResult != 1) {
				throw new RuntimeException("게시글 이미지 정보 삭제에 실패했습니다.");
			}
		}

		return result;
	}

	public int selectBoardCount(Integer categoryNo, String condition, String keyword, String region) {
		return mapper.selectBoardCount(categoryNo, condition, keyword, region);
	}

	// 댓글 목록 조회 (첫 페이지)
	public ArrayList<Reply> selectReplyList(int boardNo) {
		return selectReplyList(boardNo, 1, null);
	}

	// 댓글 페이징 조회
	public ArrayList<Reply> selectReplyList(int boardNo, int page) {
		return selectReplyList(boardNo, page, null);
	}

	// 댓글 목록 조회 (로그인 회원 번호 포함)
	public ArrayList<Reply> selectReplyList(int boardNo, int page, Integer viewerMemberNo) {

		int startRow = (page - 1) * REPLY_PAGE_SIZE + 1;
		int endRow = page * REPLY_PAGE_SIZE;

		return mapper.selectReplyList(boardNo, startRow, endRow, viewerMemberNo);
	}

	// 고정댓글 조회
	public Reply selectPinnedReply(int boardNo, Integer viewerMemberNo) {

		return mapper.selectPinnedReply(boardNo, viewerMemberNo);
	}

	// 전체 댓글 개수 조회
	public int selectReplyCount(int boardNo) {
		return mapper.selectReplyCount(boardNo);
	}

	// 일반 댓글 개수 조회 (페이지 계산용)
	public int selectParentReplyCount(int boardNo) {
		return mapper.selectParentReplyCount(boardNo);
	}

	// 답글 목록 조회 (10개씩 페이징)
	public ArrayList<Reply> selectChildReplyList(int boardNo, int parentReplyNo, int page, Integer viewerMemberNo) {

		int startRow = (page - 1) * CHILD_REPLY_PAGE_SIZE + 1;
		int endRow = page * CHILD_REPLY_PAGE_SIZE;

		return mapper.selectChildReplyList(boardNo, parentReplyNo, startRow, endRow, viewerMemberNo);
	}

	public Reply selectReportReply(int replyNo, int boardNo) {
		return mapper.selectReportReply(replyNo, boardNo);
	}

	public int insertReply(Reply reply) {
		return mapper.insertReply(reply);
	}

	@Transactional(rollbackFor = Exception.class)
	public int insertBoardAndImages(Board board, List<BoardImage> imageList) {

		// 게시글 등록
		int result = mapper.insertBoard(board);

		if (result <= 0) {
			throw new RuntimeException("게시글 등록 실패");
		}

		// 이미지 정보 등록
		if (imageList != null) {

			for (BoardImage image : imageList) {

				image.setBoardNo(board.getBoardNo());

				int imageResult = mapper.insertBoardImage(image);

				if (imageResult <= 0) {
					throw new RuntimeException("이미지 정보 등록 실패");
				}
			}
		}
		return board.getBoardNo();
	}

	public int updateReply(Reply reply) {
		Board board = mapper.selectBoardDetail(reply.getBoardNo());

		if (board == null) {
			return 0;
		}

		return mapper.updateReply(reply);

	}

	// 댓글 삭제 (작성자 및 관리자)
	@Transactional(rollbackFor = Exception.class)
	public int deleteReply(int replyNo, int memberNo, int boardNo) {

		Board board = mapper.selectBoardDetail(boardNo);

		if (board == null) {
			return 0;
		}

		// 댓글 삭제
		int result = mapper.deleteReply(replyNo, boardNo, memberNo);

		if (result > 0) {

			// 삭제된 댓글이 고정댓글이면 고정 해제
			mapper.clearPinnedReply(boardNo, replyNo);
		}

		return result;
	}

	// 게시글 작성자의 고정댓글 설정 및 해제
	@Transactional(rollbackFor = Exception.class)
	public int togglePinnedReply(int boardNo, int replyNo, int memberNo) {

		// 잘못된 번호 확인
		if (boardNo <= 0 || replyNo <= 0 || memberNo <= 0) {
			return 0;
		}

		// 게시글 조회
		Board board = mapper.selectBoardDetail(boardNo);

		// 게시글 존재 여부 및 작성자 확인
		if (board == null || !Objects.equals(board.getMemberNo(), memberNo)) {
			return 0;
		}

		// 이미 고정된 댓글인지 확인
		if (Objects.equals(board.getPinnedReplyNo(), replyNo)) {

			// 같은 댓글이면 고정 해제
			return mapper.updatePinnedReply(boardNo, null, memberNo);

		} else {

			// 다른 댓글이면 기존 고정댓글을 교체
			return mapper.updatePinnedReply(boardNo, replyNo, memberNo);
		}
	}

	// 게시글 좋아요 등록 및 취소
	public int toggleBoardLike(int memberNo, int boardNo) {

		Board board = mapper.selectBoardDetail(boardNo);

		if (board == null) {
			return 0;
		}

		int like = mapper.selectBoardLike(memberNo, boardNo);

		if (like == 0) {

			try {

				return mapper.insertBoardLike(memberNo, boardNo);

			} catch (DuplicateKeyException e) {

				// 동시 요청으로 인한 좋아요 중복 등록 방지
				return 0;
			}

		} else {

			return mapper.deleteBoardLike(memberNo, boardNo);
		}
	}

	public int selectBoardLikeCount(int boardNo) {
		return mapper.selectBoardLikeCount(boardNo);
	}

	public int selectBoardLike(int memberNo, int boardNo) {
		return mapper.selectBoardLike(memberNo, boardNo);
	}

	public ArrayList<String> selectBoardLikeMember(int boardNo) {
		return mapper.selectBoardLikeMember(boardNo);
	}

	public int updateShareStatus(int boardNo, int memberNo, String shareStatus) {
		return mapper.updateShareStatus(boardNo, memberNo, shareStatus);
	}

	// 본문 이미지 조회
	public BoardImage selectEditorImage(String imageRename) {
		return mapper.selectEditorImage(imageRename);

	}

	@Transactional(rollbackFor = Exception.class)
	public int updateBoardAndImages(Board board, List<BoardImage> existingImages, List<BoardImage> orderedImages) {

		// 게시글 수정
		int result = mapper.updateBoard(board);

		if (result != 1) {
			throw new RuntimeException("게시글 수정에 실패했습니다.");
		}

		// 기존 이미지 정보 전부 삭제
		for (BoardImage image : existingImages) {

			int deleteResult = mapper.deleteBoardImage(image.getImageNo(), board.getBoardNo());

			if (deleteResult != 1) {
				throw new RuntimeException("기존 이미지 정보 삭제에 실패했습니다.");
			}
		}

		// 최종 이미지 목록을 본문 순서대로 다시 등록
		for (BoardImage image : orderedImages) {

			image.setBoardNo(board.getBoardNo());

			int insertResult = mapper.insertBoardImage(image);

			if (insertResult != 1) {
				throw new RuntimeException("이미지 정보 등록에 실패했습니다.");
			}
		}

		return result;
	}

}