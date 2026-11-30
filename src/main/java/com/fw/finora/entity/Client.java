package com.fw.finora.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fw.finora.entity.general.CreateInfo;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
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
@Table(name = "client")
public class Client extends CreateInfo {
    @Id
    @SequenceGenerator(name = "client_sequence", sequenceName = "client_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "client_sequence")
    @Column(name = "id")
    private Long id;

    @NotBlank(message = "fullName required")
    @Column(name = "full_name")
    private String fullName;

    @Column(name = "citizenship_no")
    private String citizenshipNo;

    @NotBlank(message = "phone required")
    @Column(name = "phone")
    private String phone;

    @Column(name = "email")
    private String email;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "district_id", referencedColumnName = "id")
    private District district;

    @Column(name = "address")
    private String address;

    @Builder.Default
    @Column(name = "status", columnDefinition = "varchar(50)")
    @ColumnDefault("'ACTIVE'")
    @Enumerated(EnumType.STRING)
    private ClientStatus status = ClientStatus.ACTIVE;

    @JsonIgnoreProperties({"createdAt", "createdBy", "updatedBy", "updatedAt", "roles", "password", "isFirstLogin", "failedLoginCount"})
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "relationship_owner", referencedColumnName = "id")
    private AppUser relationshipOwner;

    @JsonIgnoreProperties("owner")
    @OneToMany(mappedBy = "owner", fetch = FetchType.LAZY)
    private List<Company> companies = new ArrayList<>();
}
