package semi.project.info.model.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import semi.project.community.model.vo.Board;
import semi.project.community.model.vo.BoardImage;
import semi.project.info.model.mapper.InfoBoardMapper;

@Service
@RequiredArgsConstructor
public class InfoBoardService {

    private final InfoBoardMapper mapper;

    public int count(String type, String keyword) {
        return mapper.count(type, keyword);
    }

    public List<Board> findPage(String type, String keyword, int startRow, int endRow) {
        return mapper.findPage(type, keyword, startRow, endRow);
    }

    public Board findById(int boardNo) {
        return mapper.findById(boardNo);
    }

    public int categoryNo(String type) {
        return mapper.findCategoryNo(type);
    }

    @Transactional(rollbackFor = Exception.class)
    public int create(Board board, List<BoardImage> attachments) {
        mapper.insert(board);

        for (BoardImage image : attachments) {
            image.setBoardNo(board.getBoardNo());
            mapper.insertAttachment(image);
        }

        return board.getBoardNo();
    }

    public int update(int boardNo, String title, String content) {
        return mapper.update(boardNo, title, content);
    }

    public int delete(int boardNo) {
        return mapper.softDelete(boardNo);
    }

    public int increaseViewCount(int boardNo) {
        return mapper.increaseViewCount(boardNo);
    }

    public List<BoardImage> attachments(int boardNo) {
        return mapper.findAttachments(boardNo);
    }

    public BoardImage attachment(int imageNo) {
        return mapper.findAttachment(imageNo);
    }

    public int addAttachment(BoardImage image) {
        return mapper.insertAttachment(image);
    }

    public int deleteAttachment(int imageNo, int boardNo) {
        return mapper.deleteAttachment(imageNo, boardNo);
    }

    public boolean liked(int boardNo, int memberNo) {
        return mapper.countLike(boardNo, memberNo) > 0;
    }

    public int addLike(int boardNo, int memberNo) {
        return mapper.addLike(boardNo, memberNo);
    }

    public int removeLike(int boardNo, int memberNo) {
        return mapper.removeLike(boardNo, memberNo);
    }
}