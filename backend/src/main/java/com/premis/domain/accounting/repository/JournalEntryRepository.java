package com.premis.domain.accounting.repository;

/*
 * 1223_이관용_전표 JPA 저장소 생성
 */


import com.premis.domain.accounting.entity.JournalEntry;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JournalEntryRepository extends JpaRepository<JournalEntry, Long> {
}
