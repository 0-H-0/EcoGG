package semi.project.info.model.service;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import semi.project.info.model.vo.PrivateInquiry;
import semi.project.info.model.vo.PrivateInquiryMessage;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class PrivateInquiryService {

    private final ObjectMapper objectMapper;

    @Value("${inquiry.storage.path}")
    private String storagePath;

    public synchronized PrivateInquiry create(
            int memberNo,
            String nickname,
            String title,
            String content) throws IOException {

        LocalDateTime now = LocalDateTime.now();

        PrivateInquiry inquiry = new PrivateInquiry();
        inquiry.setInquiryId(UUID.randomUUID().toString());
        inquiry.setMemberNo(memberNo);
        inquiry.setMemberNickname(nickname);
        inquiry.setTitle(title.trim());
        inquiry.setStatus("답변대기");
        inquiry.setCreatedAt(now);
        inquiry.setUpdatedAt(now);
        inquiry.getMessages().add(
                newMessage(memberNo, nickname, false, content, now));

        save(inquiry);
        return inquiry;
    }

    public synchronized PrivateInquiry findById(String inquiryId)
            throws IOException {

        Path file = fileFor(inquiryId);

        if (!Files.exists(file)) {
            return null;
        }

        return objectMapper.readValue(file.toFile(), PrivateInquiry.class);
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
        Path directory = inquiryDirectory();
        List<PrivateInquiry> result = new ArrayList<>();

        if (!Files.exists(directory)) {
            return result;
        }

        try (Stream<Path> files = Files.list(directory)) {
            for (Path file : files.filter(path ->
                    path.getFileName().toString().endsWith(".json")).toList()) {
                result.add(
                        objectMapper.readValue(file.toFile(), PrivateInquiry.class));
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

        PrivateInquiry inquiry = findById(inquiryId);

        if (inquiry == null) {
            throw new IllegalArgumentException("문의 내용을 찾을 수 없습니다.");
        }

        LocalDateTime now = LocalDateTime.now();
        inquiry.getMessages().add(
                newMessage(senderMemberNo, senderNickname, admin, content, now));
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
        Path directory = inquiryDirectory();
        Files.createDirectories(directory);

        Path target = fileFor(inquiry.getInquiryId());
        Path temporary = Files.createTempFile(directory, "inquiry-", ".tmp");

        try {
            objectMapper.writeValue(temporary.toFile(), inquiry);

            try {
                Files.move(
                        temporary,
                        target,
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(
                        temporary,
                        target,
                        StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private Path inquiryDirectory() {
        return Paths.get(storagePath).toAbsolutePath().normalize();
    }

    private Path fileFor(String inquiryId) {
        UUID uuid = UUID.fromString(inquiryId);

        if (!uuid.toString().equalsIgnoreCase(inquiryId)) {
            throw new IllegalArgumentException("잘못된 문의 번호입니다.");
        }

        return inquiryDirectory().resolve(uuid + ".json").normalize();
    }
}