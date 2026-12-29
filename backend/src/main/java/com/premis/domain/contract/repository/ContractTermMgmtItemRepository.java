package com.premis.domain.contract.repository;

/*
 * 1223_백종민_계약 조건의 관리비를 이름과 함께 찾고, 정정할 때 지우는 저장소 추가
 * 1229_김주형_청구 금액을 계산할 관리비 조회 추가
 */

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.premis.domain.contract.dto.MgmtItemAmount;
import com.premis.domain.contract.entity.ContractTermMgmtItem;

public interface ContractTermMgmtItemRepository extends JpaRepository<ContractTermMgmtItem, Long> {

    List<ContractTermMgmtItem> findByContractTermIdOrderByItemIdAsc(Long contractTermId);

    @Query("""
            select new com.premis.domain.contract.dto.MgmtItemAmount(i.itemId, m.name, i.amount)
            from ContractTermMgmtItem i
            join MgmtFeeItem m on m.id = i.itemId
            where i.contractTermId = :termId
            order by i.itemId
            """)
    List<MgmtItemAmount> findAmounts(@Param("termId") Long termId);

    // 부르는 즉시 지운다. 나중에 지우면 새 관리비가 먼저 들어가 "같은 항목 두 번" 금지에 걸린다
    @Modifying
    @Query("delete from ContractTermMgmtItem i where i.contractTermId = :termId")
    void deleteByTermId(@Param("termId") Long termId);
}