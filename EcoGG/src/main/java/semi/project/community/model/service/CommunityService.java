package semi.project.community.model.service;

import java.util.ArrayList;
import java.util.List;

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

    public ArrayList<CommunityCategory> selectCategoryList() {
        return mapper.selectCategoryList();

    }

    public ArrayList<Board> selectBoardList(Integer categoryNo, int page, String condition, String keyword) {
    	int pageSize = 10;
    	
    	int startRow = (page - 1) * pageSize + 1;
    	int endRow = page * pageSize;
        return mapper.selectBoardList(categoryNo, startRow, endRow, condition, keyword);
    }

	public Board selectBoardDetail(int boardNo) {
		return mapper.selectBoardDetail(boardNo);
	}
	
	public int updateBoardCount(Board board, Member loginUser) {
		if(board == null) {
			return 0;
		}
		
		if(loginUser != null && board.getMemberNo() == loginUser.getMemberNo()) {
			return 0;
		}
		return mapper.updateBoardCount(board.getBoardNo());
	}
	
	public int insertBoard(Board board) {
		return mapper.insertBoard(board);
	}
	
	public int insertBoardImage(BoardImage boardImage) {
		return mapper.insertBoardImage(boardImage);
	}
	
	public ArrayList<BoardImage> selectBoardImageList(int boardNo){
		return mapper.selectBoardImageList(boardNo);
	}

	public int updateBoard(Board board) {
		return mapper.updateBoard(board);
	}
	
	public BoardImage selectBoardImage(int imageNo, int boardNo) {
		return mapper.selectBoardImage(imageNo, boardNo);
	}
	
	public int deleteBoardImage(int imageNo, int boardNo) {
		return mapper.deleteBoardImage(imageNo, boardNo);
	}
	
	public int deleteBoard(int boardNo, int memberNo) {
		return mapper.deleteBoard(boardNo, memberNo);
	}
	
	public int selectBoardCount(Integer categoryNo, String condition, String keyword) {
		return mapper.selectBoardCount(categoryNo, condition, keyword);
	}
	
	public ArrayList<Reply> selectReplyList(int boardNo){
		return mapper.selectReplyList(boardNo);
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
		
		if(board == null) {
			return 0;
		}
		
		return mapper.updateReply(reply);
    	
    }
    
    public int deleteReply(int replyNo, int memberNo, int boardNo) {
    	Board board = mapper.selectBoardDetail(boardNo);
    	
    	if(board == null) {
    		return 0;
    	}
    	
    	return mapper.deleteReply(replyNo, boardNo, memberNo);
    }
    
    public int toggleBoardLike(int memberNo, int boardNo) {
    	Board board = mapper.selectBoardDetail(boardNo);
    	
    	if(board == null) {
    		return 0;
    	}
    	
    	int like = mapper.selectBoardLike(memberNo, boardNo);
    	
    	if(like == 0) {
    		return mapper.insertBoardLike(memberNo, boardNo);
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
    
    
    
    
    
    
    
    
    
    
    
    
    
    
    
    
    
}