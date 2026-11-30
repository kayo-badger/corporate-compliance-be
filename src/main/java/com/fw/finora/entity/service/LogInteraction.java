package com.fw.finora.entity.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fw.finora.entity.Client;
import com.fw.finora.entity.general.CreateInfo;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;

import java.time.LocalDate;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(name = "log_interaction")
public class LogInteraction extends CreateInfo {

    @Id
    @SequenceGenerator(name = "log_interaction_sequence", sequenceName = "log_interaction_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "log_interaction_sequence")
    @Column(name = "id")
    private Long id;

    @JsonIgnoreProperties({"createdAt", "createdBy", "updatedBy", "updatedAt", "deletedAt"})
    @NotNull(message = "client required")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id", referencedColumnName = "id")
    private Client client;

    @Builder.Default
    @NotNull(message = "channel required")
    @Column(name = "channel", columnDefinition = "varchar(50)")
    @ColumnDefault("'CALL'")
    @Enumerated(EnumType.STRING)
    private InteractionChannel channel = InteractionChannel.CALL;

    @Size(max = 150, message = "subject must not exceed 150 characters")
    @Column(name = "subject")
    private String subject;

    @Column(name = "about")
    private String about;

    @Column(name = "follow_up_date")
    private LocalDate followUpDate;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

}
