package com.premis.batch.admin;
/*
 1229_김암_배치 실행 이력을 저장하고 조회하는 Repository 구현
 */
import org.springframework.data.jpa.repository.JpaRepository;

public interface BatchRunRepository extends JpaRepository<BatchRun, Long> {
}
