package com.fw.finora.billing;

import com.fw.finora.entity.general.CreateInfo;
import jakarta.persistence.*;
import org.hibernate.annotations.BatchSize;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import static com.fw.finora.billing.BillingTypes.*;

@Entity
@Table(name = "company_bill")
public class CompanyBill extends CreateInfo {
    @Id @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "company_bill_seq")
    @SequenceGenerator(name = "company_bill_seq", sequenceName = "company_bill_sequence", allocationSize = 1)
    Long id;
    @Column(nullable = false, unique = true, length = 50) String billNumber;
    @Column(nullable = false, unique = true) UUID requestKey;
    @Column(nullable = false, length = 64) String requestHash;
    @Column(nullable = false) Long companyId;
    @Column(nullable = false) String companyName;
    String clientName;
    String pan;
    @Column(nullable = false, length = 3) String currency = "NPR";
    @Column(nullable = false) LocalDate issueDate;
    LocalDate dueDate;
    @Enumerated(EnumType.STRING) DiscountType standingDiscountType;
    @Column(precision = 16, scale = 2) BigDecimal standingDiscountValue;
    String standingDiscountCategory;
    @Enumerated(EnumType.STRING) @Column(nullable = false) DiscountType extraDiscountType;
    @Column(nullable = false, precision = 16, scale = 2) BigDecimal extraDiscountValue;
    @Column(nullable = false, precision = 5, scale = 2) BigDecimal taxRate;
    @Column(nullable = false, precision = 16, scale = 2) BigDecimal firmSubtotal;
    @Column(nullable = false, precision = 16, scale = 2) BigDecimal govtSubtotal;
    @Column(nullable = false, precision = 16, scale = 2) BigDecimal standingDiscount;
    @Column(nullable = false, precision = 16, scale = 2) BigDecimal extraDiscount;
    @Column(nullable = false, precision = 16, scale = 2) BigDecimal taxableAmount;
    @Column(nullable = false, precision = 16, scale = 2) BigDecimal taxAmount;
    @Column(nullable = false, precision = 16, scale = 2) BigDecimal total;
    @Column(nullable = false, precision = 16, scale = 2) BigDecimal paidAmount = BigDecimal.ZERO;
    @Column(nullable = false) boolean voided;
    @Column(length = 500) String voidReason;
    @Column(length = 2000) String notes;
    @OneToMany(mappedBy = "bill", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC") @BatchSize(size = 50)
    List<BillLine> items = new ArrayList<>();
    @OneToMany(mappedBy = "bill", cascade = CascadeType.ALL)
    @OrderBy("id ASC") @BatchSize(size = 50)
    List<BillPayment> payments = new ArrayList<>();
}
