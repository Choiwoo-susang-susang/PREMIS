package com.premis.domain.noi.entity;
/*
 1223_김암_월별 마감 상태와 확정자를 저장하고 마감을 확정·취소하는 엔티티 구현
 1229_김암_월마감 배치가 끝난 월을 검토 중으로 바꾸고 배치 실행을 연결하는 메서드 추가
 */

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

// 월별 마감 상태와 확정자, 확정일시를 저장하는 엔티티다.
@Getter
@Entity
@Table(name = "month_close", schema = "app")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MonthClose extends BaseEntity {

    // 마감 대상 월. 매월 1일로 저장하며 한 달에 한 행만 둔다.
    @Id
    private LocalDate month;

    @Enumerated(EnumType.STRING)
    @ColumnDefault("'OPEN'")
    @Column(name = "status", nullable = false, length = 10)
    private MonthCloseStatus status = MonthCloseStatus.OPEN;

    // 마감에 연결할 배치 실행 ID
    @Column(name = "batch_run_id")
    private Long batchRunId;

    // 마감을 확정한 사용자 ID. 확정 전이거나 취소하면 null이다.
    @Column(name = "closed_by")
    private Long closedBy;

    // 마감 확정일시. 확정 전이거나 취소하면 null이다.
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
        this.status = MonthCloseStatus.REVIEW;
        this.closedBy = null;
        this.closedAt = null;
    }

    // 해당월의 마감 정보를 마감 전 상태로 만든다.
    public static MonthClose create(LocalDate month) {
       MonthClose monthClose= new MonthClose();
       monthClose.month = month;
       return monthClose;
    }

    // 집계가 끝난 월을 검토중으로 바꾸고 집계한 배치 실행을 연결한다.
    public void review(Long batchRunId) {
        if (this.status == MonthCloseStatus.LOCKED){
            throw new BusinessException(ErrorCode.MONTH_CLOSE_LOCKED);
        }
        this.status = MonthCloseStatus.REVIEW;
        this.batchRunId = batchRunId;
    }
}
