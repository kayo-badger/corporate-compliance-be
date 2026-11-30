package com.fw.finora.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fw.finora.entity.general.CreateInfo;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(name = "company_licence", uniqueConstraints = {@UniqueConstraint(columnNames = {"company_id", "number"})})
public class CompanyLicence extends CreateInfo {
    @Id
    @SequenceGenerator(name = "company_licence_sequence", sequenceName = "company_licence_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "company_licence_sequence")
    @Column(name = "id")
    private Long id;

    @JsonIgnoreProperties({"createdAt", "createdBy", "updatedBy", "updatedAt"})
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", referencedColumnName = "id", nullable = false)
    private Company company;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "number", nullable = false)
    private String number;

    @Column(name = "expiry_date_bs")
    private String expiryDateBs;
}
