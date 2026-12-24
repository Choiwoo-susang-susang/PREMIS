package com.premis.global.storage;

/*
 * 1224_김주형_파일 저장소 공통 기능 생성
 */

import org.springframework.core.io.Resource;

import java.util.Optional;

// 파일을 어디에 두는지는 구현 클래스가 정한다. S3로 바꿀 때는 구현 클래스만 추가한다
public interface FileStorage {

    // 저장한 경로를 돌려준다. DB에는 이 경로만 기록한다
    String save(String folder, String extension, byte[] content);

    Optional<Resource> load(String path);

    void delete(String path);
}
