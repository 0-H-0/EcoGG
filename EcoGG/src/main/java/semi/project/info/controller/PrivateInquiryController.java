package semi.project.info.controller;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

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
import semi.project.info.model.service.PrivateInquiryService;
import semi.project.info.model.vo.PrivateInquiry;
import semi.project.info.model.vo.PrivateInquiryAttachment;
import semi.project.member.model.vo.Member;

@Controller
@RequiredArgsConstructor
@RequestMapping("/info/inquiry")
public class PrivateInquiryController {

    private final PrivateInquiryService inquiryService;
    private final S3Service s3Service;

    @GetMapping("/write")
    public String writeForm(HttpSession session, RedirectAttributes ra) {
        if (loginUser(session) == null) {
            ra.addFlashAttribute("msg", "로그인 후 1:1 문의를 작성할 수 있습니다.");
            return "redirect:/member/login";
        }

        return "views/info/inquiry-write";
    }

    @PostMapping("/write")
    public String write(
    		@RequestParam(name = "title") String title,
    		@RequestParam(name = "content") String content,
            @RequestParam(name = "attachments", required = false) List<MultipartFile> files,
            HttpSession session,
            RedirectAttributes ra) throws IOException {

        Member user = loginUser(session);

        if (user == null) {
            ra.addFlashAttribute("msg", "로그인 후 문의를 작성해 주세요.");
            return "redirect:/member/login";
        }

        if (title == null || title.isBlank()
                || content == null || content.isBlank()) {
            ra.addFlashAttribute("msg", "제목과 문의 내용을 입력해 주세요.");
            return "redirect:/info/inquiry/write";
        }

        if (title.length() > 150 || content.length() > 5000) {
            ra.addFlashAttribute(
                    "msg",
                    "제목은 150자, 문의 내용은 5,000자 이내로 작성해 주세요.");
            return "redirect:/info/inquiry/write";
        }

        List<PrivateInquiryAttachment> attachments = uploadAttachments(files);
        PrivateInquiry inquiry = inquiryService.create(
                user.getMemberNo(),
                user.getMemberNickName(),
                title,
                content);

        inquiryService.setInitialAttachments(inquiry.getInquiryId(), attachments);

        return "redirect:/info/inquiry/" + inquiry.getInquiryId();
    }

    @GetMapping("/my")
    public String myInquiries(
            HttpSession session,
            Model model,
            RedirectAttributes ra) throws IOException {

        Member user = loginUser(session);

        if (user == null) {
            ra.addFlashAttribute("msg", "로그인 후 내 문의를 확인할 수 있습니다.");
            return "redirect:/member/login";
        }

        model.addAttribute(
                "inquiries",
                inquiryService.findForMember(user.getMemberNo()));
        model.addAttribute("admin", isAdmin(user));

        return "views/info/inquiry-list";
    }

    @GetMapping("/admin")
    public String adminInquiries(
            HttpSession session,
            Model model,
            RedirectAttributes ra) throws IOException {

        Member user = loginUser(session);

        if (!isAdmin(user)) {
            ra.addFlashAttribute("msg", "관리자만 확인할 수 있습니다.");
            return "redirect:/info/inquiry";
        }

        model.addAttribute("inquiries", inquiryService.findAll());
        model.addAttribute("admin", true);

        return "views/info/inquiry-list";
    }

    @GetMapping("/{inquiryId}")
    public String detail(
    		@PathVariable(name = "inquiryId") String inquiryId,
            HttpSession session,
            Model model,
            RedirectAttributes ra) throws IOException {

        Member user = loginUser(session);

        if (user == null) {
            ra.addFlashAttribute("msg", "로그인 후 문의를 확인할 수 있습니다.");
            return "redirect:/member/login";
        }

        PrivateInquiry inquiry = inquiryService.findById(inquiryId);

        if (inquiry == null
                || (!isAdmin(user)
                    && inquiry.getMemberNo() != user.getMemberNo())) {
            ra.addFlashAttribute("msg", "문의 내용을 확인할 수 없습니다.");
            return isAdmin(user)
                    ? "redirect:/info/inquiry/admin"
                    : "redirect:/info/inquiry/my";
        }

        model.addAttribute("inquiry", inquiry);
        for (var message : inquiry.getMessages()) {
            for (PrivateInquiryAttachment attachment : message.getAttachments()) {
                attachment.setDownloadUrl(s3Service.getDownloadUrl(attachment.getS3Key(), attachment.getOriginalName()));
                if (attachment.getContentType() != null && attachment.getContentType().startsWith("image/")) {
                    attachment.setPreviewUrl(s3Service.getImageUrl(attachment.getS3Key()));
                }
            }
        }
        model.addAttribute("admin", isAdmin(user));
        model.addAttribute(
                "returnPath",
                isAdmin(user) ? "/info/inquiry/admin" : "/info/inquiry/my");

        return "views/info/inquiry-detail";
    }

