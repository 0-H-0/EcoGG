package semi.project.community.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.SessionAttribute;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import semi.project.common.service.S3Service;
import semi.project.community.model.service.CommunityService;
import semi.project.community.model.vo.Board;
import semi.project.community.model.vo.BoardImage;
import semi.project.community.model.vo.BoardSearch;
import semi.project.community.model.vo.CommunityCategory;
import semi.project.community.model.vo.Reply;
import semi.project.member.model.vo.Member;


@Controller
@RequiredArgsConstructor
@RequestMapping("/community")
public class CommunityController {
    private final CommunityService cService;
    private final S3Service s3Service;
    
 // 이미지 파일 저장 후 이미지 정보 반환
    private BoardImage saveImageFile(MultipartFile image) {

        if (image == null || image.isEmpty()) {
            return null;
        }

        String originName = image.getOriginalFilename();

        if (originName == null || originName.trim().isEmpty()) {
            throw new RuntimeException("이미지 파일명이 올바르지 않습니다.");
        }

        String mimeType = image.getContentType();

        if (mimeType == null
                || (!mimeType.equals("image/jpeg")
                && !mimeType.equals("image/png")
                && !mimeType.equals("image/gif")
                && !mimeType.equals("image/webp"))) {

            throw new RuntimeException("지원하지 않는 이미지 형식입니다.");
        }

        int dotIndex = originName.lastIndexOf(".");

        if (dotIndex == -1) {
            throw new RuntimeException("이미지 확장자가 없습니다.");
        }

        String extension = originName.substring(dotIndex).toLowerCase();

        if (!extension.equals(".jpg")
                && !extension.equals(".jpeg")
                && !extension.equals(".png")
                && !extension.equals(".gif")
                && !extension.equals(".webp")) {

            throw new RuntimeException("지원하지 않는 이미지 확장자입니다.");
        }

        String rename = UUID.randomUUID().toString() + extension;

        // AWS S3에 저장할 객체 Key 생성
        String key = "community/" + rename;

        // AWS S3에 이미지 업로드
        s3Service.uploadImage(key, image);

        // DB에 저장할 이미지 정보
        BoardImage boardImage = new BoardImage();

        boardImage.setImageOrigin(originName);
        boardImage.setImageRename(rename);
        boardImage.setImagePath("s3");

        return boardImage;
    }
    
    	private boolean saveImage(
            MultipartFile image,
            int boardNo,
            StringBuilder errorMessage) {

	        if (image == null || image.isEmpty()) {
	            return true;
	        }
	
	        BoardImage boardImage = null;
	
	        try {
	            // S3에 이미지 저장
	            boardImage = saveImageFile(image);
	
	            boardImage.setBoardNo(boardNo);
	
	            // DB에 이미지 정보 등록
	            int result = cService.insertBoardImage(boardImage);
	
	            if (result > 0) {
	                return true;
	            }
	
	            throw new RuntimeException("이미지 정보 등록 실패");
	
	        } catch (RuntimeException e) {
	
	            e.printStackTrace();
	
	            // DB 등록 실패 시 S3에 저장된 이미지 삭제
	            if (boardImage != null) {
	                try {
	                    s3Service.deleteImage(
	                            "community/" + boardImage.getImageRename());
	                } catch (RuntimeException deleteError) {
	                    deleteError.printStackTrace();
	                }
	            }
	
	            errorMessage.append("이미지 등록에 실패했습니다.");
	
	            return false;
	        }
    	}
    	
    	// S3 이미지 목록 조회 및 URL 생성
    	private ArrayList<BoardImage> selectImagesWithUrl(int boardNo) {

    	    ArrayList<BoardImage> imageList =
    	            cService.selectBoardImageList(boardNo);

    	    // 기존 로컬 이미지 제외
    	    imageList.removeIf(image -> !"s3".equals(image.getImagePath()));

    	    for (BoardImage image : imageList) {

    	        String key = "community/" + image.getImageRename();

    	        String imageUrl = s3Service.getImageUrl(key);

    	        image.setImageUrl(imageUrl);
    	    }

    	    return imageList;
    	}

