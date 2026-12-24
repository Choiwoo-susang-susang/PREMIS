package com.premis.domain.noi.repository;

import ch.qos.logback.classic.pattern.ClassOfCallerConverter;
import com.premis.domain.noi.entity.MonthClose;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;

public interface MonthCloseRepository
    extends JpaRepository<MonthClose, LocalDate> {




}
