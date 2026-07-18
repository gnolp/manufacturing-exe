package com.factory.mes.entity;

import com.factory.mes.entity.enums.MachineStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "work_centers")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkCenter {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String code;

    @Column(nullable = false, length = 200)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "production_line_id", nullable = false)
    private ProductionLine productionLine;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private MachineStatus status = MachineStatus.IDLE;

    @Builder.Default
    @Column(name = "ideal_cycle_time_seconds", nullable = false, precision = 10, scale = 2)
    private BigDecimal idealCycleTimeSeconds = BigDecimal.valueOf(30);

    @Builder.Default
    @Column(nullable = false)
    private Boolean active = true;

    @Version
    @Builder.Default
    @Column(nullable = false)
    private Long version = 0L;
}
