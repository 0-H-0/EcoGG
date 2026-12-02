package semi.project.info.controller;

import java.io.IOException;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import semi.project.info.model.service.PrivateInquiryService;
import semi.project.info.model.vo.PrivateInquiry;
import semi.project.member.model.vo.Member;

@Controller
@RequiredArgsConstructor
@RequestMapping("/info/inquiry")
public class PrivateInquiryController {

    private final PrivateInquiryService inquiryService;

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

        PrivateInquiry inquiry = inquiryService.create(
                user.getMemberNo(),
                user.getMemberNickName(),
                title,
                content);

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
        model.addAttribute("admin", isAdmin(user));
        model.addAttribute(
                "returnPath",
                isAdmin(user) ? "/info/inquiry/admin" : "/info/inquiry/my");

        return "views/info/inquiry-detail";
    }

    @PostMapping("/{inquiryId}/message")
    public String addMessage(
    		@PathVariable(name = "inquiryId") String inquiryId,
    		@RequestParam(name = "content") String content,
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
                content);

        return "redirect:/info/inquiry/" + inquiryId;
    }

    private Member loginUser(HttpSession session) {
        Object user = session.getAttribute("loginUser");
        return user instanceof Member member ? member : null;
    }

    private boolean isAdmin(Member user) {
        return user != null && "Y".equals(user.getSeparateMem());
    }
}