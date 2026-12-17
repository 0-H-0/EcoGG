package semi.project.info.controller;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.URLConnection;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import semi.project.common.service.S3Service;
import semi.project.community.model.vo.Board;
import semi.project.community.model.vo.BoardImage;
import semi.project.info.model.service.InfoBoardService;
import semi.project.member.model.vo.Member;

@Controller
@lombok.extern.slf4j.Slf4j
@RequiredArgsConstructor
@RequestMapping("/info")
public class InfoBoardController {

    private static final int PAGE_SIZE = 10;
    private static final int PAGE_GROUP_SIZE = 5;
    private static final long MAX_FILE_SIZE = 15L * 1024 * 1024;

    private final InfoBoardService service;
    private final S3Service s3Service;

    @GetMapping({"", "/notice"})
    public String noticeList(
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "keyword", defaultValue = "") String keyword,
            Model model) {

        return showList("공지사항게시판", "/info/notice", page, keyword.trim(), model);
    }
    @GetMapping("/policy")
    public String policyPage() {
        return "views/info/policy";
    }
    @GetMapping("/guide")
    public String guideList(
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "keyword", defaultValue = "") String keyword,
            Model model) {

        return showList("실천가이드게시판", "/info/guide", page, keyword.trim(), model);
    }
    @GetMapping("/inquiry")
    public String inquiryPage() {
        return "views/info/inquiry";
    }

    private String showList(
            String type,
            String path,
            int requestedPage,
            String keyword,
            Model model) {

        int boardCount = service.count(type, keyword);
        int maxPage = (int) Math.ceil(boardCount / (double) PAGE_SIZE);
        int page = Math.max(1, Math.min(requestedPage, Math.max(maxPage, 1)));

        int startRow = (page - 1) * PAGE_SIZE + 1;
        int endRow = page * PAGE_SIZE;

        int startPage =
                ((page - 1) / PAGE_GROUP_SIZE) * PAGE_GROUP_SIZE + 1;
        int endPage = Math.min(startPage + PAGE_GROUP_SIZE - 1, maxPage);

        model.addAttribute("boardType", type);
        model.addAttribute("boardPath", path);
        model.addAttribute("boardCount", boardCount);
        model.addAttribute("keyword", keyword);
        model.addAttribute("startRow", startRow);
        model.addAttribute("list", service.findPage(type, keyword, startRow, endRow));
        model.addAttribute("page", page);
        model.addAttribute("maxPage", maxPage);
        model.addAttribute("startPage", startPage);
        model.addAttribute("endPage", endPage);

        return "views/info/list";
        
    }
    @PostMapping("/detail")
    public String openDetail(
            @RequestParam(name = "boardNo") int boardNo,
            RedirectAttributes ra) {

        Board board = service.findById(boardNo);

        if (board == null) {
            ra.addFlashAttribute("msg", "게시글이 없거나 삭제되었습니다.");
            return "redirect:/info";
        }

        service.increaseViewCount(boardNo);
        return "redirect:/info/detail?boardNo=" + boardNo;
    }
    @GetMapping("/detail")
    public String detail(
            @RequestParam(name = "boardNo") int boardNo,
            HttpSession session,
            Model model,
            RedirectAttributes ra) {

        Board board = service.findById(boardNo);

        if (board == null) {
            ra.addFlashAttribute("msg", "게시글이 없거나 삭제되었습니다.");
            return "redirect:/info";
        }

        Member loginUser = (Member) session.getAttribute("loginUser");
        boolean liked = loginUser != null
                && service.liked(boardNo, loginUser.getMemberNo());

        model.addAttribute("board", board);
        String image = board.getAuthorProfileImage();
        String icon = "PROFILE";
        if ("SVG".equals(board.getAuthorProfileType()) && image != null
                && image.matches("PROFILE|CALF|DEFAULT|EARTH|SUN|WATER|SMILE|HEART|STAR|FLOWER|CAT|DOG")) {
            icon = image;
        } else if ("PHOTO".equals(board.getAuthorProfileType()) && image != null
                && image.startsWith("profile/" + board.getMemberNo() + "/")) {
            try {
                model.addAttribute("authorPhotoUrl", s3Service.getImageUrl(image));
            } catch (software.amazon.awssdk.core.exception.SdkException ex) {
                log.warn("작성자 프로필 URL 생성 실패 (게시글 번호 {})", boardNo);
            }
        }
        model.addAttribute("authorIcon", icon);
        model.addAttribute("imageList", service.attachments(boardNo));
        model.addAttribute("liked", liked);
        model.addAttribute(
                "boardPath",
                "공지사항게시판".equals(board.getCategoryName())
                        ? "/info/notice"
                        : "/info/guide");

        return "views/info/detail";
    }

    @GetMapping("/write")
    public String writeForm(
            @RequestParam(name = "type", defaultValue = "공지사항게시판") String type,
            HttpSession session,
            Model model,
            RedirectAttributes ra) {

        if (!isAdmin(session)) {
            return deny(ra);
        }

        if (!isValidType(type)) {
            type = "공지사항게시판";
        }

        model.addAttribute("boardType", type);
        model.addAttribute("board", null);
        model.addAttribute("imageList", List.of());

        return "views/info/form";
    }

    @PostMapping("/write")
    public String write(
            @RequestParam(name = "type") String type,
            @RequestParam(name = "boardTitle") String boardTitle,
            @RequestParam(name = "boardContent") String boardContent,
            @RequestParam(name = "files", required = false)
                    List<MultipartFile> files,
            HttpSession session,
            RedirectAttributes ra) {

        if (!isAdmin(session)) {
            return deny(ra);
        }

        if (!isValidType(type)
                || boardTitle == null || boardTitle.isBlank()
                || boardContent == null || boardContent.isBlank()) {
            ra.addFlashAttribute("msg", "제목과 내용을 입력해 주세요.");
            return "redirect:/info/write?type=" + encode(type);
        }

        Member loginUser = (Member) session.getAttribute("loginUser");
        int categoryNo = service.categoryNo(type);

        if (categoryNo == 0) {
            ra.addFlashAttribute(
                    "msg",
                    "게시판 카테고리가 DB에 없습니다. COMMUNITY_CATEGORY를 확인해 주세요.");
            return "redirect:/info";
        }

        Board board = new Board();
        board.setMemberNo(loginUser.getMemberNo());
        board.setCategoryNo(categoryNo);
        board.setBoardTitle(boardTitle.trim());
        board.setBoardContent(boardContent);

        List<BoardImage> attachments = new ArrayList<>();

        try {
            saveUploads(files, attachments);

            int boardNo = service.create(board, attachments);

            ra.addFlashAttribute("msg", "게시글을 등록했습니다.");

            if ("실천가이드게시판".equals(type)) {
                return "redirect:/info/guide";
            }
            return "redirect:/info/notice";

        } catch (Exception e) {
            deleteS3Uploads(attachments);
            ra.addFlashAttribute(
                    "msg",
                    e.getMessage() == null
                            ? "게시글 등록에 실패했습니다."
                            : e.getMessage());
            return "redirect:/info/write?type=" + encode(type);
        }
    }

    @GetMapping("/edit")
    public String editForm(
            @RequestParam(name = "boardNo") int boardNo,
            HttpSession session,
            Model model,
            RedirectAttributes ra) {

        if (!isAdmin(session)) {
            return deny(ra);
        }

        Board board = service.findById(boardNo);

        if (board == null) {
            ra.addFlashAttribute("msg", "게시글이 없습니다.");
            return "redirect:/info";
        }

        model.addAttribute("board", board);
        model.addAttribute("boardType", board.getCategoryName());
        model.addAttribute("imageList", service.attachments(boardNo));

        return "views/info/form";
    }

    @PostMapping("/edit")
    public String edit(
            @RequestParam(name = "boardNo") int boardNo,
            @RequestParam(name = "boardTitle") String boardTitle,
            @RequestParam(name = "boardContent") String boardContent,
            @RequestParam(name = "deleteImageNo", required = false)
                    List<Integer> deleteImageNos,
            @RequestParam(name = "files", required = false)
                    List<MultipartFile> files,
            HttpSession session,
            RedirectAttributes ra) {

        if (!isAdmin(session)) {
            return deny(ra);
        }

        Board board = service.findById(boardNo);

        if (board == null) {
            ra.addFlashAttribute("msg", "게시글이 없습니다.");
            return "redirect:/info";
        }

        if (boardTitle == null || boardTitle.isBlank()
                || boardContent == null || boardContent.isBlank()) {
            ra.addFlashAttribute("msg", "제목과 내용을 입력해 주세요.");
            return "redirect:/info/edit?boardNo=" + boardNo;
        }

        service.update(boardNo, boardTitle.trim(), boardContent);

        if (deleteImageNos != null) {
            for (int imageNo : deleteImageNos) {
                BoardImage image = service.attachment(imageNo);

                if (image != null
                        && service.deleteAttachment(imageNo, boardNo) > 0) {
                    if ("s3".equals(image.getImagePath())) {
                        s3Service.deleteImage("info/" + image.getImageRename());
                    } else {
                        new File(image.getImagePath(), image.getImageRename()).delete();
                    }
                }
            }
        }

        List<BoardImage> attachments = new ArrayList<>();

        try {
            saveUploads(files, attachments);

            for (BoardImage image : attachments) {
                image.setBoardNo(boardNo);
                service.addAttachment(image);
            }

            ra.addFlashAttribute("msg", "게시글을 수정했습니다.");

        } catch (Exception e) {
            deleteS3Uploads(attachments);
            ra.addFlashAttribute(
                    "msg",
                    e.getMessage() == null
                            ? "첨부파일 처리에 실패했습니다."
                            : e.getMessage());
        }

        return "redirect:/info/detail?boardNo=" + boardNo;
    }

    @PostMapping("/delete")
    public String delete(
            @RequestParam(name = "boardNo") int boardNo,
            HttpSession session,
            RedirectAttributes ra) {

        if (!isAdmin(session)) {
            return deny(ra);
        }

        Board board = service.findById(boardNo);

        if (board == null) {
            ra.addFlashAttribute("msg", "게시글이 없습니다.");
            return "redirect:/info";
        }

        service.delete(boardNo);
        ra.addFlashAttribute("msg", "게시글을 삭제했습니다.");

        return "redirect:"
                + ("공지사항게시판".equals(board.getCategoryName())
                        ? "/info/notice"
                        : "/info/guide");
    }

    @PostMapping("/like")
    public String toggleLike(
            @RequestParam(name = "boardNo") int boardNo,
            HttpSession session,
            RedirectAttributes ra) {

        Member loginUser = (Member) session.getAttribute("loginUser");

        if (loginUser == null) {
            ra.addFlashAttribute("msg", "로그인 후 좋아요를 누를 수 있습니다.");
            return "redirect:/member/login";
        }

        Board board = service.findById(boardNo);

        if (board == null || !"실천가이드게시판".equals(board.getCategoryName())) {
            return "redirect:/info/guide";
        }

        int memberNo = loginUser.getMemberNo();

        if (service.liked(boardNo, memberNo)) {
            service.removeLike(boardNo, memberNo);
        } else {
            service.addLike(boardNo, memberNo);
        }

        return "redirect:/info/detail?boardNo=" + boardNo;
    }
    
    @GetMapping("/images/{imageNo}")
    public ResponseEntity<Resource> viewImage(
            @PathVariable(name = "imageNo") int imageNo) {

        BoardImage image = service.attachment(imageNo);

        if (image == null) {
            return ResponseEntity.notFound().build();
        }

        if ("s3".equals(image.getImagePath())) {
            String imageUrl = s3Service.getImageUrl(
                    "info/" + image.getImageRename());
            return ResponseEntity.status(HttpStatus.FOUND)
                    .location(URI.create(imageUrl))
                    .build();
        }

        File file = new File(image.getImagePath(), image.getImageRename());
        FileSystemResource resource = new FileSystemResource(file);

        if (!resource.exists() || !resource.isFile()) {
            return ResponseEntity.notFound().build();
        }

        String contentType =
                URLConnection.guessContentTypeFromName(image.getImageOrigin());

        if (contentType == null || !contentType.startsWith("image/")) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"" + image.getImageRename() + "\"")
                .body(resource);
    }
    @GetMapping("/files/{imageNo}")
    public ResponseEntity<Resource> download(
            @PathVariable(name = "imageNo") int imageNo) {

        BoardImage image = service.attachment(imageNo);

        if (image == null) {
            return ResponseEntity.notFound().build();
        }

        if ("s3".equals(image.getImagePath())) {
            String downloadUrl = s3Service.getDownloadUrl(
                    "info/" + image.getImageRename(),
                    image.getImageOrigin());
            return ResponseEntity.status(HttpStatus.FOUND)
                    .location(URI.create(downloadUrl))
                    .build();
        }

        FileSystemResource resource = new FileSystemResource(
                new File(image.getImagePath(), image.getImageRename()));

        if (!resource.exists()) {
            return ResponseEntity.notFound().build();
        }

        String filename = URLEncoder
                .encode(image.getImageOrigin(), StandardCharsets.UTF_8)
                .replace("+", "%20");

        String contentType = URLConnection.guessContentTypeFromName(image.getImageOrigin());
        if (contentType == null) {
            contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
        }

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename*=UTF-8''" + filename)
                .body(resource);
    }

    private void saveUploads(
            List<MultipartFile> files,
            List<BoardImage> attachments) throws IOException {

        if (files == null) {
            return;
        }

        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) {
                continue;
            }

            if (file.getSize() > MAX_FILE_SIZE) {
                throw new IOException("첨부파일은 파일당 15MB까지 가능합니다.");
            }

            String originalName = new File(
                    file.getOriginalFilename() == null
                            ? "첨부파일"
                            : file.getOriginalFilename()).getName();

            String extension = "";
            int dot = originalName.lastIndexOf('.');
            if (dot >= 0) {
                extension = originalName.substring(dot)
                        .replaceAll("[^A-Za-z0-9.]", "");
            }

            String renamed = UUID.randomUUID() + extension;
            String s3Key = "info/" + renamed;
            s3Service.uploadImage(s3Key, file);

            BoardImage image = new BoardImage();
            image.setImageOrigin(originalName);
            image.setImageRename(renamed);
            image.setImagePath("s3");
            attachments.add(image);
        }
    }

    private void deleteS3Uploads(List<BoardImage> images) {
        for (BoardImage image : images) {
            if ("s3".equals(image.getImagePath())) {
                try {
                    s3Service.deleteImage("info/" + image.getImageRename());
                } catch (RuntimeException ignored) {
                    // 한 파일 정리 실패가 나머지 정리를 막지 않도록 합니다.
                }
            }
        }
    }

    private boolean isAdmin(HttpSession session) {
        Object user = session.getAttribute("loginUser");
        return user instanceof Member member
                && "Y".equals(member.getSeparateMem());
    }

    private boolean isValidType(String type) {
        return "공지사항게시판".equals(type) || "실천가이드게시판".equals(type);
    }

    private String deny(RedirectAttributes ra) {
        ra.addFlashAttribute("msg", "관리자만 이용할 수 있습니다.");
        return "redirect:/member/login";
    }

    private String encode(String value) {
        return URLEncoder.encode(
                value == null ? "공지사항게시판" : value,
                StandardCharsets.UTF_8);
    }
}
