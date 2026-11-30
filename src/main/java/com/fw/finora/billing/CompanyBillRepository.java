package com.fw.finora.billing;

import com.fw.finora.repository.AbstractRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import java.time.LocalDate;

public interface CompanyBillRepository extends AbstractRepository<CompanyBill, Long> {
    Optional<CompanyBill> findByRequestKey(UUID requestKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from CompanyBill b where b.id = :id")
    Optional<CompanyBill> lockById(@Param("id") Long id);

    interface Totals {
        long getBillCount();
        BigDecimal getBilled();
        BigDecimal getCollected();
        BigDecimal getOutstanding();
        BigDecimal getDiscounts();
        long getUnpaidCount();
        long getOverdueCount();
        BigDecimal getOverdueAmount();
    }

    @Query(value = """
        SELECT count(*) AS "billCount", coalesce(sum(total),0) AS billed,
          coalesce(sum(paid_amount),0) AS collected, coalesce(sum(total-paid_amount),0) AS outstanding,
          coalesce(sum(standing_discount+extra_discount),0) AS discounts,
          count(*) FILTER (WHERE paid_amount < total) AS "unpaidCount",
          count(*) FILTER (WHERE paid_amount < total AND due_date < :today) AS "overdueCount",
          coalesce(sum(total-paid_amount) FILTER (WHERE due_date < :today),0) AS "overdueAmount"
        FROM company_bill WHERE voided = false
        """, nativeQuery = true)
    Totals totals(@Param("today") LocalDate today);
}