	 // 커뮤니티 게시글 목록
	 @GetMapping({"", "/list"})
	 public String selectBoardList(
	         @RequestParam(value = "categoryNo", required = false) Integer categoryNo,
	         @RequestParam(value = "page", defaultValue = "1") int page,
	         @RequestParam(value = "condition", required = false) String condition,
	         @RequestParam(value = "keyword", required = false) String keyword,
	         Model model) {
	
	     if (page < 1) {
	         page = 1;
	     }
	
	     ArrayList<CommunityCategory> categoryList =
	             cService.selectCategoryList();
	
	     int boardCount =
	             cService.selectBoardCount(categoryNo, condition, keyword);
	
	     int pageSize = 10;
	     
	     int maxPage =
	             (int)Math.ceil((double)boardCount / pageSize);
	
	     if (maxPage == 0) {
	         page = 1;
	     }
	     else if (page > maxPage) {
	         page = maxPage;
	     }
	
	     int pageLimit = 5;
	
	     int startPage =
	             ((page - 1) / pageLimit) * pageLimit + 1;
	
	     int endPage =
	             Math.min(startPage + pageLimit - 1, maxPage);
	
	     ArrayList<Board> list =
	             cService.selectBoardList(categoryNo, page, condition, keyword);
	     
	     model.addAttribute("maxPage", maxPage);
	     model.addAttribute("boardCount", boardCount);
	     model.addAttribute("startPage", startPage);
	     model.addAttribute("endPage", endPage);
	     model.addAttribute("categoryList", categoryList);
	     model.addAttribute("list", list);
	     model.addAttribute("categoryNo", categoryNo);
	     model.addAttribute("page", page);
	     model.addAttribute("condition", condition);
	     model.addAttribute("keyword", keyword);
	
	     return "views/community/list";
	 }


    // 게시글 상세 조회
    @GetMapping("/detail")
    public String selectBoardDetail(
            @RequestParam("boardNo") int boardNo,
            @SessionAttribute(value = "loginUser", required = false) Member loginUser,
            BoardSearch search,
            HttpSession session,
            Model model, RedirectAttributes ra) {
    	
        Board board = cService.selectBoardDetail(boardNo);
        
        if(board == null) {
        	ra.addFlashAttribute("msg", "삭제되었거나 존재하지 않는 게시글입니다.");
        	return "redirect:/community/list";
        }
        
        String viewKey = "viewedBoard_" + boardNo;
        
        
        if(session.getAttribute(viewKey) == null) {                  // 처음 조회하는 게시글인 경우
        	int result = cService.updateBoardCount(board, loginUser);
        	if(result > 0) {
        		session.setAttribute(viewKey, true);
        		board.setBoardCount(board.getBoardCount() + 1);
        	}
        }
        model.addAttribute("board", board);
        
        ArrayList<BoardImage> imageList = selectImagesWithUrl(boardNo);

        model.addAttribute("imageList", imageList);
        
        ArrayList<Reply> replyList =
        		cService.selectReplyList(boardNo);
        
        model.addAttribute("replyList", replyList);
        model.addAttribute("search", search);	
        
        int likeCount = cService.selectBoardLikeCount(boardNo);
        
        // 본인의 좋아요 여부 조회
        int like = 0;
        
        if(loginUser != null) {
        	like = cService.selectBoardLike(loginUser.getMemberNo(), boardNo);
        }
        
        ArrayList<String> likeMemberList = cService.selectBoardLikeMember(boardNo);
        
        model.addAttribute("likeCount", likeCount);
        model.addAttribute("like", like);
        model.addAttribute("likeMemberList", likeMemberList);
        
        
        
	    return "views/community/detail";
    }

