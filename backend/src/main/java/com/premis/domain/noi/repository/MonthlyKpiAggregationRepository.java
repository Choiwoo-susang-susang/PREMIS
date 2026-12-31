package com.premis.domain.noi.repository;

/*
 * 1222_김암_월별 수입, 운영비, 임대인 지급액, 공실 집계 쿼리 구현
 * 1223_김암_운영비와 임대인 지급액 등록 여부 조회 추가
 * 1226_김암_만실 수입, 공실 손실, 목표 임대료 미입력 호실 집계 추가
 * 1231_김암_계약별 수입과 항목별 운영비 조회 추가
 */

import com.premis.domain.noi.entity.BuildingMonthKpi;
import org.springframework.data.repository.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

// 월별 KPI 계산에 필요한 수입, 비용, 호실 현황을 여러 테이블에서 집계하는 저장소다.
public interface MonthlyKpiAggregationRepository
        extends Repository<BuildingMonthKpi, Long> {

    // 해당 월 청구 항목의 공급가액을 임대료(RENT)와 관리비(MGMT)로 나눠 더한다. 취소된 청구는 제외한다.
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

    // 해당 월의 운영비 합계다. 유효한 전표만 더하고 자본적 지출(CAPEX)은 제외한다.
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

    // 해당 월의 임대인 지급액 합계다. 전표가 없어도 0원이므로 등록 여부는 existsMonthlyLeasePayment로 구분한다.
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

    // 건물의 활성 호실 수를 센다.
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

    // 해당 월에 운영비 전표가 등록됐는지 확인한다. 0원으로 등록한 것과 미등록을 구분하는 데 쓴다.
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

    // 해당 월에 임대인 지급액 전표가 등록됐는지 확인한다.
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

    // 해당 월 수입을 계약별로 나눠 더한다. 합치면 findMonthlyIncome과 같아야한다.
    @Query(value = """
            SELECT
                    c.id as contractId,
                    COALESCE(SUM (CASE when il.line_type = 'RENT'
                                THEN il.supply_amount else 0 end), 0) AS rent,
                    COALESCE(SUM (CASE when il.line_type = 'MGMT'
                                then il.supply_amount else 0 end ),0) AS mgmtFee
            
            FROM app.invoice_line il
            JOIN app.invoice i on i.id = il.invoice_id
            JOIN app.contract c ON c.id = i.contract_id
            join app.unit u on u.id = c.unit_id
            WHERE u.building_id = :buildingId
            AND il.service_month = :month
            AND i.status <> 'CANCELLED'
                        GROUP BY c.id
            """, nativeQuery = true)
    List<ContractIncomeProjection> findContractIncomes(
            @Param("buildingId") Long buildingId,
            @Param("month") LocalDate month
    );

    // 해당 월 운영비를 항목별로 나눠 더한다. 합치면 findMonthlyOperatingExpense와 같아야한다.
    @Query(value = """
            SELECT e.category_id AS categoryId, sum(e.amount) AS amount
            FROM app.expense_entry e
            JOIN app.expense_category ec ON ec.id = e.category_id
            WHERE e.building_id = :buildingId
              AND e.expense_month = :month
              AND e.status = 'ACTIVE'
              AND ec.is_capex = false
              AND ec.is_lease_payment = false
                        group by e.category_id
            """, nativeQuery = true)
    List<CategoryExpenseProjection> findCategoryExpense(
            @Param("buildingId") Long buildingId,
            @Param("month") LocalDate month
    );

    // findMonthlyIncome의 결과를 담는다. 쿼리의 별칭(rentIncome, mgmtIncome)과 getter 이름이 맞아야 한다.
    interface MonthlyIncomeProjection {
        BigDecimal getRentIncome();

        BigDecimal getMgmtIncome();
    }

    // findContractIncomes의 결과를 담는다. 쿼리의 별칭과 getter 이름이 맞아야 한다.
    interface ContractIncomeProjection {
        Long getContractId();

        BigDecimal getRent();

        BigDecimal getMgmtFee();
    }

    interface CategoryExpenseProjection {
        Long getCategoryId();

        BigDecimal getAmount();
    }
}

