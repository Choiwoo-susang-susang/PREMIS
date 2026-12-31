package com.premis.domain.noi.repository;

import com.premis.domain.noi.entity.NoiDriverItem;
import org.springframework.data.jpa.repository.JpaRepository;

/*
 * 1231_김암_NOI 변동원인 저장소 구현
 * */
public interface NoiDriverItemRepository extends JpaRepository<NoiDriverItem, Long> {
    void deleteByKpiId(Long kpiId);
}
