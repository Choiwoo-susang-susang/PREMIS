package com.premis.batch.admin;
/*
 1229_김암_배치 실행 이력을 저장하고 조회하는 Repository 구현
 1230_김주형_실행 중인 이력 찾기, 이력 목록 검색 추가
 */
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;

public interface BatchRunRepository extends JpaRepository<BatchRun, Long> {
    Optional<BatchRun>
    findTopByJobTypeAndTargetMonthOrderByIdDesc(BatchJobType jobType, LocalDate targetMonth);

    // 종류마다 실행 중인 이력은 1건뿐이다. DB의 uq_batch_run_running이 막는다
    Optional<BatchRun> findByJobTypeAndStatus(BatchJobType jobType, BatchRunStatus status);

    // 비운 조건은 검사하지 않는다. 최근에 실행한 것부터 나온다
    @Query("""
            select r from BatchRun r
            where (:jobType is null or r.jobType = :jobType)
            and (cast(:targetMonth as LocalDate) is null or r.targetMonth = :targetMonth)
            and (:status is null or r.status = :status)
            order by r.id desc
            """)
    Page<BatchRun> search(@Param("jobType") BatchJobType jobType, @Param("targetMonth") LocalDate targetMonth,
                          @Param("status") BatchRunStatus status, Pageable pageable);
    boolean
    existsByJobTypeAndStatus(BatchJobType jobType, BatchRunStatus status);
}
