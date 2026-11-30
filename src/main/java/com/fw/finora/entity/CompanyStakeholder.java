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
@Table(name = "company_stakeholder", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"company_id", "client_id", "role"})
})
public class CompanyStakeholder extends CreateInfo {
    @Id
    @SequenceGenerator(name = "company_stakeholder_sequence", sequenceName = "company_stakeholder_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "company_stakeholder_sequence")
    @Column(name = "id")
    private Long id;

    @JsonIgnoreProperties({"createdAt", "createdBy", "updatedBy", "updatedAt"})
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", referencedColumnName = "id", nullable = false)
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id", referencedColumnName = "id", nullable = false)
    private Client client;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private StakeholderRole role;
}
