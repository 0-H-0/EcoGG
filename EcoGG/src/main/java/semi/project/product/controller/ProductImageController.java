package semi.project.product.controller;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import semi.project.common.service.S3Service;
import software.amazon.awssdk.core.exception.SdkException;

@Slf4j
@Controller
@RequiredArgsConstructor
public class ProductImageController {

    private final S3Service s3Service;

    @Value("${image.upload.path:${user.home}/Documents/EcoGG-upload/}")
    private String imageUploadPath;

    @GetMapping("/product-images/{filename}")
    public ResponseEntity<byte[]> getImage(@PathVariable("filename") String filename) throws IOException {
        if (!filename.matches("[a-zA-Z0-9_-]+\\.(?i:png|jpg|jpeg|webp)")) {
            return ResponseEntity.badRequest().build();
        }

        Path localFile = Path.of(imageUploadPath).toAbsolutePath().normalize().resolve(filename);
        byte[] data;
        if (Files.isRegularFile(localFile)) {
            data = Files.readAllBytes(localFile);
        } else {
            try {
                data = s3Service.downloadBytes("product-images/" + filename);
            } catch (SdkException e) {
                log.error("제품 이미지 S3 조회 실패: {}", filename, e);
                return ResponseEntity.status(503).build();
            }
            if (data == null) {
                return ResponseEntity.notFound().build();
            }
        }

        String extension = filename.substring(filename.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        String contentType = switch (extension) {
            case "png" -> "image/png";
            case "webp" -> "image/webp";
            default -> "image/jpeg";
        };
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(contentType)).body(data);
    }
}
