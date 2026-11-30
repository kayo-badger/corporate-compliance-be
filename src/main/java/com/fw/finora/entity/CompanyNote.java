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
@Table(name = "company_note")
public class CompanyNote extends CreateInfo {
    @Id
    @SequenceGenerator(name = "company_note_sequence", sequenceName = "company_note_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "company_note_sequence")
    @Column(name = "id")
    private Long id;

    @JsonIgnoreProperties({"createdAt", "createdBy", "updatedBy", "updatedAt"})
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", referencedColumnName = "id", nullable = false)
    private Company company;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @JsonIgnoreProperties({"createdAt", "createdBy", "updatedBy", "updatedAt", "roles", "password", "isFirstLogin", "failedLoginCount"})
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", referencedColumnName = "id")
    private AppUser author;
}
