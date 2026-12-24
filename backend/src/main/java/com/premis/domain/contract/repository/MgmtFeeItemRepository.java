package com.premis.domain.contract.repository;

/*
 * 1222_백종민_관리비 항목이 몇 개 있는지 세는 조회 추가
 * 1223_김주형_관리비 항목 목록 조회 추가
 */

import com.premis.domain.contract.entity.MgmtFeeItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface MgmtFeeItemRepository extends JpaRepository<MgmtFeeItem, Long> {

    List<MgmtFeeItem> findAllByOrderByIdAsc();

    List<MgmtFeeItem> findByActiveOrderByIdAsc(boolean active);

    long countByIdIn(Collection<Long> ids);

    // 새 계약에는 사용 중인 항목만 넣을 수 있다
    long countByIdInAndActiveTrue(Collection<Long> ids);
}
