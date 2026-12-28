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
import semi.project.common.service.S3Service;

@Controller
@RequiredArgsConstructor
public class ProductImageController {

    private final S3Service s3Service;

    @Value("${image.upload.path:${user.home}/Documents/EcoGG-upload/}")
    private String imageUploadPath;

    @GetMapping("/product-images/{filename}")
    public ResponseEntity<byte[]> getImage(@PathVariable String filename) throws IOException {
        if (!filename.matches("[a-zA-Z0-9_-]+\\.(?i:png|jpg|jpeg|webp)")) {
            return ResponseEntity.badRequest().build();
        }

        byte[] data = s3Service.downloadBytes("product-images/" + filename);
        if (data == null) {
            Path localFile = Path.of(imageUploadPath).toAbsolutePath().normalize().resolve(filename);
            if (!Files.isRegularFile(localFile)) {
                return ResponseEntity.notFound().build();
            }
            data = Files.readAllBytes(localFile);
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
