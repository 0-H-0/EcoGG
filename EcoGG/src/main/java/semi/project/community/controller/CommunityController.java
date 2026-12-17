package semi.project.community.controller;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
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
import semi.project.community.model.service.CommunityReportService;
import semi.project.community.model.service.CommunityService;
import semi.project.community.model.vo.Board;
import semi.project.community.model.vo.BoardImage;
import semi.project.community.model.vo.BoardSearch;
import semi.project.community.model.vo.CommunityCategory;
import semi.project.community.model.vo.CommunityReport;
import semi.project.community.model.vo.Reply;
import semi.project.community.util.CommunityHtmlSanitizer;
import semi.project.member.model.vo.Badge;
import semi.project.member.model.vo.Member;
import semi.project.member.service.MemberService;

@Controller
@RequiredArgsConstructor
@RequestMapping("/community")
public class CommunityController {
	private final CommunityService cService;
	private final S3Service s3Service;
	private final CommunityReportService reportService;
	private final MemberService memberService;

	// 이미지 첨부 제한
	private static final int MAX_IMAGE_COUNT = 10;
	private static final long MAX_IMAGE_SIZE = 5 * 1024 * 1024L;
	private static final long MAX_TOTAL_IMAGE_SIZE = 40 * 1024 * 1024L;

	// 이미지 해상도 제한
	private static final int MAX_IMAGE_WIDTH = 8192;
	private static final int MAX_IMAGE_HEIGHT = 8192;
	private static final long MAX_IMAGE_PIXELS = 40_000_000L;

	// 에디터 HTML 최대 길이 제한
	private static final int MAX_HTML_LENGTH = 250_000;

	private static final int SHARE_CATEGORY_NO = 3;

	// 신고 상세 내용 최대 글자 수
	private static final int MAX_REPORT_DETAIL_LENGTH = 500;

	// 허용 신고 사유
	private static final Set<String> ALLOWED_REPORT_REASONS = Set.of("ABUSE", "SPAM", "AD", "FALSE_INFO", "PRIVACY",
			"INAPPROPRIATE", "IMPERSONATION", "FRAUD", "DISRUPTION", "OTHER");

	// 나눔게시판 허용 지역
	private static final Set<String> ALLOWED_SHARE_REGIONS = Set.of("서울", "경기", "인천", "부산", "대구", "대전", "광주", "울산",
			"세종", "강원", "충북", "충남", "전북", "전남", "경북", "경남", "제주");

	// 커뮤니티 등록 및 수정 허용 카테고리
	private static final Set<Integer> ALLOWED_COMMUNITY_CATEGORIES = Set.of(1, 2, 3, 4);

	private static final Set<String> ALLOWED_SHARE_STATUS = Set.of("AVAILABLE", "RESERVED", "COMPLETED");

	// 허용 검색 조건
	private static final Set<String> ALLOWED_SEARCH_CONDITIONS = Set.of("title", "content", "titleContent", "writer");

	// 최대 검색어 길이
	private static final int MAX_KEYWORD_LENGTH = 200;

	// 유효성 검사를 통과한 이미지 S3 저장 (UUID 생성 · 해시값 생성 · S3 업로드 · BoardImage 생성)
	private BoardImage saveImageFile(MultipartFile image, String imageHash) {

		// 검증된 해시값 존재 여부 확인
		if (imageHash == null) {

			throw new IllegalStateException("검증되지 않은 이미지입니다.");
		}

		// 원본 파일명 및 확장자 가져오기
		String originName = image.getOriginalFilename();

		int dotIndex = originName.lastIndexOf(".");

		String extension = originName.substring(dotIndex).toLowerCase(Locale.ROOT);

		// 이미지 용량
		long imageSize = image.getSize();

		// UUID를 이용한 파일명 생성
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
		boardImage.setImageSize(imageSize);
		boardImage.setImageHash(imageHash);

		return boardImage;
	}

	// S3 이미지 목록 삭제
	private boolean deleteS3Images(List<BoardImage> images) {

		boolean success = true;

		for (BoardImage image : images) {

			if (!"s3".equals(image.getImagePath())) {
				continue;
			}

			String key = "community/" + image.getImageRename();

			try {

				s3Service.deleteImage(key);

			} catch (RuntimeException e) {

				System.err.println("S3 이미지 삭제 실패: " + key);

				e.printStackTrace();

				success = false;
			}
		}

		return success;
	}

	// 커뮤니티 게시글 목록
	@GetMapping({ "", "/list" })
	public String selectBoardList(@RequestParam(value = "categoryNo", required = false) Integer categoryNo,
			@RequestParam(value = "page", defaultValue = "1") int page,
			@RequestParam(value = "condition", required = false) String condition,
			@RequestParam(value = "keyword", required = false) String keyword,
			@RequestParam(value = "region", required = false) String region, Model model) {

		if (page < 1) {
			page = 1;
		}

		// 허용되지 않는 검색 조건은 제목 검색으로 변경
		if (condition == null || !ALLOWED_SEARCH_CONDITIONS.contains(condition)) {

			condition = "title";
		}

		// 검색어 앞뒤 공백 제거
		if (keyword != null) {

			keyword = keyword.strip();

			if (keyword.isEmpty()) {

				keyword = null;

			} else if (getCharLength(keyword) > MAX_KEYWORD_LENGTH) {

				model.addAttribute("msg", "검색어는 200자 이하로 입력해주세요.");

				keyword = null;
				page = 1;
			}
		}

		// 나눔게시판 지역 검색값 검증
		if (!Objects.equals(categoryNo, SHARE_CATEGORY_NO) || region == null
				|| !ALLOWED_SHARE_REGIONS.contains(region)) {
			region = null;
		}

		ArrayList<CommunityCategory> categoryList = selectWritableCategories();

		int boardCount = cService.selectBoardCount(categoryNo, condition, keyword, region);

		int maxPage = (int) Math.ceil((double) boardCount / CommunityService.PAGE_SIZE);

		if (maxPage == 0) {
			page = 1;
		} else if (page > maxPage) {
			page = maxPage;
		}

		int pageLimit = 5;

		int startPage = ((page - 1) / pageLimit) * pageLimit + 1;

		int endPage = Math.min(startPage + pageLimit - 1, maxPage);

		ArrayList<Board> list = cService.selectBoardList(categoryNo, page, condition, keyword, region);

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
		model.addAttribute("region", region);
		model.addAttribute("shareRegions", ALLOWED_SHARE_REGIONS.stream().sorted().toList());

		return "views/community/list";
	}

