package com.premis.domain.upload.entity;

/*
 * 1228_이관용_엑셀 배치 엔티티 클래스 생성
 */

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Entity
@Table(schema = "app")
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UploadBatch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false,length = 20)
    private UploadType type;

    @Column(nullable = false, updatable = false)
    private String fileName;
    @Column(nullable = false, updatable = false, length = 64)
    private String fileHash;
    @Column(nullable = false)
    private int totalRows;
    @Column(precision = 15, scale =0)
    private BigDecimal totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UploadStatus status = UploadStatus.VALIDATING;

    @Column(nullable = false,updatable = false)
    private Long uploadedBy;

    @CreatedDate
    @Column(nullable = false,updatable = false)
    private Instant createdAt;

    public UploadBatch(UploadType type, String fileName, String fileHash, Long uploadedBy) {
        this.type = type;
        this.fileName = fileName;
        this.fileHash = fileHash;
        this.uploadedBy = uploadedBy;
    }

    public void finishValidation(int totalRows, BigDecimal totalAmount, boolean hasError) {
        if (status != UploadStatus.VALIDATING) {
            throw new IllegalStateException("이미 검증이 끝난 업로드입니다.");
        }
        this.totalRows = totalRows;
        this.totalAmount = totalAmount;

        this.status = hasError ? UploadStatus.FAILED : UploadStatus.DONE;
    }

}
