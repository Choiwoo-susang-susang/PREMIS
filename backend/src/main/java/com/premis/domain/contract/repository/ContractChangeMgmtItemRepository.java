package com.premis.domain.contract.repository;

/*
 * 1222_백종민_결재로 올린 새 관리비를 저장하고 찾는 저장소 추가
 * 1223_백종민_결재로 올린 새 관리비를 항목 이름과 함께 찾는 조회 추가
 */

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.premis.domain.contract.entity.ContractChangeMgmtItem;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.premis.domain.contract.dto.MgmtItemAmount;

public interface ContractChangeMgmtItemRepository extends JpaRepository<ContractChangeMgmtItem, Long> {

    List<ContractChangeMgmtItem> findByChangeRequestIdOrderByItemIdAsc(Long changeRequestId);

    @Query("""
            select new com.premis.domain.contract.dto.MgmtItemAmount(i.itemId, m.name, i.amount)
            from ContractChangeMgmtItem i
            join MgmtFeeItem m on m.id = i.itemId
            where i.changeRequestId = :changeRequestId
            order by i.itemId
            """)
    List<MgmtItemAmount> findAmounts(@Param("changeRequestId") Long changeRequestId);
}