	// 게시글 상세 조회
	@GetMapping("/detail")
	public String selectBoardDetail(@RequestParam("boardNo") int boardNo,
			@RequestParam(value = "replyPage", defaultValue = "1") int replyPage,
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

		// 작성자 프로필 이미지 및 테두리
		String profileImage = board.getAuthorProfileImage();
		String authorIcon = "PROFILE";

		// SVG 기본 프로필
		if ("SVG".equals(board.getAuthorProfileType()) && profileImage != null
				&& profileImage.matches("PROFILE|CALF|DEFAULT|EARTH|SUN|WATER|SMILE|HEART|STAR|FLOWER|CAT|DOG")) {

			authorIcon = profileImage;

			// S3 업로드 프로필 사진
		} else if ("PHOTO".equals(board.getAuthorProfileType()) && profileImage != null
				&& profileImage.startsWith("profile/" + board.getMemberNo() + "/")) {

			try {
				model.addAttribute("authorPhotoUrl", s3Service.getImageUrl(profileImage));
			} catch (software.amazon.awssdk.core.exception.SdkException e) {
				// URL 생성 실패 시 기본 프로필 표시
			}
		}

		model.addAttribute("authorIcon", authorIcon);

		// 작성자 프로필 카드에 표시할 회원 등급 및 최근 획득 명예뱃지
		if (board.getAuthorSeparateMem() != null) {
			model.addAttribute("authorGradeLabel", getAuthorGradeLabel(board.getAuthorSeparateMem()));
			List<Badge> authorBadges = memberService.selectRecentAcquiredBadges(board.getMemberNo());
			model.addAttribute("authorBadges", authorBadges);
		} else {
			model.addAttribute("authorGradeLabel", "");
			model.addAttribute("authorBadges", List.of());
		}

		// HTML 본문인 경우 출력 전 HTML 정제
		if ("HTML".equals(board.getBoardContentType())) {

			String safeBoardContent = CommunityHtmlSanitizer.sanitizeWithImages(board.getBoardContent());

			model.addAttribute("safeBoardContent", safeBoardContent);
		}

		// 댓글 페이지 번호 검사
		if (replyPage < 1) {
			replyPage = 1;
		}

		// 전체 댓글 개수 조회 (일반 댓글 + 답글)
		int replyCount = cService.selectReplyCount(boardNo);

		// 일반 댓글 개수 조회 (페이지 계산용)
		int parentReplyCount = cService.selectParentReplyCount(boardNo);

		// 일반 댓글 개수를 기준으로 페이지 수 계산
		int replyMaxPage = (int) Math.ceil((double) parentReplyCount / CommunityService.REPLY_PAGE_SIZE);

		// 마지막 페이지보다 큰 번호로 접근한 경우
		if (replyMaxPage == 0) {
			replyPage = 1;
		} else if (replyPage > replyMaxPage) {
			replyPage = replyMaxPage;
		}

		// 현재 댓글을 조회하는 회원 번호
		Integer viewerMemberNo = loginUser == null ? null : loginUser.getMemberNo();

		// 고정댓글 조회
		Reply pinnedReply = cService.selectPinnedReply(boardNo, viewerMemberNo);

		// 화면에 고정댓글 전달
		model.addAttribute("pinnedReply", pinnedReply);

		// 현재 페이지 댓글 목록 조회
		ArrayList<Reply> replyList = cService.selectReplyList(boardNo, replyPage, viewerMemberNo);

		// 페이지 번호 그룹 계산
		int replyPageLimit = 5;

		int replyStartPage = ((replyPage - 1) / replyPageLimit) * replyPageLimit + 1;

		int replyEndPage = Math.min(replyStartPage + replyPageLimit - 1, replyMaxPage);

		// 화면에 전달
		model.addAttribute("replyList", replyList);
		model.addAttribute("replyCount", replyCount);
		model.addAttribute("replyPage", replyPage);
		model.addAttribute("replyMaxPage", replyMaxPage);
		model.addAttribute("replyStartPage", replyStartPage);
		model.addAttribute("replyEndPage", replyEndPage);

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

		ArrayList<CommunityCategory> categoryList = selectWritableCategories();

		model.addAttribute("categoryList", categoryList);
		model.addAttribute("selectedCategoryNo", categoryNo);
		model.addAttribute("shareRegions", ALLOWED_SHARE_REGIONS.stream().sorted().toList());
		return "views/community/insert";
	}

	// 게시글 등록 기능
	@PostMapping("/insert")
	public String insertBoard(Board board, @RequestParam(value = "images", required = false) List<MultipartFile> images,
			@RequestParam(value = "thumbnailIndex", defaultValue = "0") int thumbnailIndex,
			@SessionAttribute(value = "loginUser", required = false) Member loginUser, RedirectAttributes ra) {

		if (loginUser == null) {
			return "redirect:/member/login";
		}

		// 이미지 주소 변환을 위한 원본 HTML
		String originalHtml = board.getBoardContent();

		String errorMessage = validateBoard(board);

		if (errorMessage != null) {

			ra.addFlashAttribute("msg", errorMessage);

			return "redirect:/community/insert";
		}

		// 신규 이미지별 해시값 보관
		Map<MultipartFile, String> validatedImageHashes = new HashMap<>();

		String imageValidationMessage = validateEditorImages(images, List.of(), validatedImageHashes);

		if (imageValidationMessage != null) {

			ra.addFlashAttribute("msg", imageValidationMessage);

			return "redirect:/community/insert";
		}

		// 본문 이미지와 실제 첨부 파일 연결 검사
		Document editorDocument;

		try {

			editorDocument = validateEditorImageReferences(originalHtml, images);

		} catch (IllegalArgumentException e) {

			ra.addFlashAttribute("msg", e.getMessage());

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

					BoardImage boardImage = saveImageFile(image, validatedImageHashes.get(image));

					imageList.add(boardImage);
				}
			}

			// 대표 이미지 정보
			BoardImage thumbnailImage = null;

			if (thumbnailIndex >= 0 && thumbnailIndex < imageList.size()) {
				thumbnailImage = imageList.get(thumbnailIndex);
			}

			// 본문 이미지 주소 변환 및 최종 HTML 검증
			String finalHtml = replaceEditorImageSources(editorDocument, imageList);

			board.setBoardContent(finalHtml);

			// 대표 이미지 먼저 등록
			if (thumbnailImage != null) {
				imageList.remove(thumbnailIndex);
				imageList.add(0, thumbnailImage);
			}

			// 게시글 및 이미지 정보 DB 등록
			int result = cService.insertBoardAndImages(board, imageList);

			if (result > 0) {

				ra.addFlashAttribute("msg", "게시글이 등록되었습니다.");

				return "redirect:/community/detail?boardNo=" + result;
			}

