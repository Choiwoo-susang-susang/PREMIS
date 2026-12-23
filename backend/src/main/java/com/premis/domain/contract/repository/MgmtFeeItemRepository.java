package com.premis.domain.contract.repository;

/*
 * 1223_김주형_관리비 항목 조회 생성
 */

import com.premis.domain.contract.entity.MgmtFeeItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MgmtFeeItemRepository extends JpaRepository<MgmtFeeItem, Long> {

    List<MgmtFeeItem> findAllByOrderByIdAsc();

    List<MgmtFeeItem> findByActiveOrderByIdAsc(boolean active);
}
