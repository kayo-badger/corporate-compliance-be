package com.fw.finora.entity;

import com.fw.finora.entity.general.CreateInfo;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(name = "permission_category")
public class PermissionCategory extends CreateInfo {

    @Id
    @SequenceGenerator(name = "permission_category_sequence", sequenceName = "permission_category_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "permission_category_sequence")
    @Column(name = "id")
    private Long id;

    @NotBlank(message = "permission category name required")
    @Size(min = 4, max = 50, message = "Permission Category Name should be between 4 to 50 characters")
    @Column(name = "name", unique = true)
    private String name;
}
