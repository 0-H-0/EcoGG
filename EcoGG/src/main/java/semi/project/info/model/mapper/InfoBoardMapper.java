package semi.project.info.model.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import semi.project.community.model.vo.Board;
import semi.project.community.model.vo.BoardImage;

@Mapper
public interface InfoBoardMapper {

    int count(@Param("type") String type, @Param("keyword") String keyword);

    List<Board> findPage(
            @Param("type") String type,
            @Param("keyword") String keyword,
            @Param("startRow") int startRow,
            @Param("endRow") int endRow);

    Board findById(@Param("boardNo") int boardNo);

    int findCategoryNo(@Param("type") String type);

    int insert(Board board);

    int update(
            @Param("boardNo") int boardNo,
            @Param("title") String title,
            @Param("content") String content);

    int softDelete(@Param("boardNo") int boardNo);

    int increaseViewCount(@Param("boardNo") int boardNo);

    List<BoardImage> findAttachments(@Param("boardNo") int boardNo);

    BoardImage findAttachment(@Param("imageNo") int imageNo);

    int insertAttachment(BoardImage image);

    int deleteAttachment(
            @Param("imageNo") int imageNo,
            @Param("boardNo") int boardNo);

    int countLike(
            @Param("boardNo") int boardNo,
            @Param("memberNo") int memberNo);

    int addLike(
            @Param("boardNo") int boardNo,
            @Param("memberNo") int memberNo);

    int removeLike(
            @Param("boardNo") int boardNo,
            @Param("memberNo") int memberNo);
}