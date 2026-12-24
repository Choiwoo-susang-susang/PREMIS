package com.premis.domain.noi.entity;

import com.premis.global.common.BaseEntity;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;

import java.time.LocalDate;
import java.time.OffsetDateTime;

@Getter
@Entity
@Table(name = "month_close", schema = "app")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MonthClose extends BaseEntity {

    @Id
    private LocalDate month;

    @Enumerated(EnumType.STRING)
    @ColumnDefault("'OPEN'")
    @Column(name = "status", nullable = false, length = 10)
    private MonthCloseStatus status = MonthCloseStatus.OPEN;

    @Column(name = "batch_run_id")
    private Long batchRunId;

    @Column(name = "closed_by")
    private Long closedBy;

    @Column(name = "closed_at")
    private OffsetDateTime closedAt;

    // 월마감을 확정하고 확정자와 확정일시를 기록한다.
    public void confirm(Long userId) {
        if (this.status ==MonthCloseStatus.LOCKED){
            throw new BusinessException(ErrorCode.MONTH_ALREADY_LOCKED);
        }
        this.status = MonthCloseStatus.LOCKED;
        this.closedBy = userId;
        this.closedAt = OffsetDateTime.now();
    }

    // 확정된 월마감을 취소하고 확정자와 확정일시를 지운다.
    public void cancel() {
        if (this.status !=MonthCloseStatus.LOCKED){
            throw new BusinessException(ErrorCode.MONTH_NOT_LOCKED);
        }
        this.status = MonthCloseStatus.OPEN;
        this.closedBy = null;
        this.closedAt = null;
    }
}
