package com.fw.finora.billing;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity @Table(name = "company_bill_line")
public class BillLine {
    @Id @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "bill_line_seq")
    @SequenceGenerator(name = "bill_line_seq", sequenceName = "company_bill_line_sequence", allocationSize = 1)
    Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "bill_id") CompanyBill bill;
    Long serviceId;
    Long categoryId;
    String categoryName;
    @Column(nullable = false, length = 250) String description;
    @Column(nullable = false) int quantity;
    @Column(nullable = false, precision = 16, scale = 2) BigDecimal firmFee;
    @Column(nullable = false, precision = 16, scale = 2) BigDecimal govtFee;
}
