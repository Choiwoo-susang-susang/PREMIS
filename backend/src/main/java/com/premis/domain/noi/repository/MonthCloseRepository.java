package com.premis.domain.noi.repository;

import ch.qos.logback.classic.pattern.ClassOfCallerConverter;
import com.premis.domain.noi.entity.MonthClose;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;

// 월마감 정보를 저장하고 조회한다. 기준월(매월 1일)이 기본키이므로 findById에 월을 넘긴다.
public interface MonthCloseRepository
    extends JpaRepository<MonthClose, LocalDate> {




}
