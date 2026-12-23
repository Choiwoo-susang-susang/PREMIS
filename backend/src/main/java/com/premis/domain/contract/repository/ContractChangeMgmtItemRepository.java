package com.premis.domain.contract.repository;

/*
 * 1222_백종민_결재로 올린 새 관리비를 저장하고 찾는 저장소 추가
 */

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.premis.domain.contract.entity.ContractChangeMgmtItem;

public interface ContractChangeMgmtItemRepository extends JpaRepository<ContractChangeMgmtItem, Long> {

    List<ContractChangeMgmtItem> findByChangeRequestIdOrderByItemIdAsc(Long changeRequestId);
}