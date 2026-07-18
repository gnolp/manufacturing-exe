package com.factory.mes.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "routing_steps", uniqueConstraints = {
        @UniqueConstraint(name = "uq_rstep_routing_seq", columnNames = {"routing_id", "sequence_order"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RoutingStep {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "routing_id", nullable = false)
    private Routing routing;

    @Column(name = "sequence_order", nullable = false)
    private Integer sequenceOrder;

    @Column(name = "operation_name", nullable = false, length = 200)
    private String operationName;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "work_center_id", nullable = false)
    private WorkCenter workCenter;

    @Builder.Default
    @Column(name = "standard_minutes", nullable = false, precision = 10, scale = 2)
    private BigDecimal standardMinutes = BigDecimal.TEN;

    @Builder.Default
    @Column(name = "qc_required", nullable = false)
    private Boolean qcRequired = false;
}
