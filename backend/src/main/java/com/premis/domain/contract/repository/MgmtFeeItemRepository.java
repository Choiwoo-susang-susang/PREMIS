package com.premis.domain.contract.repository;

/*
 * 1222_백종민_관리비 항목이 몇 개 있는지 세는 조회 추가
 */

import java.util.Collection;

import org.springframework.data.jpa.repository.JpaRepository;

import com.premis.domain.contract.entity.MgmtFeeItem;

public interface MgmtFeeItemRepository extends JpaRepository<MgmtFeeItem, Long> {

    long countByIdIn(Collection<Long> ids);
}