package semi.project.info.model.service;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.Map;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import semi.project.common.service.S3Service;
import semi.project.info.model.vo.PrivateInquiry;
import semi.project.info.model.vo.PrivateInquiryMessage;
import semi.project.info.model.vo.PrivateInquiryAttachment;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class PrivateInquiryService {

    private static final String PREFIX = "private-inquiries/";

    private final ObjectMapper objectMapper;
    private final S3Service s3Service;

    /**
     * 일반 문의 등록 및 기존 호출 방식 유지
     * 문의 유형을 GENERAL로 지정하여 문의 생성 메서드 호출
     */
    public synchronized PrivateInquiry create(
            int memberNo,
            String nickname,
            String title,
            String content) throws IOException {
    	
        return create(memberNo, nickname, title, content, "GENERAL");
    }
    
    /** 문의 유형에 따른 1:1 문의 생성 및 저장
     * @param memberNo 문의 작성자의 회원 번호
     * @param nickname 문의 작성자의 닉네임
     * @param title 문의 제목
     * @param content 문의 내용
     * @param inquiryType 문의 유형 (GENERAL, SUSPENDED)
     * @return 생성된 문의 객체
     * @throws IOException 문의 저장 중 입출력 오류 발생 시
     */
    public synchronized PrivateInquiry create(int memberNo, String nickname, String title, String content, String inquiryType) throws IOException {

        LocalDateTime now = LocalDateTime.now();

        PrivateInquiry inquiry = new PrivateInquiry();
        inquiry.setInquiryId(UUID.randomUUID().toString());
        inquiry.setMemberNo(memberNo);
        inquiry.setMemberNickname(nickname);
        inquiry.setTitle(title.trim());
        inquiry.setStatus("답변대기");
        inquiry.setInquiryType(inquiryType);
        inquiry.setCreatedAt(now);
        inquiry.setUpdatedAt(now);
        inquiry.getMessages().add(
                newMessage(memberNo, nickname, false, content, now));

        save(inquiry);
        return inquiry;
    }

    public synchronized PrivateInquiry findById(String inquiryId)
            throws IOException {

        byte[] data = s3Service.downloadBytes(keyFor(inquiryId));
        if (data == null) {
            return null;
        }

        return objectMapper.readValue(data, PrivateInquiry.class);
    }

    public synchronized void setInitialAttachments(String inquiryId, List<PrivateInquiryAttachment> attachments) throws IOException {
        PrivateInquiry inquiry = findById(inquiryId);
        if (inquiry == null || inquiry.getMessages().isEmpty()) return;
        inquiry.getMessages().get(0).setAttachments(attachments);
        save(inquiry);
    }

    public synchronized void delete(String inquiryId) throws IOException {
        PrivateInquiry inquiry = findById(inquiryId);
        if (inquiry == null) return;
        for (PrivateInquiryMessage message : inquiry.getMessages()) {
            if (message.getAttachments() == null) continue;
            for (PrivateInquiryAttachment attachment : message.getAttachments()) {
                if (attachment.getS3Key() != null && attachment.getS3Key().startsWith(PREFIX + "attachments/")) {
                    s3Service.deleteImage(attachment.getS3Key());
                }
            }
        }
        s3Service.deleteImage(keyFor(inquiryId));
    }

    public synchronized List<PrivateInquiry> findForMember(int memberNo)
            throws IOException {

        List<PrivateInquiry> result = new ArrayList<>();

        for (PrivateInquiry inquiry : findAll()) {
            if (inquiry.getMemberNo() == memberNo) {
                result.add(inquiry);
            }
        }

        return result;
    }

    public synchronized List<PrivateInquiry> findAll() throws IOException {
        List<PrivateInquiry> result = new ArrayList<>();

        for (String key : s3Service.listKeys(PREFIX)) {
            if (!key.endsWith(".json")) {
                continue;
            }

            byte[] data = s3Service.downloadBytes(key);
            if (data != null) {
                result.add(objectMapper.readValue(data, PrivateInquiry.class));
            }
        }

        result.sort(
                Comparator.comparing(PrivateInquiry::getUpdatedAt).reversed());

        return result;
    }

    public synchronized void addMessage(
            String inquiryId,
            int senderMemberNo,
            String senderNickname,
            boolean admin,
            String content) throws IOException {
        addMessage(inquiryId, senderMemberNo, senderNickname, admin, content, new ArrayList<>());
    }

    public synchronized void addMessage(
            String inquiryId,
            int senderMemberNo,
            String senderNickname,
            boolean admin,
            String content,
            List<PrivateInquiryAttachment> attachments) throws IOException {

        PrivateInquiry inquiry = findById(inquiryId);

        if (inquiry == null) {
            throw new IllegalArgumentException("문의 내용을 찾을 수 없습니다.");
        }

        LocalDateTime now = LocalDateTime.now();
        PrivateInquiryMessage message = newMessage(senderMemberNo, senderNickname, admin, content, now);
        message.setAttachments(attachments);
        inquiry.getMessages().add(message);
        inquiry.setUpdatedAt(now);
        inquiry.setStatus(admin ? "답변완료" : "답변대기");

        save(inquiry);
    }

    private PrivateInquiryMessage newMessage(
            int senderMemberNo,
            String senderNickname,
            boolean admin,
            String content,
            LocalDateTime createdAt) {

        PrivateInquiryMessage message = new PrivateInquiryMessage();
        message.setSenderMemberNo(senderMemberNo);
        message.setSenderNickname(senderNickname);
        message.setAdmin(admin);
        message.setContent(content.trim());
        message.setCreatedAt(createdAt);
        return message;
    }

    private void save(PrivateInquiry inquiry) throws IOException {
        s3Service.uploadBytes(
                keyFor(inquiry.getInquiryId()),
                objectMapper.writeValueAsBytes(inquiry),
                "application/json");
    }

    private String keyFor(String inquiryId) {
        UUID uuid = UUID.fromString(inquiryId);

        if (!uuid.toString().equalsIgnoreCase(inquiryId)) {
            throw new IllegalArgumentException("잘못된 문의 번호입니다.");
        }

        return PREFIX + uuid + ".json";
    }
}
