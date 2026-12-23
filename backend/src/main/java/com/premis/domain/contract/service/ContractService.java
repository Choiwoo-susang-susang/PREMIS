package com.premis.domain.contract.service;

/*
 * 1223_김주형_관리비 항목 목록 조회 생성
 */

import com.premis.domain.contract.dto.MgmtFeeItemResponse;
import com.premis.domain.contract.entity.MgmtFeeItem;
import com.premis.domain.contract.repository.MgmtFeeItemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class ContractService {

    private final MgmtFeeItemRepository mgmtFeeItemRepository;
    
    public ContractService(MgmtFeeItemRepository mgmtFeeItemRepository) {
        this.mgmtFeeItemRepository = mgmtFeeItemRepository;
    }

    public List<MgmtFeeItemResponse> getMgmtFeeItems(Boolean active) {
        List<MgmtFeeItem> items = active == null
                ? mgmtFeeItemRepository.findAllByOrderByIdAsc()
                : mgmtFeeItemRepository.findByActiveOrderByIdAsc(active);
        return items.stream().map(MgmtFeeItemResponse::from).toList();
    }
}
