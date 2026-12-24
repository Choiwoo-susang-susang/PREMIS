package com.premis.domain.contract.service;

/*
 * 1224_백종민_승인된 계약에 입금 전용 가상계좌번호를 만들어 주는 서비스 추가
 */

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.premis.domain.contract.entity.Contract;
import com.premis.domain.contract.repository.ContractRepository;


@Service
public class VirtualAccountService {

    // 시연용 가상계좌번호 앞 4자리
    private static  final String BANK_PREFIX = "9001";
    private final ContractRepository contractRepository;

    public VirtualAccountService(ContractRepository contractRepository) {
        this.contractRepository = contractRepository;
    }

    // 계약을 승인으로 바꾼 다음에 부름, 부른쪽이 실패하면 번호도 저장 안됨
    @Transactional
    public  void assign(Contract contract) {
        contract.assignVirtualAccountNo(createNumber());

    }

    // 9001 + 8자리 일련번호. 1번이면 900100000001
    private String createNumber() {
        return BANK_PREFIX + String.format("%08d", contractRepository.nextVirtualAccountSeq());
    }

}
