package com.premis.global.storage;

/*
 * 1224_김주형_계약서 스캔본 파일 형식 생성
 */

import org.springframework.http.MediaType;

import java.util.Arrays;
import java.util.Optional;

public enum ScanFileType {
    PDF("pdf", MediaType.APPLICATION_PDF, 0x25, 0x50, 0x44, 0x46, 0x2D),
    JPG("jpg", MediaType.IMAGE_JPEG, 0xFF, 0xD8, 0xFF),
    PNG("png", MediaType.IMAGE_PNG, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A);

    private final String extension;
    private final MediaType mediaType;
    private final int[] signature;

    ScanFileType(String extension, MediaType mediaType, int... signature) {
        this.extension = extension;
        this.mediaType = mediaType;
        this.signature = signature;
    }

    // 파일 이름은 바꿀 수 있으므로 파일 맨 앞의 고유한 값으로 형식을 확인한다
    public static Optional<ScanFileType> detect(byte[] content) {
        return Arrays.stream(values()).filter(type -> type.matches(content)).findFirst();
    }

    public static ScanFileType fromPath(String path) {
        return Arrays.stream(values()).filter(type -> path.endsWith("." + type.extension)).findFirst()
                .orElseThrow(() -> new IllegalStateException("알 수 없는 파일 형식입니다."));
    }

    public String getExtension() {
        return extension;
    }

    public MediaType getMediaType() {
        return mediaType;
    }

    private boolean matches(byte[] content) {
        if (content.length < signature.length) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if ((content[i] & 0xFF) != signature[i]) {
                return false;
            }
        }
        return true;
    }
}
