package com.fw.finora.billing;

import com.fw.finora.entity.general.CreateInfo;
import jakarta.persistence.*;
import java.math.BigDecimal;
import static com.fw.finora.billing.BillingTypes.*;

@Entity @Table(name = "company_discount")
public class CompanyDiscount extends CreateInfo {
    @Id @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "company_discount_seq")
    @SequenceGenerator(name = "company_discount_seq", sequenceName = "company_discount_sequence", allocationSize = 1)
    Long id;
    @Column(nullable = false, unique = true) Long companyId;
    @Column(nullable = false) String companyName;
    @Enumerated(EnumType.STRING) @Column(nullable = false) DiscountType type;
    @Column(nullable = false, precision = 16, scale = 2) BigDecimal value;
    Long categoryId;
    String categoryName;
    @Column(nullable = false) boolean active;
    @Column(length = 500) String notes;
}
