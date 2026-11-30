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
@Table(name = "service_category")
public class ServiceCategory extends CreateInfo {
    @Id
    @SequenceGenerator(name = "service_category_sequence", sequenceName = "service_category_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "service_category_sequence")
    @Column(name = "id")
    private Long id;

    @NotBlank(message = "name required")
    @Size(min = 2, max = 120, message = "name must be between 2 and 120 characters")
    @Column(name = "name", length = 120)
    private String name;

    @Size(max = 300, message = "description must not exceed 300 characters")
    @Column(name = "description", length = 300)
    private String description;
}
