package com.premis.global.storage;

/*
 * 1224_김주형_서버 폴더에 파일을 저장하는 기능 생성
 */

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;

// S3 연결 전까지 쓰는 저장소
@Component
public class LocalFileStorage implements FileStorage {

    private static final Logger log = LoggerFactory.getLogger(LocalFileStorage.class);

    private final Path root;

    public LocalFileStorage(@Value("${premis.storage.root}") String root) {
        this.root = Path.of(root).toAbsolutePath().normalize();
    }

    // 파일 이름이 겹치거나 추측되지 않도록 새 이름을 붙인다
    @Override
    public String save(String folder, String extension, byte[] content) {
        String path = folder + "/" + UUID.randomUUID() + "." + extension;
        Path target = resolve(path);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, content);
        } catch (IOException e) {
            throw new UncheckedIOException("파일을 저장하지 못했습니다.", e);
        }
        return path;
    }

    @Override
    public Optional<Resource> load(String path) {
        Path target = resolve(path);
        return Files.isRegularFile(target) ? Optional.of(new FileSystemResource(target)) : Optional.empty();
    }

    // 지우지 못해도 이미 끝난 저장에는 영향이 없으므로 기록만 남긴다
    @Override
    public void delete(String path) {
        try {
            Files.deleteIfExists(resolve(path));
        } catch (IOException e) {
            log.warn("파일을 지우지 못했습니다. path={}", path, e);
        }
    }

    // 저장 폴더 밖의 파일은 다루지 않는다
    private Path resolve(String path) {
        Path target = root.resolve(path).normalize();
        if (!target.startsWith(root)) {
            throw new IllegalArgumentException("저장 폴더 밖의 경로입니다.");
        }
        return target;
    }
}
