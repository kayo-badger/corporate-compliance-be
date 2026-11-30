package com.fw.finora.billing;

import com.fw.finora.entity.general.CreateInfo;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import static com.fw.finora.billing.BillingTypes.*;

@Entity @Table(name = "company_bill_payment")
public class BillPayment extends CreateInfo {
    @Id @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "bill_payment_seq")
    @SequenceGenerator(name = "bill_payment_seq", sequenceName = "company_bill_payment_sequence", allocationSize = 1)
    Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "bill_id") CompanyBill bill;
    @Column(nullable = false, unique = true) UUID requestKey;
    @Column(nullable = false, precision = 16, scale = 2) BigDecimal amount;
    @Column(nullable = false) LocalDate paidOn;
    @Enumerated(EnumType.STRING) @Column(nullable = false) PaymentMethod method;
    @Column(length = 150) String reference;
    @Column(length = 1000) String notes;
}
