package semi.project.community.controller;

import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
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
	
	// 이미지 첨부 제한
	private static final int MAX_IMAGE_COUNT = 10;
	private static final long MAX_IMAGE_SIZE = 5 * 1024 * 1024L;
	private static final long MAX_TOTAL_IMAGE_SIZE = 40 * 1024 * 1024L;
	
	private static final int SHARE_CATEGORY_NO = 3;
	
	private static final Set<String> ALLOWED_SHARE_STATUS =
			Set.of("AVAILABLE", "RESERVED", "COMPLETED");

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

		if (mimeType == null || (!mimeType.equals("image/jpeg") && !mimeType.equals("image/png")
				&& !mimeType.equals("image/gif") && !mimeType.equals("image/webp"))) {

			throw new RuntimeException("지원하지 않는 이미지 형식입니다.");
		}

		int dotIndex = originName.lastIndexOf(".");

		if (dotIndex == -1) {
			throw new RuntimeException("이미지 확장자가 없습니다.");
		}

		String extension = originName.substring(dotIndex).toLowerCase();

		if (!extension.equals(".jpg") && !extension.equals(".jpeg") && !extension.equals(".png")
				&& !extension.equals(".gif") && !extension.equals(".webp")) {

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

	private boolean saveImage(MultipartFile image, int boardNo, StringBuilder errorMessage) {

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
					s3Service.deleteImage("community/" + boardImage.getImageRename());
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

		ArrayList<BoardImage> imageList = cService.selectBoardImageList(boardNo);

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
	@GetMapping({ "", "/list" })
	public String selectBoardList(@RequestParam(value = "categoryNo", required = false) Integer categoryNo,
			@RequestParam(value = "page", defaultValue = "1") int page,
			@RequestParam(value = "condition", required = false) String condition,
			@RequestParam(value = "keyword", required = false) String keyword, Model model) {

		if (page < 1) {
			page = 1;
		}

		ArrayList<CommunityCategory> categoryList = cService.selectCategoryList();

		int boardCount = cService.selectBoardCount(categoryNo, condition, keyword);

		int pageSize = 10;

		int maxPage = (int) Math.ceil((double) boardCount / pageSize);

		if (maxPage == 0) {
			page = 1;
		} else if (page > maxPage) {
			page = maxPage;
		}

		int pageLimit = 5;

		int startPage = ((page - 1) / pageLimit) * pageLimit + 1;

		int endPage = Math.min(startPage + pageLimit - 1, maxPage);

		ArrayList<Board> list = cService.selectBoardList(categoryNo, page, condition, keyword);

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
	public String selectBoardDetail(@RequestParam("boardNo") int boardNo,
			@SessionAttribute(value = "loginUser", required = false) Member loginUser, BoardSearch search,
			HttpSession session, Model model, RedirectAttributes ra) {

		Board board = cService.selectBoardDetail(boardNo);

		if (board == null) {
			ra.addFlashAttribute("msg", "삭제되었거나 존재하지 않는 게시글입니다.");
			return "redirect:/community/list";
		}

		String viewKey = "viewedBoard_" + boardNo;

		if (session.getAttribute(viewKey) == null) { // 처음 조회하는 게시글인 경우
			int result = cService.updateBoardCount(board, loginUser);
			if (result > 0) {
				session.setAttribute(viewKey, true);
				board.setBoardCount(board.getBoardCount() + 1);
			}
		}
		model.addAttribute("board", board);

		ArrayList<BoardImage> imageList = selectImagesWithUrl(boardNo);

		model.addAttribute("imageList", imageList);

		ArrayList<Reply> replyList = cService.selectReplyList(boardNo);

		model.addAttribute("replyList", replyList);
		model.addAttribute("search", search);

		int likeCount = cService.selectBoardLikeCount(boardNo);

		// 본인의 좋아요 여부 조회
		int like = 0;

		if (loginUser != null) {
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
	public String insertBoardForm(@RequestParam(value = "categoryNo", required = false) Integer categoryNo,
			@SessionAttribute(value = "loginUser", required = false) Member loginUser, Model model) {

		if (loginUser == null) {
			return "redirect:/member/login";
		}

		ArrayList<CommunityCategory> categoryList = cService.selectCategoryList();

		model.addAttribute("categoryList", categoryList);
		model.addAttribute("selectedCategoryNo", categoryNo);

		return "views/community/insert";
	}

	// 게시글 등록 기능
	@PostMapping("/insert")
	public String insertBoard(Board board, @RequestParam(value = "images", required = false) List<MultipartFile> images,
			@SessionAttribute(value = "loginUser", required = false) Member loginUser, RedirectAttributes ra) {

		if (loginUser == null) {
			return "redirect:/member/login";
		}
		
		String errorMessage = validateBoard(board);
		
		if(errorMessage != null) {
			
			ra.addFlashAttribute("msg", errorMessage);
			
			return "redirect:/community/insert";
		}
		
		String imageValidationMessage = validateImages(images, 0);
		
		if(imageValidationMessage != null) {
			
			ra.addFlashAttribute("msg", imageValidationMessage);
			
			return "redirect:/community/insert";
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
				} catch (RuntimeException deleteError) {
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
	public String updateBoardForm(@RequestParam("boardNo") int boardNo,
			@SessionAttribute(value = "loginUser", required = false) Member loginUser, BoardSearch search, Model model,
			RedirectAttributes ra) {

		if (loginUser == null) {
			return "redirect:/member/login";
		}

		Board board = cService.selectBoardDetail(boardNo);

		if (board == null || board.getMemberNo() != loginUser.getMemberNo()) {
			ra.addFlashAttribute("msg", "수정할 수 없는 게시글입니다.");
			return "redirect:/community/list";
		}

		model.addAttribute("board", board);

		ArrayList<CommunityCategory> categoryList = cService.selectCategoryList();

		model.addAttribute("categoryList", categoryList);

		ArrayList<BoardImage> imageList = selectImagesWithUrl(boardNo);

		model.addAttribute("imageList", imageList);
		model.addAttribute("search", search);

		return "views/community/update";
	}

	// 게시글 수정 기능
	@PostMapping("/update")
	public String updateBoard(Board board, BoardSearch search,
			@RequestParam(value = "deleteImageNo", required = false) List<Integer> deleteImageNo,
			@RequestParam(value = "images", required = false) List<MultipartFile> images,
			@SessionAttribute(value = "loginUser", required = false) Member loginUser, RedirectAttributes ra) {

		if (loginUser == null) {
			return "redirect:/member/login";
		}
		
		// 게시글 존재 + 작성자 권한 확인
		Board existingBoard = cService.selectBoardDetail(board.getBoardNo());
		
		if(existingBoard == null || existingBoard.getMemberNo() != loginUser.getMemberNo()) {
			ra.addFlashAttribute("msg", "수정할 수 없는 게시글입니다.");
			
			return "redirect:/community/list";
		}
		
		// 게시글 입력값 유효성 검사
		String validationMessage = validateBoard(board);
		
		// 게시글 검사 성공 시 이미지 검사
		if(validationMessage == null) {
			List<BoardImage> existingImages = cService.selectBoardImageList(board.getBoardNo());
			
			int remainingImageCount = existingImages.size();
			
			if(deleteImageNo != null) {
				
				for(BoardImage image : existingImages) {
					
					if(deleteImageNo.contains(image.getImageNo())) {
						remainingImageCount--;
					}
					
				}
				
				if(existingImages.size() - remainingImageCount != deleteImageNo.size()) {
					validationMessage = "삭제할 이미지 정보가 올바르지 않습니다.";
				}
			}
			
			if(validationMessage == null) {
				validationMessage = validateImages(images, remainingImageCount);
			}
			
		}
		
		
		// 유효성 검사 실패
		if(validationMessage != null) {
			
			ra.addFlashAttribute("msg", validationMessage);
			
		    ra.addAttribute("boardNo", board.getBoardNo());
		    ra.addAttribute("page", search.getPage());
		    ra.addAttribute("listCategoryNo", search.getListCategoryNo());
		    ra.addAttribute("condition", search.getCondition());
		    ra.addAttribute("keyword", search.getKeyword());
		    
		    return "redirect:/community/update";
		}
		
		
		

		board.setMemberNo(loginUser.getMemberNo());

		int result = cService.updateBoard(board);

		boolean imageSuccess = true;

		if (result > 0) {

			// 기존 이미지 삭제
			if (deleteImageNo != null) {

				for (int imageNo : deleteImageNo) {

					BoardImage image = cService.selectBoardImage(imageNo, board.getBoardNo());

					if (image != null) {

						// DB 이미지 정보 삭제
						int deleteResult = cService.deleteBoardImage(imageNo, board.getBoardNo());

						if (deleteResult > 0) {

							try {

								// S3에 저장된 실제 이미지 삭제
								s3Service.deleteImage("community/" + image.getImageRename());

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

					boolean resultImage = saveImage(image, board.getBoardNo(), errorMessage);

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

					ra.addFlashAttribute("msg", "게시글은 수정되었지만 이미지 처리에 실패했습니다. 사유: " + imageErrorMessage);

				} else {

					ra.addFlashAttribute("msg", "게시글은 수정되었지만 이미지 삭제에 실패했습니다.");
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

		if (result > 0) {
			ra.addFlashAttribute("msg", "게시글이 삭제되었습니다.");
			return "redirect:/community/list";
		} else {
			ra.addFlashAttribute("msg", "게시글 삭제에 실패했습니다.");
			return "redirect:/community/detail?boardNo=" + boardNo;
		}
	}

	// 댓글 등록 (AJAX)

	@PostMapping("/reply/insert")
	@ResponseBody
	public ResponseEntity<Map<String, Object>> insertReply(Reply reply,
			@SessionAttribute(value = "loginUser", required = false) Member loginUser) {

		if (loginUser == null) {

			return ResponseEntity.status(401).body(Map.of("success", false, "message", "로그인이 필요한 서비스입니다."));

		}

		String validationMessage = validateReply(reply);
		
		if (validationMessage != null) {

			return ResponseEntity.badRequest().body(Map.of("success", false, "message", validationMessage));

		}

		reply.setMemberNo(loginUser.getMemberNo());

		int result = cService.insertReply(reply);

		if (result <= 0) {

			return ResponseEntity.status(409).body(Map.of("success", false, "message", "댓글 등록에 실패했습니다."));

		}

		// 댓글 등록 후 최신 댓글 목록 조회
		List<Reply> replyList = cService.selectReplyList(reply.getBoardNo());

		return ResponseEntity.ok(Map.of("success", true, "message", "댓글이 등록되었습니다.", "replyList", replyList,
				"replyCount", replyList.size(), "loginMemberNo", loginUser.getMemberNo()));
	}

	@PostMapping("/reply/update")
	@ResponseBody
	public ResponseEntity<Map<String, Object>> updateReply(Reply reply,
			@SessionAttribute(value = "loginUser", required = false) Member loginUser) {

		if (loginUser == null) {
			return ResponseEntity.status(401).body(Map.of("success", false, "message", "로그인이 필요한 서비스 입니다."));
		}
		
		String validationMessage = validateReply(reply);
		
		
		if (validationMessage != null) {
			return ResponseEntity.badRequest().body(Map.of("success", false, "message", validationMessage));
		}

		reply.setMemberNo(loginUser.getMemberNo());

		int result = cService.updateReply(reply);

		if (result <= 0) {

			return ResponseEntity.status(409).body(Map.of("success", false, "message", "댓글 수정에 실패했습니다."));
		}

		List<Reply> replyList = cService.selectReplyList(reply.getBoardNo());

		return ResponseEntity.ok(Map.of("success", true, "message", "댓글이 수정되었습니다.", "replyList", replyList,
				"replyCount", replyList.size(), "loginMemberNo", loginUser.getMemberNo()));

	}

	// 댓글 삭제 (AJAX)
	@PostMapping("/reply/delete")
	@ResponseBody
	public ResponseEntity<Map<String, Object>> deleteReply(@RequestParam("replyNo") int replyNo,
			@RequestParam("boardNo") int boardNo,
			@SessionAttribute(value = "loginUser", required = false) Member loginUser) {

		if (loginUser == null) {

			return ResponseEntity.status(401).body(Map.of("success", false, "message", "로그인이 필요한 서비스입니다."));
		}

		int result = cService.deleteReply(replyNo, loginUser.getMemberNo(), boardNo);

		if (result <= 0) {

			return ResponseEntity.status(409).body(Map.of("success", false, "message", "댓글 삭제에 실패했습니다."));
		}

		List<Reply> replyList = cService.selectReplyList(boardNo);

		return ResponseEntity.ok(Map.of("success", true, "message", "댓글이 삭제되었습니다.", "replyList", replyList,
				"replyCount", replyList.size(), "loginMemberNo", loginUser.getMemberNo()));
	}

	// 게시글 좋아요 등록 및 취소
	@PostMapping("/like")
	@ResponseBody
	public ResponseEntity<Map<String, Object>> toggleBoardLike(@RequestParam("boardNo") int boardNo,
			@SessionAttribute(value = "loginUser", required = false) Member loginUser) {

		if (loginUser == null) {
			return ResponseEntity.status(401).body(Map.of("success", false, "message", "로그인이 필요한 서비스입니다."));
		}

		int memberNo = loginUser.getMemberNo();

		int result = cService.toggleBoardLike(memberNo, boardNo);

		if (result == 0) {
			return ResponseEntity.status(409).body(Map.of("success", false, "message", "좋아요 처리에 실패했습니다."));
		}

		// 변경된 좋아요 정보 조회
		int likeCount = cService.selectBoardLikeCount(boardNo);

		int like = cService.selectBoardLike(memberNo, boardNo);

		ArrayList<String> likeMemberList = cService.selectBoardLikeMember(boardNo);

		// JSON 응답 반환
		return ResponseEntity.ok(
				Map.of("success", true, "liked", like == 1, "likeCount", likeCount, "likeMemberList", likeMemberList));
	}
	
	// 문자열 문자 수 계산 (UTF-8 기준)
	private int getCharLength(String value) {
		
		if(value == null) {
			return 0;
		}
		
		return value.codePointCount(0, value.length());
	}
	
	// 게시글 입력값 유효성 검사
	private String validateBoard(Board board) {

	    boolean validCategory = cService.selectCategoryList()
	            .stream()
	            .anyMatch(category ->
	                    Objects.equals(category.getCategoryNo(), board.getCategoryNo()));

	    if (!validCategory) {
	        return "올바른 카테고리를 선택해주세요.";
	    }

	    if (board.getBoardTitle() == null
	            || board.getBoardTitle().isBlank()) {

	        return "게시글 제목을 입력해주세요.";
	    }

	    if (getCharLength(board.getBoardTitle()) > 200) {

	        return "게시글 제목은 200자 이하로 입력해주세요.";
	    }

	    if (board.getBoardContent() == null
	            || board.getBoardContent().isBlank()) {

	        return "게시글 내용을 입력해주세요.";
	    }

	    if (getCharLength(board.getBoardContent()) > 20000) {

	        return "게시글 내용은 20,000자 이하로 입력해주세요.";
	    }

	    return null;
	}
	
	private String validateReply(Reply reply) {
		
		if(reply.getReplyContent() == null || reply.getReplyContent().isBlank()) {
			return "댓글 내용을 입력해주세요.";
		}
		
		if(getCharLength(reply.getReplyContent()) > 1000) {
			return "댓글은 1,000자 이하로 입력해주세요.";
		}
		
		return null;
	}
	
	// 이미지 첨부 유효성 검사
	private String validateImages(
	        List<MultipartFile> images, int existingImageCount) {
		
	    int totalCount = existingImageCount;
	    long totalSize = 0;
	    
	    Set<String> imageHashes = new HashSet<>();

	    if (images != null) {

	        for (MultipartFile image : images) {

	            if (image == null) {
	                continue;
	            }
	            
	            // 빈 파일 검사
	            if(image.isEmpty()) {
	            	
	            	String originName = image.getOriginalFilename();
	            	
	            	// 파일을 선택하지 않은 경우
	            	if(originName == null || originName.isBlank()) {
	            		continue;
	            	}
	            	
	            	// 0바이트 파일인 경우
	            	return "비어 있는 파일은 첨부할 수 없습니다.";
	            }
	            

	            // 이미지 개수 및 전체 용량 계산
	            totalCount++;
	            totalSize += image.getSize();

	            if (image.getSize() > MAX_IMAGE_SIZE) {
	                return "이미지는 한 장당 5MB 이하로 첨부해주세요.";
	            }
	            
	            String formatMessage = validateImageFormat(image);
	            
	            if(formatMessage != null) {
	            	return formatMessage;
	            }
	            
	            try {
	            	
	            	String imageHash = getImageHash(image);
	            	
	            	if(!imageHashes.add(imageHash)) {
	            		
	            		return "동일한 이미지는 중복 첨부할 수 없습니다.";
	            	}
	            } catch(IOException e) {
	            	
	            	return "이미지 파일을 읽을 수 없습니다.";
	            	
	            }
	        }
	    }

	    if (totalCount > MAX_IMAGE_COUNT) {
	        return "이미지는 최대 10개까지 첨부할 수 있습니다.";
	    }
	    
	    if (totalSize > MAX_TOTAL_IMAGE_SIZE) {
	        return "첨부 이미지의 전체 용량은 40MB 이하로 제한됩니다.";
	    }

	    return null;
	}
	
	// 이미지 실제 파일 형식 검사
	private String validateImageFormat(MultipartFile image) {
		
		String originName = image.getOriginalFilename();
		
		if(originName == null || originName.isBlank()) {
			return "이미지 파일명이 올바르지 않습니다.";
		}
		
		int dotIndex = originName.lastIndexOf(".");
		
		if(dotIndex == -1) {
			return "이미지 확장자가 없습니다.";
		}
		
		String extension = originName.substring(dotIndex)
				.toLowerCase(Locale.ROOT);
		
		// 확장자에 해당하는 MIME Type
		String expectedMime = switch (extension) {
			case ".jpg", ".jpeg" -> "image/jpeg";
			case ".png" -> "image/png";
			case ".gif" -> "image/gif";
			case ".webp" -> "image/webp";
			default -> null;
		};
		
		if(expectedMime == null) {
			return "지원하지 않는 이미지 확장자입니다.";
		}
		
		// Mime Type 일치 여부 검사
		if(!expectedMime.equals(image.getContentType())) {
			return "이미지 확장자와 파일 형식이 일치하지 않습니다.";
		}
		
		// 실제 파일 앞부분 확인
		try (InputStream input = image.getInputStream()) {
			
			byte[] header = input.readNBytes(16);
			
			if(header.length < 16) {
				return "올바르지 않은 이미지 파일입니다.";
			}
			
			boolean valid = switch (expectedMime) {
				case "image/jpeg" -> matchesHeader(header, 0, 0xFF, 0xD8, 0XFF);
				
				case "image/png" -> matchesHeader(header, 0,
										0x89, 0x50, 0x4E, 0x47,
										0x0D, 0x0A, 0x1A, 0x0A);
				
				case "image/gif" -> matchesHeader(header, 0, 'G', 'I', 'F', '8', '7', 'a')
									|| matchesHeader(header, 0, 'G', 'I', 'F', '8', '9', 'a');
				
				case "image/webp" -> matchesHeader(header, 0, 'R', 'I', 'F', 'F')
									&& matchesHeader(header, 0, 'W', 'E', 'B', 'P');
			
					default -> false;
			};
			
			if(!valid) {
				return "실제 이미지 파일 형식이 올바르지 않습니다.";
			}
			
			
		} catch (IOException e) {
		
			return "이미지 파일을 읽을 수 없습니다.";
			
		}
		
		return null;
	}
	
	private boolean matchesHeader(byte[] header, int offset, int... signature) {
		if(header.length < offset + signature.length) {
			return false;
		}
		
		for(int i = 0; i < signature.length; i++) {
			if((header[offset + i] & 0xFF) != signature[i]) {
				return false;
			}
		}
		
		return true;
		
	}
	
	// 이미지 파일의 SHA-256 해시값 생성
	private String getImageHash(MultipartFile image) throws IOException {
		
		try {
			
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			
			byte[] hash = digest.digest(image.getBytes());
			
			return HexFormat.of().formatHex(hash);
			
		} catch (NoSuchAlgorithmException e) {
			
			throw new IllegalStateException("이미지 해시 생성 실패", e);
		}
	}
	
	// 나눔 상태 변경
	@PostMapping("/shareStatus")
	@ResponseBody
	public ResponseEntity<Map<String, Object>> updateShareStatus(
			@RequestParam("boardNo") int boardNo,
			@RequestParam("shareStatus") String shareStatus,
			@SessionAttribute(value = "loginUser",
					required = false) Member loginUser) {
		
		if(loginUser == null) {
			
			return ResponseEntity.status(401).body(Map.of(
					"success", false,
					"message", "로그인이 필요합니다."
			));
		}
		
		if(shareStatus == null
				|| !ALLOWED_SHARE_STATUS.contains(shareStatus)) {
			
			return ResponseEntity.badRequest().body(Map.of(
					"success", false,
					"message", "올바르지 않은 나눔 상태 입니다."
			));
		}
		 // 게시글 조회
	    Board board = cService.selectBoardDetail(boardNo);

	    if (board == null) {

	        return ResponseEntity.status(404).body(Map.of(
	                "success", false,
	                "message", "존재하지 않는 게시글입니다."
	        ));
	    }

	    if (board.getMemberNo() != loginUser.getMemberNo()) {

	        return ResponseEntity.status(403).body(Map.of(
	                "success", false,
	                "message", "게시글 작성자만 상태를 변경할 수 있습니다."
	        ));
	    }

	    // 나눔게시판 여부 검사
	    if (board.getCategoryNo() != SHARE_CATEGORY_NO) {

	        return ResponseEntity.badRequest().body(Map.of(
	                "success", false,
	                "message", "나눔게시판에서만 상태를 변경할 수 있습니다."
	        ));
	    }

	    // 나눔 상태 변경
	    int result = cService.updateShareStatus(
	            boardNo,
	            loginUser.getMemberNo(),
	            shareStatus
	    );

	    if (result <= 0) {

	        return ResponseEntity.status(409).body(Map.of(
	                "success", false,
	                "message", "나눔 상태 변경에 실패했습니다."
	        ));
	    }

	    return ResponseEntity.ok(Map.of(
	            "success", true,
	            "message", "나눔 상태가 변경되었습니다.",
	            "shareStatus", shareStatus
	    ));
	}
}
