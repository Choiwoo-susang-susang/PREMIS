package com.premis.domain.contract.service;

/*
 * 1224_백종민_가상계좌번호 모양과 번호를 주면 안 되는 계약을 막는지 테스트 추가
 */

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.contract.entity.Contract;
import com.premis.domain.contract.repository.ContractRepository;

@ExtendWith(MockitoExtension.class)
class VirtualAccountServiceTest {

    @Mock
    private ContractRepository contractRepository;

    @InjectMocks
    private VirtualAccountService virtualAccountService;

    // 일련번호가 짧으면 앞을 0으로 채워 항상 12자리다
    @Test
    void assign_givesTwelveDigits_whenApproved() {
        assertThat(assignWithSeq(1L)).isEqualTo("900100000001");
        assertThat(assignWithSeq(12_345_678L)).isEqualTo("900112345678");
    }

    // 번호가 있는 계약에는 다시 주지 않고 처음 번호가 남는다
    @Test
    void assign_keepsFirstNumber_whenAlreadyAssigned() {
        given(contractRepository.nextVirtualAccountSeq()).willReturn(1L, 2L);
        Contract contract = contract(ApprovalStatus.APPROVED);
        virtualAccountService.assign(contract);

        assertThatThrownBy(() -> virtualAccountService.assign(contract)).isInstanceOf(IllegalStateException.class);
        assertThat(contract.getVirtualAccountNo()).isEqualTo("900100000001");
    }

    // 승인되지 않은 계약에는 번호를 주지 않는다
    @Test
    void assign_throws_whenNotApproved() {
        Contract contract = contract(ApprovalStatus.PENDING);

        assertThatThrownBy(() -> virtualAccountService.assign(contract)).isInstanceOf(IllegalStateException.class);
        assertThat(contract.getVirtualAccountNo()).isNull();
    }

    private String assignWithSeq(long seq) {
        given(contractRepository.nextVirtualAccountSeq()).willReturn(seq);
        Contract contract = contract(ApprovalStatus.APPROVED);
        virtualAccountService.assign(contract);
        return contract.getVirtualAccountNo();
    }

    private Contract contract(ApprovalStatus status) {
        Contract contract = new Contract(1L, 1L, BigDecimal.ZERO, 2L);
        contract.changeApprovalStatus(status);
        return contract;
    }
}
