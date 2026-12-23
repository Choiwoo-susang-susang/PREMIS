package com.premis.domain.accounting.repository;

/*
 * 1222_이관용_계정과목 코드 JPA저장소 및 조회 기능 생성
 */

import com.premis.domain.accounting.entity.AccountCode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AccountCodeRepository extends JpaRepository<AccountCode, Long> {

    Optional<AccountCode> findByCodeAndActiveTrue(String code);
}
