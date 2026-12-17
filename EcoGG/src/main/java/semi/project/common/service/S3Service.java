package semi.project.common.service;

import java.io.IOException;
import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import lombok.RequiredArgsConstructor;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

@Service
@RequiredArgsConstructor
public class S3Service {

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;

    @Value("${aws.s3.bucket}")
    private String bucket;
    
    public record StoredObject(byte[] data, String eTag) {}
    	
    

    // AWS에 이미지 업로드
    public void uploadImage(String key, MultipartFile image) {

        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType(image.getContentType())
                .build();

        try (InputStream inputStream = image.getInputStream()) {

            s3Client.putObject(request,
                    RequestBody.fromInputStream(
                            inputStream, image.getSize()));

        } catch (IOException e) {
            throw new RuntimeException("이미지 업로드 실패", e);
        }
    }

    // AWS에 저장된 이미지 삭제
    public void deleteImage(String key) {

        DeleteObjectRequest request = DeleteObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .build();

        s3Client.deleteObject(request);
    }

    // 이미지 조회 임시 주소 생성
    public String getImageUrl(String key) {

        GetObjectRequest request = GetObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .build();

        GetObjectPresignRequest presignRequest =
                GetObjectPresignRequest.builder()
                .signatureDuration(Duration.ofMinutes(30))
                .getObjectRequest(request)
                .build();

        return s3Presigner.presignGetObject(presignRequest)
                .url().toString();
    }
    
    // 첨부파일 다운로드용 임시 주소 생성
    public String getDownloadUrl(String key, String originalFilename) {
        String encodedFilename = URLEncoder
                .encode(originalFilename, StandardCharsets.UTF_8)
                .replace("+", "%20");

        GetObjectRequest request = GetObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .responseContentDisposition(
                        "attachment; filename*=UTF-8''" + encodedFilename)		
                .build();

        GetObjectPresignRequest presignRequest =
                GetObjectPresignRequest.builder()
                        .signatureDuration(Duration.ofMinutes(30))
                        .getObjectRequest(request)
                        .build();

        return s3Presigner.presignGetObject(presignRequest)
                .url()
                .toString();
    }

    // 비공개 문의 JSON을 S3에 저장
    public void uploadBytes(String key, byte[] data, String contentType) {
        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType(contentType)
                .build();

        s3Client.putObject(request, RequestBody.fromBytes(data));
    }

    // 비공개 문의 JSON을 S3에서 조회
    public byte[] downloadBytes(String key) {
        try {
            return s3Client.getObjectAsBytes(
                    GetObjectRequest.builder()
                            .bucket(bucket)
                            .key(key)
                            .build())
                    .asByteArray();
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                return null;
            }
            throw e;
        }
    }

    // 지정한 S3 경로 아래 객체 목록 조회
    public List<String> listKeys(String prefix) {
        List<String> keys = new ArrayList<>();

        ListObjectsV2Request request = ListObjectsV2Request.builder()
                .bucket(bucket)
                .prefix(prefix)
                .build();

        s3Client.listObjectsV2Paginator(request)
                .contents()
                .forEach(object -> keys.add(object.key()));

        return keys;
    }
    
    // 동일한 Key가 존재하지 않는 경우에만 파일 저장
    public boolean uploadBytesIfAbsent(
            String key, byte[] data, String contentType) {

        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType(contentType)
                .ifNoneMatch("*")
                .build();

        try {

            s3Client.putObject(request,
                    RequestBody.fromBytes(data));

            return true;

        } catch (S3Exception e) {

            // 동일한 Key의 파일이 이미 존재하는 경우
            if (e.statusCode() == 412) {

                return false;
            }

            throw e;
        }
    }
    
    // S3 파일 데이터 및 ETag 조회
    public StoredObject downloadBytesWithETag(String key) {
    	
    	try {
    		ResponseBytes<GetObjectResponse> response = s3Client.getObjectAsBytes(GetObjectRequest
    														   .builder()
    														   .bucket(bucket)
    														   .key(key)
    														   .build());
    	
    		return new StoredObject(response.asByteArray(), response.response().eTag());
    		
    	} catch(S3Exception e) {
    		
    		// 파일이 존재하지 않는 경우
    		if(e.statusCode() == 404) {
    			return null;
    		}
    		
    		throw e;
    	}
    }
    
    // 기존 ETag가 일치하는 경우에만 파일 갱신
    public boolean uploadBytesIfMatch(
            String key,
            byte[] data,
            String contentType,
            String eTag) {

        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType(contentType)
                .ifMatch(eTag)
                .build();
    	
    try {
    	
    	s3Client.putObject(request, RequestBody.fromBytes(data));
    	
    	return true;
    } catch(S3Exception e) {
    	
    	// 다른 요청으로 파일이 변경되거나 충돌한 경우
    	if(e.statusCode() == 412 || e.statusCode() == 409) {
    		
    		return false;
    	}
    	
    	throw e;
    }
    }
}

