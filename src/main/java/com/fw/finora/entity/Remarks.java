package com.fw.finora.entity;

import com.fw.finora.entity.general.CreateInfo;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(name = "remarks")
public class Remarks extends CreateInfo {
    @Id
    @SequenceGenerator(name = "remarks_sequence", sequenceName = "remarks_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "remarks_sequence")
    @Column(name = "id")
    private Long id;

    @NotBlank(message = "message required")
    @Column(name = "remarks")
    private String remarks;
}
