package com.premis.domain.contract.service;

/*
 * 1223_김주형_관리비 항목 목록 조회 조건 테스트 생성
 */

import com.premis.domain.contract.dto.MgmtFeeItemResponse;
import com.premis.domain.contract.entity.MgmtFeeItem;
import com.premis.domain.contract.repository.MgmtFeeItemRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ContractServiceTest {

    @Mock
    private MgmtFeeItemRepository mgmtFeeItemRepository;
    @Mock
    private MgmtFeeItem item;
    @InjectMocks
    private ContractService contractService;

    @Test
    @DisplayName("사용 여부를 정하면 그 조건으로 찾아 응답으로 바꾼다")
    void findsByActive() {
        when(item.getId()).thenReturn(1L);
        when(item.getCode()).thenReturn("CLEANING");
        when(item.getName()).thenReturn("청소비");
        when(item.isTaxable()).thenReturn(true);
        when(mgmtFeeItemRepository.findByActiveOrderByIdAsc(true)).thenReturn(List.of(item));

        assertThat(contractService.getMgmtFeeItems(true))
                .containsExactly(new MgmtFeeItemResponse(1L, "CLEANING", "청소비", true));
        verify(mgmtFeeItemRepository, never()).findAllByOrderByIdAsc();
    }

    @Test
    @DisplayName("사용 여부를 정하지 않으면 전부 찾는다")
    void findsAllWithoutCondition() {
        when(mgmtFeeItemRepository.findAllByOrderByIdAsc()).thenReturn(List.of(item, item));

        assertThat(contractService.getMgmtFeeItems(null)).hasSize(2);
        verify(mgmtFeeItemRepository, never()).findByActiveOrderByIdAsc(anyBoolean());
    }
}
