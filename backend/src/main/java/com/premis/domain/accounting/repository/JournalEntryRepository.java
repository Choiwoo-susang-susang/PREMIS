package com.premis.domain.accounting.repository;

/*
 * 1223_이관용_전표 JPA 저장소 생성
 * 1224_이관용_전표 검색 추가
 * 1230_김주형_청구의 전표 찾기 추가
 */


import com.premis.domain.accounting.dto.JournalTotal;
import com.premis.domain.accounting.entity.JournalEntry;
import com.premis.domain.accounting.entity.JournalEntryStatus;
import com.premis.domain.accounting.entity.JournalEntryType;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;
import java.util.List;
import java.util.Optional;

import java.time.LocalDate;

public interface JournalEntryRepository extends JpaRepository<JournalEntry, Long> {

    String SEARCH_CONDITION = """
            where e.entryDate between :from and :to
                and (:buildingId is null or e.buildingId = :buildingId)
                and (:entryType is null or e.entryType = :entryType)
                and (:status is null or e.status = :status)
                and (:accountCode is null or exists (
                                        select 1 from JournalLine s
                                        where s.entry = e and s.account.code = :accountCode))
                                and (:entryId is null or e.id = :entryId)
            """;

    @Query("select e from JournalEntry e "
            +  SEARCH_CONDITION +
            " order by e.entryDate desc, e.id desc")
    Page<JournalEntry> search(@Param("from") LocalDate from,
                              @Param("to") LocalDate to,
                              @Param("buildingId") Long buildingId,
                              @Param("entryType") JournalEntryType entryType,
                              @Param("status") JournalEntryStatus status,
                              @Param("accountCode") String accountCode,
                              @Param("entryId") Long entryId,
                              Pageable pageable);

    @Query("""
            select e from JournalEntry e
            join fetch e.lines l
            join fetch l.account
            where e.id in :entryIds
            order by e.entryDate desc, e.id desc
            """)
    List<JournalEntry> findWithLines(@Param("entryIds") List<Long> entryIds);

    Optional<JournalEntry> findByInvoiceId(Long invoiceId);

    @Query("select new com.premis.domain.accounting.dto.JournalTotal("
            + "coalesce(sum(l.debit), 0), coalesce(sum(l.credit), 0)) "
            + "from JournalLine l join l.entry e " + SEARCH_CONDITION)
    JournalTotal sum(@Param("from") LocalDate from,
                     @Param("to") LocalDate to,
                     @Param("buildingId") Long buildingId,
                     @Param("entryType") JournalEntryType entryType,
                     @Param("status") JournalEntryStatus status,
                     @Param("accountCode") String accountCode,
                     @Param("entryId") Long entryId);



}
