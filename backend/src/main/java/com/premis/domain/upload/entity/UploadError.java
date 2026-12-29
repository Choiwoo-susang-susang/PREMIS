package com.premis.domain.upload.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import java.time.Instant;

@Getter
@Entity
@Table(schema = "app")
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UploadError {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "upload_id",nullable = false, updatable = false)
    private UploadBatch batch;

    @Column(name = "sheet_name", length = 100, updatable = false)
    private String sheetName;

    @Column(name = "row_no", nullable = false, updatable = false)
    private int rowNo;

    @Column(nullable = false, updatable = false, columnDefinition = "text")
    private String message;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public UploadError(UploadBatch batch, String sheetName, int rowNo, String message) {
        this.batch = batch;
        this.sheetName = sheetName;
        this.rowNo = rowNo;
        this.message = message;
    }
}

