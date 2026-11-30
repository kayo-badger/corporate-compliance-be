package com.fw.finora.entity.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fw.finora.entity.AppUser;
import com.fw.finora.entity.Company;
import com.fw.finora.entity.general.CreateInfo;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(name = "company_service")
public class CompanyService extends CreateInfo {

    @Id
    @SequenceGenerator(name = "company_service_sequence", sequenceName = "company_service_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "company_service_sequence")
    @Column(name = "id")
    private Long id;

    @JsonIgnoreProperties({"companyServices", "owner"})
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", referencedColumnName = "id")
    private Company company;

    @JsonIgnoreProperties({"companyServices"})
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_id", referencedColumnName = "id")
    private Service service;

    @JsonIgnoreProperties({"createdAt", "createdBy", "updatedBy", "updatedAt", "roles", "password", "isFirstLogin", "failedLoginCount"})
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_staff_id", referencedColumnName = "id")
    private AppUser assignedStaff;

    @Builder.Default
    @Column(name = "status", columnDefinition = "varchar(50)")
    @ColumnDefault("'PENDING'")
    @Enumerated(EnumType.STRING)
    private CompanyServiceStatus status = CompanyServiceStatus.PENDING;

    @Builder.Default
    @Column(name = "priority")
    @ColumnDefault("'LOW'")
    @Enumerated(EnumType.STRING)
    private CompanyPriority priority = CompanyPriority.LOW;


    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;
}
