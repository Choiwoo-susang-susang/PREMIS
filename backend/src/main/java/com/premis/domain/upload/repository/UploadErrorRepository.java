package com.premis.domain.upload.repository;

import com.premis.domain.upload.entity.UploadError;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UploadErrorRepository extends JpaRepository<UploadError, Long> {

    List<UploadError> findByBatchIdOrderByIdAsc(Long batchId);

}
