package com.fw.finora.entity.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fw.finora.entity.AppUser;
import com.fw.finora.entity.general.CreateInfo;
import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(name = "enquiry_log")
public class EnquiryLog extends CreateInfo {

    @Id
    @SequenceGenerator(name = "enquiry_log_sequence", sequenceName = "enquiry_log_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "enquiry_log_sequence")
    @Column(name = "id")
    private Long id;

    @Size(max = 120, message = "contactName must not exceed 120 characters")
    @Column(name = "contact_name", length = 120)
    private String contactName;

    @Email(message = "contactEmail must be a valid email")
    @Size(max = 150, message = "contactEmail must not exceed 150 characters")
    @Column(name = "contact_email", length = 150)
    private String contactEmail;

    @Column(name = "contact_phone")
    private String contactPhone;

    @Size(max = 300, message = "contactAddress must not exceed 300 characters")
    @Column(name = "contact_address", length = 300)
    private String contactAddress;

    @JsonIgnoreProperties("companyServices")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_id", referencedColumnName = "id")
    private Service service;

    @JsonIgnoreProperties({"createdAt", "createdBy", "updatedBy", "updatedAt", "roles", "password", "isFirstLogin", "failedLoginCount"})
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_staff_id", referencedColumnName = "id")
    private AppUser assignedStaff;

    @Column(name = "description",columnDefinition = "TEXT")
    private String description;

    @Builder.Default
    @Column(name = "status")
    @ColumnDefault("'PENDING'")
    @Enumerated(EnumType.STRING)
    private EnquiryLogStatus status = EnquiryLogStatus.PENDING;

}