    // 게시글 등록 페이지
    @GetMapping("/insert")
    public String insertBoardForm(@SessionAttribute(value = "loginUser", required = false) Member loginUser, Model model) {
        if (loginUser == null) {
            return "redirect:/member/login";
        }
        ArrayList<CommunityCategory> categoryList =
                cService.selectCategoryList();

        model.addAttribute("categoryList", categoryList);

        return "views/community/insert";
    }

	 // 게시글 등록 기능
	    @PostMapping("/insert")
	    public String insertBoard(
	            Board board,
	            @RequestParam(value = "images", required = false) List<MultipartFile> images,
	            @SessionAttribute(value = "loginUser", required = false) Member loginUser,
	            RedirectAttributes ra) {
	
	        if (loginUser == null) {
	            return "redirect:/member/login";
	        }
	
	        board.setMemberNo(loginUser.getMemberNo());
	
	        // 저장된 이미지 정보 목록
	        List<BoardImage> imageList = new ArrayList<>();
	
	        try {
	
	            // 이미지 파일 저장
	            if (images != null) {
	
	                for (MultipartFile image : images) {
	
	                    if (image == null || image.isEmpty()) {
	                        continue;
	                    }
	
	                    BoardImage boardImage = saveImageFile(image);
	
	                    imageList.add(boardImage);
	                }
	            }
	
	            // 게시글 및 이미지 정보 DB 등록
	            int result = cService.insertBoardAndImages(board, imageList);
	
	            if (result > 0) {
	
	                ra.addFlashAttribute("msg", "게시글이 등록되었습니다.");
	
	                return "redirect:/community/detail?boardNo=" + result;
	            }
	
	            throw new RuntimeException("게시글 등록에 실패했습니다.");
	
	        } catch (RuntimeException e) {
	
	            // 이미 저장된 실제 이미지 파일 삭제
	            for (BoardImage boardImage : imageList) {
	            	
	            	try {
	            		s3Service.deleteImage("community/" + boardImage.getImageRename());
	            	} catch(RuntimeException deleteError) {
	            		deleteError.printStackTrace();
	            	}
	            }
	
	            e.printStackTrace();
	
	            ra.addFlashAttribute("msg", e.getMessage());
	
	            return "redirect:/community/insert";
	        }
	    }

	 // 게시글 수정 페이지
	    @GetMapping("/update")
	    public String updateBoardForm(
	            @RequestParam("boardNo") int boardNo,
	            @SessionAttribute(value = "loginUser", required = false) Member loginUser,
	            BoardSearch search,
	            Model model, RedirectAttributes ra) {

	        if (loginUser == null) {
	            return "redirect:/member/login";
	        }

	        Board board = cService.selectBoardDetail(boardNo);

	        if (board == null || board.getMemberNo() != loginUser.getMemberNo()) {
	            ra.addFlashAttribute("msg", "수정할 수 없는 게시글입니다.");
	            return "redirect:/community/list";
	        }

	        model.addAttribute("board", board);

	        ArrayList<CommunityCategory> categoryList =
	                cService.selectCategoryList();

	        model.addAttribute("categoryList", categoryList);

	        ArrayList<BoardImage> imageList = selectImagesWithUrl(boardNo);

	        model.addAttribute("imageList", imageList);
	        model.addAttribute("search", search);

	        return "views/community/update";
	    }