    @PostMapping("/{inquiryId}/delete")
    public String deleteInquiry(@PathVariable(name = "inquiryId") String inquiryId,
            HttpSession session, RedirectAttributes ra) throws IOException {
        Member user = loginUser(session);
        if (user == null) {
            ra.addFlashAttribute("msg", "로그인 후 문의를 삭제할 수 있습니다.");
            return "redirect:/member/login";
        }
        PrivateInquiry inquiry = inquiryService.findById(inquiryId);
        if (inquiry == null || (!isAdmin(user) && inquiry.getMemberNo() != user.getMemberNo())) {
            ra.addFlashAttribute("msg", "삭제 권한이 없거나 문의를 찾을 수 없습니다.");
            return isAdmin(user) ? "redirect:/info/inquiry/admin" : "redirect:/info/inquiry/my";
        }
        inquiryService.delete(inquiryId);
        ra.addFlashAttribute("msg", "문의를 삭제했습니다.");
        return isAdmin(user) ? "redirect:/info/inquiry/admin" : "redirect:/info/inquiry/my";
    }

    @PostMapping("/{inquiryId}/message")
    public String addMessage(
    		@PathVariable(name = "inquiryId") String inquiryId,
    		@RequestParam(name = "content") String content,
            @RequestParam(name = "attachments", required = false) List<MultipartFile> files,
            HttpSession session,
            RedirectAttributes ra) throws IOException {

        Member user = loginUser(session);

        if (user == null) {
            ra.addFlashAttribute("msg", "로그인 후 답변을 작성해 주세요.");
            return "redirect:/member/login";
        }

        PrivateInquiry inquiry = inquiryService.findById(inquiryId);

        if (inquiry == null
                || (!isAdmin(user)
                    && inquiry.getMemberNo() != user.getMemberNo())) {
            ra.addFlashAttribute("msg", "문의 내용을 확인할 수 없습니다.");
            return "redirect:/info/inquiry/my";
        }

        if (content == null || content.isBlank() || content.length() > 5000) {
            ra.addFlashAttribute(
                    "msg",
                    "메시지를 입력해 주세요. 최대 5,000자까지 작성할 수 있습니다.");
            return "redirect:/info/inquiry/" + inquiryId;
        }

        inquiryService.addMessage(
                inquiryId,
                user.getMemberNo(),
                user.getMemberNickName(),
                isAdmin(user),
                content,
                uploadAttachments(files));

        return "redirect:/info/inquiry/" + inquiryId;
    }

    private List<PrivateInquiryAttachment> uploadAttachments(List<MultipartFile> files) throws IOException {
        List<PrivateInquiryAttachment> result = new ArrayList<>();
        if (files == null) return result;
        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) continue;
            if (file.getSize() > 10L * 1024 * 1024) throw new IllegalArgumentException("파일은 개당 10MB 이하만 첨부할 수 있습니다.");
            String original = file.getOriginalFilename() == null ? "attachment" : file.getOriginalFilename();
            String key = "private-inquiries/attachments/" + UUID.randomUUID();
            s3Service.uploadBytes(key, file.getBytes(), file.getContentType() == null ? "application/octet-stream" : file.getContentType());
            PrivateInquiryAttachment attachment = new PrivateInquiryAttachment();
            attachment.setOriginalName(original);
            attachment.setS3Key(key);
            attachment.setContentType(file.getContentType());
            attachment.setSize(file.getSize());
            attachment.setDownloadUrl(s3Service.getDownloadUrl(key, original));
            result.add(attachment);
        }
        return result;
    }

    private Member loginUser(HttpSession session) {
        Object user = session.getAttribute("loginUser");
        return user instanceof Member member ? member : null;
    }

    private boolean isAdmin(Member user) {
        return user != null && "Y".equals(user.getSeparateMem());
    }
}
