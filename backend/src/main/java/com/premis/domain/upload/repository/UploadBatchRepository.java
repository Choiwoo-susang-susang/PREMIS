package com.premis.domain.upload.repository;

/*
 * 1229_이관용_업로드 배치 리스트 조회 기능 추가
 */

import com.premis.domain.upload.entity.UploadBatch;
import com.premis.domain.upload.entity.UploadStatus;
import com.premis.domain.upload.entity.UploadType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;

public interface UploadBatchRepository extends JpaRepository<UploadBatch, Long> {


    @Query("""
            select b from UploadBatch b
            where b.type in :allowedTypes
            and (:type is null or b.type = :type)
            and (:status is null or b.status = :status)
            order by b.createdAt desc, b.id desc
            """)
    Page<UploadBatch> search(
            @Param("allowedTypes") Collection<UploadType> allowedTypes,
            @Param("type") UploadType type,
            @Param("status")UploadStatus status,
            Pageable pageable
            );


}


