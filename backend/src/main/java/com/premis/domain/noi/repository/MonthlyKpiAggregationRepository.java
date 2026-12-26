package com.premis.domain.noi.repository;

import com.premis.domain.noi.entity.BuildingMonthKpi;
import org.springframework.data.repository.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.security.core.parameters.P;

import java.math.BigDecimal;
import java.time.LocalDate;

public interface MonthlyKpiAggregationRepository
        extends Repository<BuildingMonthKpi, Long> {

    @Query(value = """
            SELECT
                    COALESCE(SUM (CASE when il.line_type = 'RENT'
                                THEN il.supply_amount else 0 end), 0) AS rentIncome,
                    COALESCE(SUM (CASE when il.line_type = 'MGMT'
                                then il.supply_amount else 0 end ),0) AS mgmtIncome

            FROM app.invoice_line il
            JOIN app.invoice i on i.id = il.invoice_id
            JOIN app.contract c ON c.id = i.contract_id
            join app.unit u on u.id = c.unit_id
            WHERE u.building_id = :buildingId
            AND il.service_month = :month
            AND i.status <> 'CANCELLED'
            """, nativeQuery = true)
    MonthlyIncomeProjection findMonthlyIncome(
            @Param("buildingId") Long buildingId,
            @Param("month") LocalDate month
    );

    // 임대인 지급액은 전대차 이익 계산 시 별도로 차감한다.
    @Query(value = """
            SELECT COALESCE(SUM(e.amount), 0)
            FROM app.expense_entry e
            JOIN app.expense_category ec ON ec.id = e.category_id
            WHERE e.building_id = :buildingId
              AND e.expense_month = :month
              AND e.status = 'ACTIVE'
              AND ec.is_capex = false
              AND ec.is_lease_payment = false
            """, nativeQuery = true)
    BigDecimal findMonthlyOperatingExpense(
            @Param("buildingId") Long buildingId,
            @Param("month") LocalDate month
    );

    @Query(value = """
                    SELECT
                        coalesce(sum(e.amount), 0)
                   FROM app.expense_entry e
                    JOIN app.expense_category ec on ec.id = e.category_id
                    where e.building_id = :buildingId
                    and e.expense_month = :month
                    and e.status = 'ACTIVE'
                    and ec.is_capex =false
                    and ec.is_lease_payment= true
            """, nativeQuery = true
    )
    BigDecimal findMonthlyLeasePayment(
            @Param("buildingId") Long buildingId,
            @Param("month") LocalDate month
    );

    @Query(value = """
            SELECT count (*)
            from app.unit u
            where u.building_id = :buildingId
            AND u.is_active = true
            """, nativeQuery = true)
    Long countTotalUnits(
            @Param("buildingId") Long buildingId
    );

    // 만실 수입은 활성 호실 전체의 목표 임대료 합계다. 호실이 없으면 0원이다.
    @Query(value = """
            SELECT coalesce(sum(u.target_rent), 0)
            from app.unit u
            where u.building_id = :buildingId
            AND u.is_active = true
            """, nativeQuery = true)
    BigDecimal findFullOccupancyIncome(
            @Param("buildingId") Long buildingId
    );

    // 현재 활성 호실 중 기준일에 유효한 승인 계약이 없는 호실을 센다.
    @Query(value = """
            SELECT COUNT(*)
            FROM app.unit u
            WHERE u.building_id = :buildingId
              AND u.is_active = true
              AND NOT EXISTS (
                  SELECT 1
                  FROM app.contract_term ct
                  JOIN app.contract c ON c.id = ct.contract_id
                  WHERE ct.unit_id = u.id
                    AND c.approval_status = 'APPROVED'
                    AND ct.start_date <= :baseDate
                    AND (ct.end_date >= :baseDate OR ct.end_date IS NULL)
              )
            """, nativeQuery = true)
    Long countVacantUnits(
            @Param("buildingId") Long buildingId,
            @Param("baseDate") LocalDate baseDate
    );

    // 공실 손실은 기준일에 비어 있는 호실의 목표 임대료 합계다. 공실 기준은 countVacantUnits와 같다.
    @Query(value = """
            SELECT coalesce(sum(u.target_rent),0)
            FROM app.unit u
            WHERE u.building_id = :buildingId
              AND u.is_active = true
              AND NOT EXISTS (
                  SELECT 1
                  FROM app.contract_term ct
                  JOIN app.contract c ON c.id = ct.contract_id
                  WHERE ct.unit_id = u.id
                    AND c.approval_status = 'APPROVED'
                    AND ct.start_date <= :baseDate
                    AND (ct.end_date >= :baseDate OR ct.end_date IS NULL)
              )
            """, nativeQuery = true)
    BigDecimal findVacancyLoss(
            @Param("buildingId") Long buildingId,
            @Param("baseDate") LocalDate baseDate
    );

    // 활성 호실 중 목표 임대료를 입력하지 않은(0원) 호실을 센다.
    @Query(value = """
            SELECT COUNT(*)
            FROM app.unit u
            WHERE u.building_id = :buildingId
              AND u.is_active = true
              AND u.target_rent = 0
            """, nativeQuery = true)
    Long countTargetMissingUnits(
            @Param("buildingId") Long buildingId
    );

    @Query(value = """
            SELECT EXISTS (
                SELECT 1
                FROM app.expense_entry e
                JOIN app.expense_category ec on ec.id = e.category_id
                WHERE e.building_id = :buildingId
                  AND e.expense_month = :month
                  AND e.status = 'ACTIVE'
                  AND ec.is_capex = false
                    AND ec.is_lease_payment = false
            )
            """, nativeQuery = true)
    boolean existsMonthlyOperatingExpense(
            @Param("buildingId") Long buildingId,
            @Param("month") LocalDate month
    );

    @Query(value = """
            SELECT EXISTS (
                SELECT 1
                FROM app.expense_entry e
                WHERE e.building_id = :buildingId
                  AND e.expense_month = :month
                  AND e.status = 'ACTIVE'
                  AND EXISTS (
                      SELECT 1
                      FROM app.expense_category ec
                      WHERE ec.id = e.category_id
                        AND ec.is_lease_payment = true
                        AND ec.is_capex = false
                  )
            )
            """, nativeQuery = true
   )
   boolean existsMonthlyLeasePayment(
            @Param("buildingId") Long buildingId,
            @Param("month") LocalDate month
    );

    interface MonthlyIncomeProjection {
        BigDecimal getRentIncome();

        BigDecimal getMgmtIncome();
    }
}
