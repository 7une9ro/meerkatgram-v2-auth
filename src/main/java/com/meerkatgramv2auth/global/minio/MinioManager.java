package com.meerkatgramv2auth.global.minio;

import com.meerkatgramv2auth.global.error.custom.business.FileManagedException;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class MinioManager {

    private final MinioConfig minioConfig;
    private final MinioClient minioClient;

    /**
     * 파일 확장자 추출 및 파일 증명
     * @param file
     * @return 확장자(소문자)
     */
    public String extractExtension(MultipartFile file) {
        // 파일 존재 체크
        if (file == null || file.isEmpty())
            throw new FileManagedException("파일 업로드 실패: 파일 없음");

        // 파일 확장자 검증
        String fileName = file.getOriginalFilename();
        if (fileName == null || !fileName.contains("."))
            throw new FileManagedException("파일 업로드 실패: 파일명 이상");

        String fileExtension = fileName.substring(fileName.lastIndexOf(".") + 1).toLowerCase();

        // 허용 확장자 검증
        if (!minioConfig.allowImageExtensions().contains("image/" + fileExtension))
            throw new FileManagedException("파일 업로드 실패: 허용하지 않는 확정자");

        return fileExtension;
    }

    /**
     * 랜덤 파일명 생성 (확장자 없음)
     * @return `yyyyMMdd_파일명` 형식
     */
    public String generateFileName() {
        DateTimeFormatter dateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd");
        LocalDate now = LocalDate.now();

        return now.format(dateTimeFormatter) + "_" + UUID.randomUUID();

    }

    public String generateObjectKey(MultipartFile file) {
        Path path = Path.of(
                minioConfig.minioProfilePath(),
                this.generateFileName() + "." + this.extractExtension(file)
        ).normalize();

        return path.toString().replace(File.separator, "/");
    }

    public void uploadFile(String objectKey, MultipartFile file) {
        try (InputStream inputStream = file.getInputStream()) {
            minioClient
                .putObject(
                PutObjectArgs.builder()
                        // 파일이 저장될 MinIO의 버킷명
                        .bucket(minioConfig.minioBucket())
                        // 버킷 내부에서 관리될 전체 저장 경로
                        .object(objectKey)
                        // 업로드할 파일의 InputStream, 업로드할 파일의 크기, 업로드 시 패킷 크기(-1: MinIO SDK가 적절하게 조절해서 전송함)
                        .stream(inputStream, file.getSize(), -1)
                        .contentType(file.getContentType())
                        .build()
                );
        } catch (Exception e) {
            throw new FileManagedException("파일 업로드 실패: MinIO 업로드 실패, " + objectKey + " " + e.getMessage());
        }
    }

    public String createMinioObjectUri(String objectKey) {
        Path path = Path.of(minioConfig.minioBucket(), objectKey);

        return String.format(
                "%s/%s",
                minioConfig.minioEndpoint(),
                path.toString().replace(File.separator, "/")
        );
    }
}
