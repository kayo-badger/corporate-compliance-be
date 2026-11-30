package com.fw.finora.entity;

import com.fw.finora.entity.general.CreateInfo;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(name = "permission")
public class Permission extends CreateInfo {

    @Id
    @SequenceGenerator(name = "permission_sequence", sequenceName = "permission_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "permission_sequence")
    @Column(name = "id")
    private Long id;

    @NotBlank(message = "permission name required")
    @Size(min = 4, max = 50, message = "Permission Name should be between 4 to 50 characters")
    @Column(name = "name", unique = true)
    private String name;

    @NotBlank(message = "permission code required")
    @Column(name = "code", unique = true)
    private String code;

    @NotNull(message = "type required")
    @Column(name = "permission_type")
    @Enumerated(EnumType.STRING)
    private PermissionType permissionType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "permission_category", referencedColumnName = "id")
    private PermissionCategory permissionCategory;
}
