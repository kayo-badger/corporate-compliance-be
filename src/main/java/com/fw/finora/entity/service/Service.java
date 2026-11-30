package com.fw.finora.entity.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fw.finora.entity.ServiceCategory;
import com.fw.finora.entity.general.CreateInfo;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;

import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(name = "service")
public class Service extends CreateInfo {

    @Id
    @SequenceGenerator(name = "service_sequence", sequenceName = "service_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "service_sequence")
    @Column(name = "id")
    private Long id;

    @NotBlank(message = "name required")
    @Size(min = 2, max = 120, message = "name must be between 2 and 120 characters")
    @Column(name = "name")
    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", referencedColumnName = "id")
    private ServiceCategory category;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Builder.Default
    @Column(name = "status", columnDefinition = "varchar(50)")
    @ColumnDefault("'ACTIVE'")
    @Enumerated(EnumType.STRING)
    private ServiceStatus status = ServiceStatus.ACTIVE;

    @Column(name = "fee_type", columnDefinition = "varchar(50)")
    @Enumerated(EnumType.STRING)
    private FeeType feeType;

    @Column(name = "firm_fee")
    private Integer firmFee;

    @Builder.Default
    @Column(name = "currency")
    @ColumnDefault("'NPR'")
    private String currency = "NPR";

    @Column(name = "govt_fee_type", columnDefinition = "varchar(50)")
    @Enumerated(EnumType.STRING)
    private GovtFeeType govtFeeType;

    @Column(name = "govt_fee")
    private Integer govtFee;

    @Column(name = "govt_fee_note")
    private String govtFeeNote;

    @Column(name = "billing_frequency", columnDefinition = "varchar(50)")
    @Enumerated(EnumType.STRING)
    private BillingFrequency billingFrequency;

    @Column(name = "typical_duration_min")
    private Integer typicalDurationMin;

    @Column(name = "typical_duration_max")
    private Integer typicalDurationMax;

    @Column(name = "typical_duration_unit", columnDefinition = "varchar(50)")
    @Enumerated(EnumType.STRING)
    private DurationUnit typicalDurationUnit;

    @Column(name = "government_body", columnDefinition = "varchar(50)")
    @Enumerated(EnumType.STRING)
    private GovernmentBody governmentBody;

    @JsonIgnoreProperties("service")
    @OneToMany(mappedBy = "service", fetch = FetchType.LAZY)
    private List<CompanyService> companyServices = new ArrayList<>();
}
