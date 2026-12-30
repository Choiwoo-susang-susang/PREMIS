package com.premis.domain.upload.service;

/*
 * 1229_이관용_사용자의 따른 파일조회 및 업로드 제어 구현
 */

import com.premis.domain.upload.dto.UploadBatchResponse;
import com.premis.domain.upload.dto.UploadErrorResponse;
import com.premis.domain.upload.entity.UploadBatch;
import com.premis.domain.upload.entity.UploadStatus;
import com.premis.domain.upload.entity.UploadType;
import com.premis.domain.upload.repository.UploadBatchRepository;
import com.premis.domain.upload.repository.UploadErrorRepository;
import com.premis.global.common.PageResponse;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import com.premis.global.security.KeycloakRoleConverter;
import com.premis.global.security.Role;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class UploadService {

    private static final int PAGE_SIZE = 20;

    private final UploadBatchRepository batchRepository;
    private final UploadErrorRepository errorRepository;

    public UploadService(UploadBatchRepository batchRepository, UploadErrorRepository errorRepository) {
        this.batchRepository = batchRepository;
        this.errorRepository = errorRepository;
    }

    public PageResponse<UploadBatchResponse> getUploads(
            Jwt jwt, UploadType type, UploadStatus status, int page) {
        EnumSet<UploadType> allowed = allowedTypes(jwt);

        if(type != null && !allowed.contains(type)) {
            throw new AccessDeniedException("조회할 수 없는 파일 종류 입니다.");
        }
        if (page < 0){
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }

        return PageResponse.of(batchRepository.search(
                allowed, type, status, PageRequest.of(page, PAGE_SIZE))
                .map(UploadBatchResponse::from));

    }

    public List<UploadErrorResponse> getErrors(Jwt jwt, Long uploadId) {
        EnumSet<UploadType> allowed = allowedTypes(jwt);
        UploadBatch batch = batchRepository.findById(uploadId).orElseThrow(()-> new BusinessException(ErrorCode.UPLOAD_NOT_FOUND));

        if(!allowed.contains(batch.getType())) {
            throw new AccessDeniedException("조회할 수 없는 파일 종류입니다.");
        }

        return errorRepository.findByBatchIdOrderByIdAsc(uploadId).stream()
                .map(UploadErrorResponse::from)
                .toList();
    }

    private EnumSet<UploadType> allowedTypes(Jwt jwt) {
        List<String> roles = KeycloakRoleConverter.businessRoles(jwt);
        if(roles.size() !=1) {
            throw new AccessDeniedException("사용자 역할을 확인할 수 없습니다.");
        }

        EnumSet<UploadType> types = EnumSet.allOf(UploadType.class);
        if(roles.contains(Role.ADMIN.name())) {
            types.removeIf(type -> !type.isMigration());
        }
        return types;
    }
}