			throw new RuntimeException("게시글 등록에 실패했습니다.");

		} catch (RuntimeException e) {

			deleteS3Images(imageList);

			e.printStackTrace();

			ra.addFlashAttribute("msg", "게시글 등록에 실패했습니다.");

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

		if (board == null || !Objects.equals(board.getMemberNo(), loginUser.getMemberNo())
				|| !ALLOWED_COMMUNITY_CATEGORIES.contains(board.getCategoryNo())) {
			ra.addFlashAttribute("msg", "수정할 수 없는 게시글입니다.");
			return "redirect:/community/list";
		}

		model.addAttribute("board", board);

		// 에디터 전달
		String safeEditorContent = CommunityHtmlSanitizer.sanitizeWithImages(board.getBoardContent());
		model.addAttribute("safeEditorContent", safeEditorContent);

		ArrayList<CommunityCategory> categoryList = selectWritableCategories();

		model.addAttribute("categoryList", categoryList);

		// 나눔 지역 목록 전달
		model.addAttribute("shareRegions", ALLOWED_SHARE_REGIONS.stream().sorted().toList());

		// 기존 에디터 이미지 메타데이터 조회
		ArrayList<BoardImage> imageList = cService.selectBoardImageList(boardNo);

		// 기존 로컬 이미지 제외
		imageList.removeIf(image -> !"s3".equals(image.getImagePath()));

		model.addAttribute("imageList", imageList);
		model.addAttribute("search", search);

		return "views/community/update";
	}

	// 게시글 수정 기능
	@PostMapping("/update")
	public String updateBoard(Board board, BoardSearch search,
			@RequestParam(value = "images", required = false) List<MultipartFile> images,
			@RequestParam(value = "thumbnailIndex", defaultValue = "0") int thumbnailIndex,
			@SessionAttribute(value = "loginUser", required = false) Member loginUser, RedirectAttributes ra) {

		if (loginUser == null) {
			return "redirect:/member/login";
		}

		// 게시글 존재 및 작성자 권한 검사
		Board existingBoard = cService.selectBoardDetail(board.getBoardNo());

		if (existingBoard == null || !Objects.equals(existingBoard.getMemberNo(), loginUser.getMemberNo())
				|| !ALLOWED_COMMUNITY_CATEGORIES.contains(existingBoard.getCategoryNo())) {

			ra.addFlashAttribute("msg", "수정할 수 없는 게시글입니다.");

			return "redirect:/community/list";
		}

		// 기존 목록 정보 유지
		ra.addAttribute("boardNo", board.getBoardNo());
		ra.addAttribute("page", search.getPage());
		ra.addAttribute("listCategoryNo", search.getListCategoryNo());
		ra.addAttribute("condition", search.getCondition());
		ra.addAttribute("keyword", search.getKeyword());
		ra.addAttribute("region", search.getRegion());

		// 원본 HTML 보관
		String originalHtml = board.getBoardContent();

		// 게시글 입력값 검사
		String validationMessage = validateBoard(board);

		if (validationMessage != null) {

			ra.addFlashAttribute("msg", validationMessage);

			return "redirect:/community/update";
		}

		// 기존 이미지 목록 조회
		List<BoardImage> existingImages = cService.selectBoardImageList(board.getBoardNo());

		// 수정된 HTML 분석
		Document editorDocument = Jsoup.parseBodyFragment(originalHtml);

		editorDocument.outputSettings().prettyPrint(false);

		// 에디터 본문에 있는 전체 이미지 목록
		Elements editorImages = editorDocument.select("img");

		// 선택한 대표 이미지 주소
		String selectedThumbnailSrc = null;

		// 이미지가 있는 경우에만 대표 이미지 확인
		if (!editorImages.isEmpty()) {

			// 선택 번호가 실제 이미지 범위 안에 있는지 검사
			if (thumbnailIndex < 0 || thumbnailIndex >= editorImages.size()) {

				ra.addFlashAttribute("msg", "대표 이미지 선택 정보가 올바르지 않습니다.");

				return "redirect:/community/update";
			}

			// 선택한 이미지의 실제 주소 가져오기
			selectedThumbnailSrc = editorImages.get(thumbnailIndex).attr("src");
		}

		// 유지할 기존 이미지 목록
		List<BoardImage> retainedImages;

		try {

			retainedImages = getRetainedEditorImages(editorDocument, existingImages, images);

		} catch (IllegalArgumentException e) {

			ra.addFlashAttribute("msg", e.getMessage());

			return "redirect:/community/update";
		}

		// 신규 이미지별 해시값 보관
		Map<MultipartFile, String> validatedImageHashes = new HashMap<>();

		validationMessage = validateEditorImages(images, retainedImages, validatedImageHashes);

		if (validationMessage != null) {

			ra.addFlashAttribute("msg", validationMessage);

			return "redirect:/community/update";
		}

		// 삭제할 기존 이미지 식별
		Set<Integer> retainedImageNos = new HashSet<>();

		for (BoardImage image : retainedImages) {

			retainedImageNos.add(image.getImageNo());

		}

		List<BoardImage> deletedImages = new ArrayList<>();

		for (BoardImage image : existingImages) {

			if (!retainedImageNos.contains(image.getImageNo())) {

				deletedImages.add(image);

			}
		}

		// 로그인 회원 번호 설정
		board.setMemberNo(loginUser.getMemberNo());

		// 신규 이미지 저장 목록
		List<BoardImage> newImages = new ArrayList<>();

		try {

			// 신규 이미지 S3 업로드
			if (images != null) {

				for (MultipartFile image : images) {

					if (image == null || image.isEmpty()) {
						continue;
					}

					BoardImage boardImage = saveImageFile(image, validatedImageHashes.get(image));

					newImages.add(boardImage);
				}
			}

			// 선택한 대표 이미지 정보
			BoardImage thumbnailImage = null;

			// 신규 이미지인지 확인
			if (selectedThumbnailSrc != null && selectedThumbnailSrc.startsWith("/community/pending-image/")) {

				// 신규 이미지의 순서 번호 가져오기
				int pendingIndex = Integer.parseInt(selectedThumbnailSrc.replace("/community/pending-image/", ""));

				// 신규 이미지 목록에서 선택한 이미지 찾기
				if (pendingIndex >= 0 && pendingIndex < newImages.size()) {
					thumbnailImage = newImages.get(pendingIndex);
				}

			} else if (selectedThumbnailSrc != null) {

				// 기존 이미지 목록에서 선택한 이미지 찾기
				for (BoardImage image : retainedImages) {

					String imageSrc = "/community/image/" + image.getImageRename();

					if (imageSrc.equals(selectedThumbnailSrc)) {
						thumbnailImage = image;
						break;
					}
				}
			}

			// 선택한 이미지 정보 확인
			if (selectedThumbnailSrc != null && thumbnailImage == null) {
				throw new IllegalArgumentException("대표 이미지를 찾을 수 없습니다.");
			}

			// 기존 이미지와 신규 이미지를 본문 순서대로 합치기
			List<BoardImage> orderedImages = new ArrayList<>();

			// 기존 이미지 주소와 이미지 정보 연결
			Map<String, BoardImage> retainedImageMap = new HashMap<>();

			for (BoardImage image : retainedImages) {

				String imageSrc = "/community/image/" + image.getImageRename();

				retainedImageMap.put(imageSrc, image);
			}

			// 신규 이미지 순서 번호
			int pendingIndex = 0;

			// 본문에 있는 이미지 순서대로 목록 구성
			for (Element img : editorDocument.select("img")) {

				String src = img.attr("src");

				// 신규 이미지인 경우
				if (src.startsWith("/community/pending-image/")) {

					orderedImages.add(newImages.get(pendingIndex));

					pendingIndex++;

				} else {

					// 기존 이미지인 경우
					BoardImage existingImage = retainedImageMap.get(src);

					if (existingImage == null) {
						throw new IllegalArgumentException("기존 이미지를 찾을 수 없습니다.");
					}

					orderedImages.add(existingImage);
				}
			}

			// 선택한 대표 이미지를 첫 번째로 이동
			if (thumbnailImage != null) {

				orderedImages.remove(thumbnailImage);

				orderedImages.add(0, thumbnailImage);
			}

			// 신규 이미지 주소 변환 및 HTML 정제
			String finalHtml = replaceEditorImageSources(editorDocument, newImages);

			board.setBoardContent(finalHtml);

			board.setBoardContentType("HTML");

			// 게시글 및 이미지 정보 DB 수정
			cService.updateBoardAndImages(board, existingImages, orderedImages);

		} catch (RuntimeException e) {

			e.printStackTrace();

			deleteS3Images(newImages);

			ra.addFlashAttribute("msg", "게시글 수정에 실패했습니다.");

			return "redirect:/community/update";
		}

		boolean imageDeleteSuccess = deleteS3Images(deletedImages);

		// 최종 수정
		if (imageDeleteSuccess) {

			ra.addFlashAttribute("msg", "게시글이 수정되었습니다.");

		} else {

			ra.addFlashAttribute("msg", "게시글은 수정되었지만 일부 이미지 파일 정리에 실패했습니다.");

		}

		return "redirect:/community/detail";
	}

	// 게시글 삭제
	@PostMapping("/delete")
	public String deleteBoard(@RequestParam("boardNo") int boardNo,
			@SessionAttribute(value = "loginUser", required = false) Member loginUser, RedirectAttributes ra) {

		if (loginUser == null) {
			return "redirect:/member/login";
		}

		try {

			// 게시글에 연결된 이미지 목록 조회
			List<BoardImage> imageList = cService.selectBoardImageList(boardNo);

			// 게시글 및 이미지 정보 DB 삭제
			int result = cService.deleteBoard(boardNo, loginUser.getMemberNo(), imageList);

			if (result <= 0) {
				ra.addFlashAttribute("msg", "게시글 삭제에 실패했습니다.");
				return "redirect:/community/detail?boardNo=" + boardNo;
			}

			// DB 삭제 성공 후 S3 이미지 파일 삭제
			boolean imageDeleteSuccess = deleteS3Images(imageList);

			if (imageDeleteSuccess) {
				ra.addFlashAttribute("msg", "게시글이 삭제되었습니다.");
			} else {
				ra.addFlashAttribute("msg", "게시글은 삭제되었지만 일부 이미지 파일 정리에 실패했습니다.");
			}

			return "redirect:/community/list";

		} catch (RuntimeException e) {

			e.printStackTrace();

			ra.addFlashAttribute("msg", "게시글 삭제 중 오류가 발생했습니다.");

			return "redirect:/community/detail?boardNo=" + boardNo;
		}
	}

	// 댓글 등록 (AJAX)

	// 댓글 및 답글 등록 (AJAX)
	@PostMapping("/reply/insert")
	@ResponseBody
	public ResponseEntity<Map<String, Object>> insertReply(Reply reply,
			@RequestParam(value = "replyPage", defaultValue = "1") int replyPage,
			@SessionAttribute(value = "loginUser", required = false) Member loginUser) {

		// 로그인 여부 확인
		if (loginUser == null) {
			return ResponseEntity.status(401).body(Map.of("success", false, "message", "로그인이 필요한 서비스입니다."));
		}

		// 댓글 내용 검사
		String validationMessage = validateReply(reply);

		if (validationMessage != null) {
			return ResponseEntity.badRequest().body(Map.of("success", false, "message", validationMessage));
		}

		// 게시글 번호 검사
		if (reply.getBoardNo() <= 0) {
			return ResponseEntity.badRequest().body(Map.of("success", false, "message", "잘못된 게시글 정보입니다."));
		}

		// 부모 댓글 번호 검사
		if (reply.getParentReplyNo() != null && reply.getParentReplyNo() <= 0) {
			return ResponseEntity.badRequest().body(Map.of("success", false, "message", "잘못된 댓글 정보입니다."));
		}

		// 비밀 댓글 여부 검사
		String secretStatus = reply.getSecretStatus();

		if (secretStatus == null || secretStatus.isBlank()) {
			secretStatus = "N";
		}

		if (!"Y".equals(secretStatus) && !"N".equals(secretStatus)) {
			return ResponseEntity.badRequest().body(Map.of("success", false, "message", "잘못된 비밀 댓글 설정입니다."));
		}

		reply.setSecretStatus(secretStatus);

		// 게시글 존재 여부 확인
		Board board = cService.selectBoardDetail(reply.getBoardNo());

		if (board == null) {
			return ResponseEntity.status(404).body(Map.of("success", false, "message", "게시글을 찾을 수 없습니다."));
		}

		// 로그인 회원 번호 설정
		reply.setMemberNo(loginUser.getMemberNo());

		// 비밀댓글 설정값 확인
		reply.setSecretStatus("Y".equals(reply.getSecretStatus()) ? "Y" : "N");

		// 댓글 등록
		int result = cService.insertReply(reply);

		if (result <= 0) {
			return ResponseEntity.status(409).body(Map.of("success", false, "message", "댓글 등록에 실패했습니다."));
		}

		// 새 댓글과 답글 구분
		if (reply.getParentReplyNo() == null) {

			// 일반 댓글 개수를 기준으로 마지막 페이지 계산
			int parentReplyCount = cService.selectParentReplyCount(reply.getBoardNo());

			int lastPage = (int) Math.ceil((double) parentReplyCount / CommunityService.REPLY_PAGE_SIZE);

			return replyListResponse(reply.getBoardNo(), Math.max(1, lastPage), loginUser.getMemberNo(),
					"댓글이 등록되었습니다.");

		} else {

			// 답글은 현재 일반 댓글 페이지 유지
			if (replyPage < 1) {
				replyPage = 1;
			}

			return replyListResponse(reply.getBoardNo(), replyPage, loginUser.getMemberNo(), "답글이 등록되었습니다.");
		}
	}

	// 댓글 수정 (AJAX)
	@PostMapping("/reply/update")
	@ResponseBody
	public ResponseEntity<Map<String, Object>> updateReply(Reply reply,
			@RequestParam(value = "replyPage", defaultValue = "1") int replyPage,
			@SessionAttribute(value = "loginUser", required = false) Member loginUser) {

		// 로그인 여부 확인
		if (loginUser == null) {
			return ResponseEntity.status(401).body(Map.of("success", false, "message", "로그인이 필요한 서비스입니다."));
		}

		// 댓글 내용 검사
		String validationMessage = validateReply(reply);

		if (validationMessage != null) {
			return ResponseEntity.badRequest().body(Map.of("success", false, "message", validationMessage));
		}

		// 비밀 댓글 여부 검사
		String secretStatus = reply.getSecretStatus();

		if (secretStatus == null || secretStatus.isBlank()) {
			secretStatus = "N";
		}

		if (!"Y".equals(secretStatus) && !"N".equals(secretStatus)) {
			return ResponseEntity.badRequest().body(Map.of("success", false, "message", "잘못된 비밀 댓글 설정입니다."));
		}

		reply.setSecretStatus(secretStatus);

		// 로그인 회원 번호 설정
		reply.setMemberNo(loginUser.getMemberNo());

		// 비밀댓글 설정값 확인
		reply.setSecretStatus("Y".equals(reply.getSecretStatus()) ? "Y" : "N");

		// 댓글 수정
		int result = cService.updateReply(reply);

		if (result <= 0) {
			return ResponseEntity.status(409).body(Map.of("success", false, "message", "댓글 수정에 실패했습니다."));
		}

		return replyListResponse(reply.getBoardNo(), replyPage, loginUser.getMemberNo(), "댓글이 수정되었습니다.");
	}

	// 댓글 삭제 (AJAX)
	@PostMapping("/reply/delete")
	@ResponseBody
	public ResponseEntity<Map<String, Object>> deleteReply(@RequestParam("replyNo") int replyNo,
			@RequestParam("boardNo") int boardNo, @RequestParam(value = "replyPage", defaultValue = "1") int replyPage,
			@SessionAttribute(value = "loginUser", required = false) Member loginUser) {

		if (loginUser == null) {
			return ResponseEntity.status(401).body(Map.of("success", false, "message", "로그인이 필요한 서비스입니다."));
		}

		int result = cService.deleteReply(replyNo, loginUser.getMemberNo(), boardNo);

		if (result <= 0) {
			return ResponseEntity.status(409).body(Map.of("success", false, "message", "댓글 삭제에 실패했습니다."));
		}

		return replyListResponse(boardNo, replyPage, loginUser.getMemberNo(), "댓글이 삭제되었습니다.");
	}

	// 고정댓글 설정 및 해제 (AJAX)
	@PostMapping("/reply/pin")
	@ResponseBody
	public ResponseEntity<Map<String, Object>> togglePinnedReply(@RequestParam("replyNo") int replyNo,
			@RequestParam("boardNo") int boardNo, @RequestParam(value = "replyPage", defaultValue = "1") int replyPage,
			@SessionAttribute(value = "loginUser", required = false) Member loginUser) {

		// 로그인 여부 확인
		if (loginUser == null) {
			return ResponseEntity.status(401).body(Map.of("success", false, "message", "로그인이 필요한 서비스입니다."));
		}

		// 게시글 및 댓글 번호 확인
		if (boardNo <= 0 || replyNo <= 0) {
			return ResponseEntity.badRequest().body(Map.of("success", false, "message", "잘못된 댓글 정보입니다."));
		}

		// 게시글 조회
		Board board = cService.selectBoardDetail(boardNo);

		if (board == null) {
			return ResponseEntity.status(404).body(Map.of("success", false, "message", "게시글을 찾을 수 없습니다."));
		}

		// 게시글 작성자 여부 확인
		if (!Objects.equals(board.getMemberNo(), loginUser.getMemberNo())) {
			return ResponseEntity.status(403).body(Map.of("success", false, "message", "게시글 작성자만 고정댓글을 설정할 수 있습니다."));
		}

		// 고정댓글 설정 또는 해제
		int result = cService.togglePinnedReply(boardNo, replyNo, loginUser.getMemberNo());

		if (result <= 0) {
			return ResponseEntity.status(409).body(Map.of("success", false, "message", "고정댓글 변경에 실패했습니다."));
		}

		// 변경된 댓글 목록 반환
		return replyListResponse(boardNo, replyPage, loginUser.getMemberNo(), "고정댓글이 변경되었습니다.");
	}

	// 답글 목록 조회 (AJAX, 10개씩)
	@GetMapping("/reply/children")
	@ResponseBody
	public ResponseEntity<Map<String, Object>> selectChildReplyList(@RequestParam("boardNo") int boardNo,
			@RequestParam("parentReplyNo") int parentReplyNo,
			@RequestParam(value = "page", defaultValue = "1") int page,
			@SessionAttribute(value = "loginUser", required = false) Member loginUser) {

		// 잘못된 번호 검사
		if (boardNo <= 0 || parentReplyNo <= 0) {
			return ResponseEntity.badRequest().body(Map.of("success", false, "message", "잘못된 댓글 정보입니다."));
		}

		// 페이지 번호 검사
		if (page < 1) {
			page = 1;
		}

		// 게시글 존재 여부 확인
		Board board = cService.selectBoardDetail(boardNo);

		if (board == null) {
			return ResponseEntity.status(404).body(Map.of("success", false, "message", "게시글을 찾을 수 없습니다."));
		}

		// 현재 조회 회원 번호
		Integer viewerMemberNo = loginUser == null ? null : loginUser.getMemberNo();

		// 해당 댓글의 답글 목록 조회
		ArrayList<Reply> childReplyList = cService.selectChildReplyList(boardNo, parentReplyNo, page, viewerMemberNo);

		// 현재 로그인 회원 번호 (비회원 0)
		int loginMemberNo = loginUser == null ? 0 : loginUser.getMemberNo();

		// 답글 목록 및 로그인 회원 번호 반환
		return ResponseEntity.ok(Map.of("success", true, "replyList", childReplyList, "parentReplyNo", parentReplyNo,
				"page", page, "loginMemberNo", loginMemberNo));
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

		if (value == null) {
			return 0;
		}

		return value.codePointCount(0, value.length());
	}

	// 커뮤니티 작성 가능 카테고리 조회
	private ArrayList<CommunityCategory> selectWritableCategories() {

		ArrayList<CommunityCategory> categoryList = new ArrayList<>(cService.selectCategoryList());

		categoryList.removeIf(category -> !ALLOWED_COMMUNITY_CATEGORIES.contains(category.getCategoryNo()));

		return categoryList;
	}

	// 게시글 등록 및 수정 유효성 검사
	private String validateBoard(Board board) {

		// 카테고리 검사
		boolean validCategory = selectWritableCategories().stream()
				.anyMatch(category -> Objects.equals(category.getCategoryNo(), board.getCategoryNo()));

		if (!validCategory) {
			return "올바른 카테고리를 선택해주세요.";
		}

		// 나눔게시판 지역 유효성 검사
		if (board.getCategoryNo() == SHARE_CATEGORY_NO) {

			String region = board.getBoardRegion();

			// 지역을 선택하지 않은 경우
			if (region == null || region.isBlank()) {

				board.setBoardRegion(null);

			} else if (!ALLOWED_SHARE_REGIONS.contains(region)) {

				return "올바른 나눔 지역을 선택해주세요.";
			}

		} else {

			// 나눔게시판이 아닌 경우 지역 정보 제거
			board.setBoardRegion(null);
		}

		// 제목 필수 입력 검사
		if (board.getBoardTitle() == null || board.getBoardTitle().isBlank()) {

			return "게시글 제목을 입력해주세요.";
		}

		// 제목 글자 수 검사
		if (getCharLength(board.getBoardTitle()) > 200) {

			return "게시글 제목은 200자 이하로 입력해주세요.";
		}

		// 에디터 본문 유효성 검사
		return validateEditorContent(board);
	}

	// 에디터 HTML 본문 유효성 검사
	private String validateEditorContent(Board board) {

		String html = board.getBoardContent();

		// 빈 문자열 검사
		if (html == null || html.isBlank()) {
			return "게시글 내용을 입력해주세요.";
		}

		// 과도한 HTML 검사 (250_000)
		if (getCharLength(html) > MAX_HTML_LENGTH) {
			return "게시글의 HTML 데이터가 너무 많습니다.";
		}

		// 위험 HTML 차단
		String safeHtml = CommunityHtmlSanitizer.sanitize(html);

		// 본문 텍스트 추출
		String contentText = CommunityHtmlSanitizer.extractText(safeHtml);

		// 공백 및 보이지 않는 문자 제거
		String emptyCheckText = contentText.replaceAll("(?U)[\\s\\u200B\\uFEFF]", "");

		// 원본 HTML에 이미지가 존재하는지 확인
		boolean hasImage = !Jsoup.parseBodyFragment(html).select("img").isEmpty();

		// 텍스트와 이미지가 모두 없는 경우
		if (emptyCheckText.isEmpty() && !hasImage) {

			return "게시글 내용 또는 이미지를 첨부해주세요.";

		}

		// 텍스트 수 검사
		if (getCharLength(contentText) > 20000) {
			return "게시글 내용은 20,000자 이하로 입력해주세요.";
		}

		// 정제된 HTML 용량 제한
		if (getCharLength(safeHtml) > MAX_HTML_LENGTH) {
			return "게시글의 HTML 데이터가 너무 많습니다.";
		}

		// 검증 통과 HTML로 변경
		board.setBoardContent(safeHtml);

		board.setBoardContentType("HTML");

		return null;
	}

	// 신규 본문 이미지와 실제 첨부 파일 연결 검사
	private Document validateEditorImageReferences(String html, List<MultipartFile> images) {

		Document document = Jsoup.parseBodyFragment(html);

		document.outputSettings().prettyPrint(false);

		Elements imageTags = document.select("img");

		// 실제 첨부 파일 개수 계산
		int fileCount = 0;

		if (images != null) {

			for (MultipartFile image : images) {

				if (image != null && !image.isEmpty()) {
					fileCount++;
				}

			}
		}

		// 본문 이미지와 실제 파일 개수 비교
		if (imageTags.size() != fileCount) {

			throw new IllegalArgumentException("본문 이미지와 첨부 파일 정보가 일치하지 않습니다.");

		}

		// 이미지 임시 주소 검사
		for (int i = 0; i < imageTags.size(); i++) {

			Element img = imageTags.get(i);

			String expectedSrc = "/community/pending-image/" + i;

			if (!expectedSrc.equals(img.attr("src"))) {

				throw new IllegalArgumentException("올바르지 않은 본문 이미지 주소입니다.");

			}
		}

		return document;
	}

	// 본문 이미지 주소 변환 및 HTML 정제
	private String replaceEditorImageSources(Document document, List<BoardImage> newImages) {

		Elements imageTags = document.select("img");

		// 신규 이미지 순서
		int pendingIndex = 0;

		// 최종 이미지 주소 목록
		List<String> expectedSources = new ArrayList<>();

		for (Element img : imageTags) {

			String src = img.attr("src");

			// 신규 이미지인 경우에만 주소 변경
			if (src.startsWith("/community/pending-image/")) {

				String expectedSrc = "/community/pending-image/" + pendingIndex;

				if (!expectedSrc.equals(src) || pendingIndex >= newImages.size()) {

					throw new IllegalArgumentException("올바르지 않은 신규 이미지 정보입니다.");
				}

				BoardImage image = newImages.get(pendingIndex);

				src = "/community/image/" + image.getImageRename();

				img.attr("src", src);

				pendingIndex++;
			}

			// 최종 이미지 주소 저장
			expectedSources.add(src);
		}

		// 신규 이미지 개수 확인
		if (pendingIndex != newImages.size()) {

			throw new IllegalArgumentException("신규 이미지 정보가 일치하지 않습니다.");
		}

		// 이미지가 포함된 HTML 정제
		String safeHtml = CommunityHtmlSanitizer.sanitizeWithImages(document.body().html());

		// 정제 후 이미지 태그 조회
		Elements safeImages = Jsoup.parseBodyFragment(safeHtml).select("img");

		// 정제 전후 이미지 개수 비교
		if (safeImages.size() != expectedSources.size()) {

			throw new IllegalArgumentException("본문 이미지 정제에 실패했습니다.");
		}

		// 정제 후 이미지 주소 및 순서 확인
		for (int i = 0; i < safeImages.size(); i++) {

			if (!expectedSources.get(i).equals(safeImages.get(i).attr("src"))) {

				throw new IllegalArgumentException("본문 이미지 주소가 올바르지 않습니다.");
			}
		}

		// 최종 HTML 길이 검사
		if (getCharLength(safeHtml) > MAX_HTML_LENGTH) {

			throw new IllegalArgumentException("게시글의 HTML 데이터가 너무 많습니다.");
		}

		// 최종 HTML 본문 텍스트 추출
		String contentText = CommunityHtmlSanitizer.extractText(safeHtml);

		// 공백 및 보이지 않는 문자 제거
		String emptyCheckText = contentText.replaceAll("(?U)[\\s\\u200B\\uFEFF]", "");

		// 정제 후 텍스트와 이미지가 모두 없는 경우
		if (emptyCheckText.isEmpty() && safeImages.isEmpty()) {

			throw new IllegalArgumentException("게시글 내용 또는 이미지를 첨부해주세요.");
		}

		// 최종 본문 글자 수 검사
		if (getCharLength(contentText) > 20000) {

			throw new IllegalArgumentException("게시글 내용은 20,000자 이하로 입력해주세요.");
		}
		return safeHtml;
	}

	// 댓글 목록 및 페이징 정보 응답
	private ResponseEntity<Map<String, Object>> replyListResponse(int boardNo, int replyPage, int loginMemberNo,
			String message) {

		// 전체 댓글 개수 (일반 댓글 + 답글)
		int replyCount = cService.selectReplyCount(boardNo);

		// 일반 댓글 개수 (페이지 계산용)
		int parentReplyCount = cService.selectParentReplyCount(boardNo);

		// 일반 댓글 기준으로 페이지 수 계산
		int replyMaxPage = (int) Math.ceil((double) parentReplyCount / CommunityService.REPLY_PAGE_SIZE);

		// 페이지 번호 검사
		if (replyPage < 1) {
			replyPage = 1;
		}

		if (replyMaxPage == 0) {
			replyPage = 1;
		} else if (replyPage > replyMaxPage) {
			replyPage = replyMaxPage;
		}

		// 현재 페이지 댓글 조회
		ArrayList<Reply> replyList = cService.selectReplyList(boardNo, replyPage, loginMemberNo);

		// 고정댓글 조회
		Reply pinnedReply = cService.selectPinnedReply(boardNo, loginMemberNo);

		// 페이지 번호 그룹
		int replyPageLimit = 5;

		int replyStartPage = ((replyPage - 1) / replyPageLimit) * replyPageLimit + 1;

		int replyEndPage = Math.min(replyStartPage + replyPageLimit - 1, replyMaxPage);

		// 응답 데이터 생성
		Map<String, Object> response = new HashMap<>();

		response.put("success", true);
		response.put("message", message);
		response.put("replyList", replyList);
		response.put("pinnedReply", pinnedReply);
		response.put("replyCount", replyCount);
		response.put("parentReplyCount", parentReplyCount);
		response.put("replyPage", replyPage);
		response.put("replyMaxPage", replyMaxPage);
		response.put("replyStartPage", replyStartPage);
		response.put("replyEndPage", replyEndPage);
		response.put("loginMemberNo", loginMemberNo);

		return ResponseEntity.ok(response);
	}

	private String validateReply(Reply reply) {

		if (reply.getReplyContent() == null || reply.getReplyContent().isBlank()) {
			return "댓글 내용을 입력해주세요.";
		}

		if (getCharLength(reply.getReplyContent()) > 1000) {
			return "댓글은 1,000자 이하로 입력해주세요.";
		}

		return null;
	}

	// 신고 사유 및 상세 내용 유효성 검사
	private String validateReport(String reportReason, String reportDetail) {

		if (reportReason == null || !ALLOWED_REPORT_REASONS.contains(reportReason)) {

			return "올바른 신고 사유를 선택해주세요.";
		}

		if (getCharLength(reportDetail) > MAX_REPORT_DETAIL_LENGTH) {

			return "신고 상세 내용은 500자 이하로 입력해주세요.";
		}

		if ("OTHER".equals(reportReason) && (reportDetail == null || reportDetail.isBlank())) {

			return "기타 신고 사유의 상세 내용을 입력해주세요.";
		}

		return null;
	}

	// 게시글 신고 (AJAX)
	@PostMapping("/report/board")
	@ResponseBody
	public ResponseEntity<Map<String, Object>> reportBoard(@RequestParam("boardNo") int boardNo,
			@RequestParam("reportReason") String reportReason,
			@RequestParam(value = "reportDetail", required = false) String reportDetail,
			@SessionAttribute(value = "loginUser", required = false) Member loginUser) {

		// 로그인 여부 검사
		if (loginUser == null) {

			return reportError(401, "로그인이 필요한 서비스입니다.");
		}

		// 신고 사유 검사
		String validationMessage = validateReport(reportReason, reportDetail);

		if (validationMessage != null) {

			return reportError(400, validationMessage);
		}

		// 신고 대상 게시글 조회
		Board board = cService.selectBoardDetail(boardNo);

		if (board == null || !ALLOWED_COMMUNITY_CATEGORIES.contains(board.getCategoryNo())) {

			return reportError(404, "신고할 게시글을 찾을 수 없습니다.");
		}

		// 본인 게시글 신고 방지
		if (Objects.equals(board.getMemberNo(), loginUser.getMemberNo())) {

			return reportError(400, "본인의 게시글은 신고할 수 없습니다.");
		}

		// 신고 정보 생성
		CommunityReport report = new CommunityReport();

		report.setReportType("BOARD");
		report.setBoardNo(boardNo);
		report.setTargetMemberNo(board.getMemberNo());
		report.setReporterNo(loginUser.getMemberNo());
		report.setReportReason(reportReason);
		report.setReportDetail(reportDetail);

		// 신고 당시 게시글 내용 저장
		report.setTargetTitle(board.getBoardTitle());

		if ("HTML".equals(board.getBoardContentType())) {

			report.setTargetContent(CommunityHtmlSanitizer
					.extractText(CommunityHtmlSanitizer.sanitizeWithImages(board.getBoardContent())));

		} else {

			report.setTargetContent(board.getBoardContent());
		}

		return saveCommunityReport(report);
	}

	// 댓글 신고 (AJAX)
	@PostMapping("/report/reply")
	@ResponseBody
	public ResponseEntity<Map<String, Object>> reportReply(@RequestParam("boardNo") int boardNo,
			@RequestParam("replyNo") int replyNo, @RequestParam("reportReason") String reportReason,
			@RequestParam(value = "reportDetail", required = false) String reportDetail,
			@SessionAttribute(value = "loginUser", required = false) Member loginUser) {

		// 로그인 여부 검사
		if (loginUser == null) {

			return reportError(401, "로그인이 필요한 서비스입니다.");
		}

		// 신고 사유 검사
		String validationMessage = validateReport(reportReason, reportDetail);

		if (validationMessage != null) {

			return reportError(400, validationMessage);
		}

		// 신고 대상 댓글 조회
		Reply reply = cService.selectReportReply(replyNo, boardNo);

		if (reply == null) {

			return reportError(404, "신고할 댓글을 찾을 수 없습니다.");
		}

		// 본인 댓글 신고 방지
		if (Objects.equals(reply.getMemberNo(), loginUser.getMemberNo())) {

			return reportError(400, "본인의 댓글은 신고할 수 없습니다.");
		}

		// 신고 정보 생성
		CommunityReport report = new CommunityReport();

		report.setReportType("REPLY");
		report.setBoardNo(boardNo);
		report.setReplyNo(replyNo);
		report.setTargetMemberNo(reply.getMemberNo());
		report.setReporterNo(loginUser.getMemberNo());
		report.setReportReason(reportReason);
		report.setReportDetail(reportDetail);

		// 신고 당시 댓글 내용 저장
		report.setTargetTitle(reply.getBoardTitle());
		report.setTargetContent(reply.getReplyContent());

		return saveCommunityReport(report);
	}

	// 신고 저장 및 결과 응답
	private ResponseEntity<Map<String, Object>> saveCommunityReport(CommunityReport report) {

		try {

			boolean result = reportService.saveReport(report);

			// 중복 신고
			if (!result) {

				return reportError(409, "이미 신고한 대상입니다.");
			}

			return ResponseEntity.ok(Map.of("success", true, "message", "신고가 정상적으로 접수되었습니다."));

		} catch (RuntimeException e) {

			e.printStackTrace();

			return reportError(500, "신고 접수에 실패했습니다.");
		}
	}

	// 공통 신고 오류 응답
	private ResponseEntity<Map<String, Object>> reportError(int status, String message) {

		return ResponseEntity.status(status).body(Map.of("success", false, "message", message));
	}

	// 이미지 첨부 유효성 검사
	private String validateImages(List<MultipartFile> images, int existingImageCount, long existingImageSize,
			Set<String> existingImageHashes, Map<MultipartFile, String> validatedImageHashes) {

		// 검사할 신규 이미지 목록
		List<MultipartFile> filesToValidate = new ArrayList<>();

		long totalSize = existingImageSize;

		// 1차 검사: 빈 파일 및 용량 검사
		if (images != null) {

			for (MultipartFile image : images) {

				if (image == null) {
					continue;
				}

				// 빈 파일 검사
				if (image.isEmpty()) {

					String originName = image.getOriginalFilename();

					// 파일을 선택하지 않은 경우
					if (originName == null || originName.isBlank()) {
						continue;
					}

					return "비어 있는 파일은 첨부할 수 없습니다.";
				}

				// 개별 이미지 용량 검사
				if (image.getSize() > MAX_IMAGE_SIZE) {

					return "이미지는 한 장당 5MB 이하로 첨부해주세요.";
				}

				filesToValidate.add(image);

				totalSize += image.getSize();
			}
		}

		// 전체 이미지 개수 검사
		if (existingImageCount + filesToValidate.size() > MAX_IMAGE_COUNT) {

			return "이미지는 최대 10개까지 첨부할 수 있습니다.";
		}

		// 전체 이미지 용량 검사
		if (totalSize > MAX_TOTAL_IMAGE_SIZE) {

			return "첨부 이미지의 전체 용량은 40MB 이하로 제한됩니다.";
		}

		// 기존 이미지 해시값 가져오기
		Set<String> imageHashes = new HashSet<>(existingImageHashes);

		// 2차 검사: 파일 형식 및 중복 검사
		for (MultipartFile image : filesToValidate) {

			// 이미지 형식 검사
			String formatMessage = validateImageFormat(image);

			if (formatMessage != null) {

				return formatMessage;
			}

			// 이미지 해상도 검사
			String resolutionMessage = validateImageResolution(image);

			if (resolutionMessage != null) {

				return resolutionMessage;
			}

			try {

				// SHA-256 해시값 계산
				String imageHash = getImageHash(image);

				// 중복 이미지 검사
				if (!imageHashes.add(imageHash)) {

					return "동일한 이미지는 중복 첨부할 수 없습니다.";
				}

				// 검증된 해시값 저장
				validatedImageHashes.put(image, imageHash);

			} catch (IOException e) {

				return "이미지 파일을 읽을 수 없습니다.";
			}
		}

		return null;
	}

	// 에디터 기존 이미지 및 신규 이미지 통합 검사
	private String validateEditorImages(List<MultipartFile> images, List<BoardImage> retainedImages,
			Map<MultipartFile, String> validatedImageHashes) {

		long existingImageSize = 0;

		Set<String> existingImageHashes = new HashSet<>();

		// 유지할 기존 이미지 정보 검사
		for (BoardImage image : retainedImages) {

			Long imageSize = image.getImageSize();

			String imageHash = image.getImageHash();

			// 이미지 메타데이터 검사
			if (imageSize == null || imageSize <= 0 || imageHash == null || !imageHash.matches("[0-9a-f]{64}")) {

				return "기존 이미지 정보가 올바르지 않습니다.";
			}

			// 기존 이미지 개별 용량 검사
			if (imageSize > MAX_IMAGE_SIZE) {

				return "이미지는 한 장당 5MB 이하로 첨부해주세요.";
			}

			// 기존 이미지 용량 합산
			existingImageSize += imageSize;

			// 기존 이미지 중복 검사
			if (!existingImageHashes.add(imageHash)) {

				return "동일한 이미지는 중복 첨부할 수 없습니다.";
			}
		}

		// 기존 이미지 정보를 포함하여 신규 이미지 검사
		return validateImages(images, retainedImages.size(), existingImageSize, existingImageHashes,
				validatedImageHashes);
	}

	// 수정 후 본문에 남아 있는 기존 이미지 조회
	private List<BoardImage> getRetainedEditorImages(Document document, List<BoardImage> existingImages,
			List<MultipartFile> images) {

		// 기존 이미지 주소와 DB 이미지 정보 연결
		Map<String, BoardImage> existingImageMap = new HashMap<>();

		for (BoardImage image : existingImages) {

			if ("s3".equals(image.getImagePath())) {

				String src = "/community/image/" + image.getImageRename();

				existingImageMap.put(src, image);
			}
		}

		// 유지할 기존 이미지 목록
		List<BoardImage> retainedImages = new ArrayList<>();

		// 동일한 이미지 주소의 중복 사용 방지
		Set<String> usedSources = new HashSet<>();

		// 신규 이미지 번호
		int pendingIndex = 0;

		// 수정된 HTML의 이미지 검사
		for (Element img : document.select("img")) {

			String src = img.attr("src");

			// 동일한 이미지 주소 중복 검사
			if (!usedSources.add(src)) {

				throw new IllegalArgumentException("동일한 이미지는 중복 첨부할 수 없습니다.");
			}

			// 신규 이미지인 경우
			if (src.startsWith("/community/pending-image/")) {

				String expectedSrc = "/community/pending-image/" + pendingIndex;

				if (!expectedSrc.equals(src)) {

					throw new IllegalArgumentException("올바르지 않은 신규 이미지 정보입니다.");
				}

				pendingIndex++;

				continue;
			}

			// 기존 이미지인 경우
			BoardImage existingImage = existingImageMap.get(src);

			if (existingImage == null) {

				throw new IllegalArgumentException("해당 게시글에 등록된 이미지가 아닙니다.");
			}

			retainedImages.add(existingImage);
		}

		// 실제 신규 첨부 파일 개수
		int fileCount = 0;

		if (images != null) {

			for (MultipartFile image : images) {

				if (image != null && !image.isEmpty()) {

					fileCount++;
				}
			}
		}

		// HTML 신규 이미지와 실제 파일 개수 비교
		if (pendingIndex != fileCount) {

			throw new IllegalArgumentException("본문 이미지와 첨부 파일 정보가 일치하지 않습니다.");
		}

		return retainedImages;
	}

	// 파일명 · 확장자 · MIME Type · 시그니처 검사
	private String validateImageFormat(MultipartFile image) {

		String originName = image.getOriginalFilename();

		if (originName == null || originName.isBlank()) {
			return "이미지 파일명이 올바르지 않습니다.";
		}

		int dotIndex = originName.lastIndexOf(".");

		if (dotIndex == -1) {
			return "이미지 확장자가 없습니다.";
		}

		String extension = originName.substring(dotIndex).toLowerCase(Locale.ROOT);

		// 확장자에 해당하는 MIME Type
		String expectedMime = switch (extension) {
		case ".jpg", ".jpeg" -> "image/jpeg";
		case ".png" -> "image/png";
		case ".gif" -> "image/gif";
		case ".webp" -> "image/webp";
		default -> null;
		};

		if (expectedMime == null) {
			return "지원하지 않는 이미지 확장자입니다.";
		}

		// Mime Type 일치 여부 검사
		if (!expectedMime.equals(image.getContentType())) {
			return "이미지 확장자와 파일 형식이 일치하지 않습니다.";
		}

		// 실제 파일 앞부분 확인
		try (InputStream input = image.getInputStream()) {

			byte[] header = input.readNBytes(16);

			if (header.length < 16) {
				return "올바르지 않은 이미지 파일입니다.";
			}

			boolean valid = switch (expectedMime) {
			case "image/jpeg" -> matchesHeader(header, 0, 0xFF, 0xD8, 0XFF);

			case "image/png" -> matchesHeader(header, 0, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A);

			case "image/gif" -> matchesHeader(header, 0, 'G', 'I', 'F', '8', '7', 'a')
					|| matchesHeader(header, 0, 'G', 'I', 'F', '8', '9', 'a');

			case "image/webp" ->
				matchesHeader(header, 0, 'R', 'I', 'F', 'F') && matchesHeader(header, 8, 'W', 'E', 'B', 'P');

			default -> false;
			};

			if (!valid) {
				return "실제 이미지 파일 형식이 올바르지 않습니다.";
			}

		} catch (IOException e) {

			return "이미지 파일을 읽을 수 없습니다.";

		}

		return null;
	}

	// 이미지 해상도 검사
	private String validateImageResolution(MultipartFile image) {

		try {

			int[] dimensions = getImageDimensions(image);

			int width = dimensions[0];
			int height = dimensions[1];

			if (width <= 0 || height <= 0) {

				return "올바르지 않은 이미지 해상도입니다.";
			}

			if (width > MAX_IMAGE_WIDTH || height > MAX_IMAGE_HEIGHT) {

				return "이미지의 가로 및 세로 해상도는 8192px 이하로 제한됩니다.";
			}

			if ((long) width * height > MAX_IMAGE_PIXELS) {

				return "이미지의 전체 픽셀 수는 4,000만 픽셀 이하로 제한됩니다.";
			}

			return null;

		} catch (IOException | RuntimeException e) {

			return "이미지의 해상도 정보를 읽을 수 없습니다.";
		}
	}

	// 이미지 가로 및 세로 해상도 조회
	private int[] getImageDimensions(MultipartFile image) throws IOException {

		try (InputStream input = image.getInputStream()) {

			// WebP 해상도 조회
			if ("image/webp".equals(image.getContentType())) {

				return getWebpDimensions(input);
			}

			// GIF 전체 캔버스 해상도 조회
			if ("image/gif".equals(image.getContentType())) {

				byte[] header = input.readNBytes(10);

				if (header.length < 10) {

					throw new IOException("잘못된 GIF 헤더");
				}

				return new int[] { readLittleEndian(header, 6, 2), readLittleEndian(header, 8, 2) };
			}

			// JPEG 및 PNG 해상도 조회
			try (MemoryCacheImageInputStream stream = new MemoryCacheImageInputStream(input)) {

				var readers = ImageIO.getImageReaders(stream);

				if (!readers.hasNext()) {

					throw new IOException("이미지 형식 확인 실패");
				}

				ImageReader reader = readers.next();

				try {

					reader.setInput(stream, true, true);

					return new int[] { reader.getWidth(0), reader.getHeight(0) };

				} finally {

					reader.dispose();
				}
			}
		}
	}

	// WebP 이미지 해상도 조회
	private int[] getWebpDimensions(InputStream input) throws IOException {

		byte[] header = input.readNBytes(30);

		// 확장 WebP (VP8X)
		if (header.length >= 30 && matchesHeader(header, 12, 'V', 'P', '8', 'X')) {

			return new int[] { readLittleEndian(header, 24, 3) + 1, readLittleEndian(header, 27, 3) + 1 };
		}

		// 무손실 WebP (VP8L)
		if (header.length >= 25 && matchesHeader(header, 12, 'V', 'P', '8', 'L') && matchesHeader(header, 20, 0x2F)) {

			int bits = readLittleEndian(header, 21, 4);

			return new int[] { (bits & 0x3FFF) + 1, ((bits >>> 14) & 0x3FFF) + 1 };
		}

		// 손실 WebP (VP8)
		if (header.length >= 30 && matchesHeader(header, 12, 'V', 'P', '8', ' ')
				&& matchesHeader(header, 23, 0x9D, 0x01, 0x2A)) {

			return new int[] { readLittleEndian(header, 26, 2) & 0x3FFF, readLittleEndian(header, 28, 2) & 0x3FFF };
		}

		throw new IOException("잘못된 WebP 헤더");
	}

	// Little Endian 바이트 데이터를 정수로 변환
	private int readLittleEndian(byte[] data, int offset, int length) {

		int result = 0;

		for (int i = 0; i < length; i++) {

			result |= (data[offset + i] & 0xFF) << (8 * i);
		}

		return result;
	}

	private boolean matchesHeader(byte[] header, int offset, int... signature) {
		if (header.length < offset + signature.length) {
			return false;
		}

		for (int i = 0; i < signature.length; i++) {
			if ((header[offset + i] & 0xFF) != signature[i]) {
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

	// 마이페이지와 동일한 회원 등급 명칭 반환
	private String getAuthorGradeLabel(String separateMem) {
		if ("Y".equals(separateMem)) return "관리자";
		if ("1".equals(separateMem)) return "푸른 새싹";
		if ("2".equals(separateMem)) return "작은 실천가";
		if ("3".equals(separateMem)) return "푸른빛 생활가";
		if ("4".equals(separateMem)) return "지구의 동반자";
		if ("5".equals(separateMem)) return "지구의 수호자";
		return "등급 정보 없음";
	}

	// 나눔 상태 변경
	@PostMapping("/shareStatus")
	@ResponseBody
	public ResponseEntity<Map<String, Object>> updateShareStatus(@RequestParam("boardNo") int boardNo,
			@RequestParam("shareStatus") String shareStatus,
			@SessionAttribute(value = "loginUser", required = false) Member loginUser) {

		if (loginUser == null) {

			return ResponseEntity.status(401).body(Map.of("success", false, "message", "로그인이 필요합니다."));
		}

		if (shareStatus == null || !ALLOWED_SHARE_STATUS.contains(shareStatus)) {

			return ResponseEntity.badRequest().body(Map.of("success", false, "message", "올바르지 않은 나눔 상태 입니다."));
		}
		// 게시글 조회
		Board board = cService.selectBoardDetail(boardNo);

		if (board == null) {

			return ResponseEntity.status(404).body(Map.of("success", false, "message", "존재하지 않는 게시글입니다."));
		}

		if (!Objects.equals(board.getMemberNo(), loginUser.getMemberNo())) {

			return ResponseEntity.status(403).body(Map.of("success", false, "message", "게시글 작성자만 상태를 변경할 수 있습니다."));
		}

		// 나눔게시판 여부 검사
		if (board.getCategoryNo() != SHARE_CATEGORY_NO) {

			return ResponseEntity.badRequest().body(Map.of("success", false, "message", "나눔게시판에서만 상태를 변경할 수 있습니다."));
		}

		// 나눔 상태 변경
		int result = cService.updateShareStatus(boardNo, loginUser.getMemberNo(), shareStatus);

		if (result <= 0) {

			return ResponseEntity.status(409).body(Map.of("success", false, "message", "나눔 상태 변경에 실패했습니다."));
		}

		return ResponseEntity.ok(Map.of("success", true, "message", "나눔 상태가 변경되었습니다.", "shareStatus", shareStatus));
	}

	// 에디터 본문 이미지 조회
	@GetMapping("/image/{imageRename}")
	public ResponseEntity<Void> selectEditorImage(@PathVariable("imageRename") String imageRename) {

		// 이미지 파일명 형식 검사
		if (!imageRename.matches(
				"[0-9a-f]{8}-[0-9a-f]{4}-" + "[0-9a-f]{4}-[0-9a-f]{4}-" + "[0-9a-f]{12}\\.(jpg|jpeg|png|gif|webp)")) {

			return ResponseEntity.notFound().build();
		}

		// DB에 등록된 이미지인지 확인
		BoardImage image = cService.selectEditorImage(imageRename);

		if (image == null) {

			return ResponseEntity.notFound().build();

		}

		// 실제 S3 이미지 주소 생성
		String key = "community/" + image.getImageRename();

		String imageUrl = s3Service.getImageUrl(key);

		// S3 이미지 주소로 이동
		return ResponseEntity.status(302).location(URI.create(imageUrl)).header("Cache-Control", "no-store").build();
	}
}
