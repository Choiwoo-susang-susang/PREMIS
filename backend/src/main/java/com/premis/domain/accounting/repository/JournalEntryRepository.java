package com.premis.domain.accounting.repository;

/*
 * 1223_이관용_전표 JPA 저장소 생성
 * 1224_이관용_전표 검색 추가
 */


import com.premis.domain.accounting.entity.JournalEntry;
import com.premis.domain.accounting.entity.JournalEntryStatus;
import com.premis.domain.accounting.entity.JournalEntryType;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;
import java.util.List;

import java.time.LocalDate;

public interface JournalEntryRepository extends JpaRepository<JournalEntry, Long> {

    @Query("""
            select e from JournalEntry e
            where e.entryDate between :from and :to
                and (:buildingId is null or e.buildingId = :buildingId)
                and (:entryType is null or e.entryType = :entryType)
                and (:status is null or e.status = :status)
            order by e.entryDate desc, e.id desc
            """)
    Page<JournalEntry> search(@Param("from") LocalDate from,
                              @Param("to") LocalDate to,
                              @Param("buildingId") Long buildingId,
                              @Param("entryType") JournalEntryType entryType,
                              @Param("status") JournalEntryStatus status,
                              Pageable pageable);

    @Query("""
            select e from JournalEntry e
            join fetch e.lines l
            join fetch l.account
            where e.id in :entryIds
            order by e.entryDate desc, e.id desc
            """)
    List<JournalEntry> findWithLines(@Param("entryIds") List<Long> entryIds);

}