	 // 게시글 수정 기능
	    @PostMapping("/update")
	    public String updateBoard(
	            Board board,
	            BoardSearch search,
	            @RequestParam(value = "deleteImageNo", required = false) List<Integer> deleteImageNo,
	            @RequestParam(value = "images", required = false) List<MultipartFile> images,
	            @SessionAttribute(value = "loginUser", required = false) Member loginUser,
	            RedirectAttributes ra) {

	        if (loginUser == null) {
	            return "redirect:/member/login";
	        }

	        board.setMemberNo(loginUser.getMemberNo());

	        int result = cService.updateBoard(board);

	        boolean imageSuccess = true;

	        if (result > 0) {

	            // 기존 이미지 삭제
	            if (deleteImageNo != null) {

	                for (int imageNo : deleteImageNo) {

	                    BoardImage image =
	                            cService.selectBoardImage(imageNo, board.getBoardNo());

	                    if (image != null) {

	                        // DB 이미지 정보 삭제
	                        int deleteResult =
	                                cService.deleteBoardImage(imageNo, board.getBoardNo());

	                        if (deleteResult > 0) {

	                            try {

	                                // S3에 저장된 실제 이미지 삭제
	                                s3Service.deleteImage(
	                                        "community/" + image.getImageRename());

	                            } catch (RuntimeException e) {

	                                e.printStackTrace();
	                                imageSuccess = false;

	                            }

	                        } else {
	                            imageSuccess = false;
	                        }

	                    } else {
	                        imageSuccess = false;
	                    }
	                }
	            }

	            // 새 이미지 등록
	            String imageErrorMessage = "";

	            if (images != null) {

	                for (MultipartFile image : images) {

	                    StringBuilder errorMessage = new StringBuilder();

	                    boolean resultImage = saveImage(
	                            image,
	                            board.getBoardNo(),
	                            errorMessage);

	                    if (!resultImage) {

	                        imageSuccess = false;

	                        if (imageErrorMessage.isEmpty()) {
	                            imageErrorMessage = errorMessage.toString();
	                        }
	                    }
	                }
	            }

	            // 게시글 및 이미지 수정 결과
	            if (imageSuccess) {

	                ra.addFlashAttribute("msg", "게시글이 수정되었습니다.");

	            } else {

	                if (!imageErrorMessage.isEmpty()) {

	                    ra.addFlashAttribute(
	                            "msg",
	                            "게시글은 수정되었지만 이미지 처리에 실패했습니다. 사유: "
	                            + imageErrorMessage);

	                } else {

	                    ra.addFlashAttribute(
	                            "msg",
	                            "게시글은 수정되었지만 이미지 삭제에 실패했습니다.");
	                }
	            }

	        } else {

	            ra.addFlashAttribute("msg", "게시글 수정에 실패했습니다.");
	        }

	        // 기존 목록 정보 유지
	        ra.addAttribute("boardNo", board.getBoardNo());
	        ra.addAttribute("page", search.getPage());
	        ra.addAttribute("listCategoryNo", search.getListCategoryNo());
	        ra.addAttribute("condition", search.getCondition());
	        ra.addAttribute("keyword", search.getKeyword());

	        return "redirect:/community/detail";
	    }
    
    @PostMapping("/delete")
    public String deleteBoard(@RequestParam("boardNo") int boardNo,
            @SessionAttribute(value = "loginUser", required = false) Member loginUser, RedirectAttributes ra) {
        if (loginUser == null) {
            return "redirect:/member/login";
        }
        int result = cService.deleteBoard(boardNo, loginUser.getMemberNo());
    	
    	if(result > 0) {
    		ra.addFlashAttribute("msg", "게시글이 삭제되었습니다.");
    		return "redirect:/community/list";
    	} else {
    		ra.addFlashAttribute("msg", "게시글 삭제에 실패했습니다.");
    		return "redirect:/community/detail?boardNo=" + boardNo;
    	}
    }
    
    @PostMapping("/reply/insert")
    public String insertReply(Reply reply, BoardSearch search, @SessionAttribute(value = "loginUser", required=false) Member loginUser, RedirectAttributes ra) {
	
		if(loginUser == null) {
			return "redirect:/member/login";
		}
		ra.addAttribute("boardNo", reply.getBoardNo());
		ra.addAttribute("page", search.getPage());
		ra.addAttribute("listCategoryNo", search.getListCategoryNo());
		ra.addAttribute("condition", search.getCondition());
		ra.addAttribute("keyword", search.getKeyword());
		
		if(reply.getReplyContent() == null || reply.getReplyContent().trim().isEmpty()) {
			ra.addFlashAttribute("msg", "댓글 내용을 입력해주세요.");
				return "redirect:/community/detail";
		}
		reply.setMemberNo(loginUser.getMemberNo());
		
		int result = cService.insertReply(reply);
		
		if(result > 0) {
			ra.addFlashAttribute("msg", "댓글이 등록되었습니다.");
		} else {
			ra.addFlashAttribute("msg", "댓글 등록에 실패했습니다.");
		}
		
		return "redirect:/community/detail";
	
    }
    
    @PostMapping("/reply/update")
    public String updateReply(Reply reply, BoardSearch search, @SessionAttribute(value = "loginUser", required=false) Member loginUser, RedirectAttributes ra) {
    	
    	if(loginUser == null) {
    		return "redirect:/member/login";
    	}
    	
    	ra.addAttribute("boardNo", reply.getBoardNo());
    	ra.addAttribute("page", search.getPage());
	    ra.addAttribute("listCategoryNo", search.getListCategoryNo());
	    ra.addAttribute("condition", search.getCondition());
	    ra.addAttribute("keyword", search.getKeyword());
    	
		if(reply.getReplyContent() == null || reply.getReplyContent().trim().isEmpty()) {
			ra.addFlashAttribute("msg", "댓글 내용을 입력해주세요.");
				return "redirect:/community/detail";
		}
    	
		reply.setMemberNo(loginUser.getMemberNo());
				
		int result = cService.updateReply(reply);
		
		if(result > 0) {
			ra.addFlashAttribute("msg", "댓글이 수정되었습니다.");
		} else {
			ra.addFlashAttribute("msg", "댓글 수정에 실패했습니다.");
		}
    	return "redirect:/community/detail";
    	
    }
    
    @PostMapping("/reply/delete")
    public String deleteReply(BoardSearch search, @RequestParam("replyNo") int replyNo, @RequestParam("boardNo") int boardNo, @SessionAttribute(value = "loginUser", required=false) Member loginUser, RedirectAttributes ra) {
    	
    	if(loginUser == null) {
    		return "redirect:/member/login";
    	}
    	
    	ra.addAttribute("boardNo", boardNo);
    	ra.addAttribute("page", search.getPage());
	    ra.addAttribute("listCategoryNo", search.getListCategoryNo());
	    ra.addAttribute("condition", search.getCondition());
	    ra.addAttribute("keyword", search.getKeyword());
    	
	    int result = cService.deleteReply(replyNo, loginUser.getMemberNo(), boardNo);
    	
    	if(result > 0) {
    		ra.addFlashAttribute("msg", "댓글이 삭제되었습니다.");
    	} else {
    		ra.addFlashAttribute("msg", "댓글 삭제에 실패했습니다.");
    	}
	    
    	return "redirect:/community/detail";
    }
    
    // 게시글 좋아요 등록 및 취소
    @PostMapping("/like")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> toggleBoardLike(
            @RequestParam("boardNo") int boardNo,
            @SessionAttribute(value = "loginUser", required = false) Member loginUser) {

        // 로그인 여부 확인
        if (loginUser == null) {
            return ResponseEntity.status(401).body(Map.of(
                    "success", false,
                    "message", "로그인이 필요한 서비스입니다."
            ));
        }

        int memberNo = loginUser.getMemberNo();

        // 좋아요 등록 및 취소
        int result = cService.toggleBoardLike(memberNo, boardNo);

        if (result == 0) {
            return ResponseEntity.status(409).body(Map.of(
                    "success", false,
                    "message", "좋아요 처리에 실패했습니다."
            ));
        }

        // 변경된 좋아요 정보 조회
        int likeCount = cService.selectBoardLikeCount(boardNo);

        int like = cService.selectBoardLike(memberNo, boardNo);

        ArrayList<String> likeMemberList =
                cService.selectBoardLikeMember(boardNo);

        // JSON 응답 반환
        return ResponseEntity.ok(Map.of(
                "success", true,
                "liked", like == 1,
                "likeCount", likeCount,
                "likeMemberList", likeMemberList
        ));
    }
    
}
