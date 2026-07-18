package com.factory.mes.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "production_logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductionLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "work_order_operation_id", nullable = false)
    private WorkOrderOperation workOrderOperation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "work_center_id", nullable = false)
    private WorkCenter workCenter;

    @Column(name = "operator_name", nullable = false, length = 120)
    private String operatorName;

    @Column(name = "good_quantity", nullable = false, precision = 18, scale = 4)
    private BigDecimal goodQuantity;

    @Builder.Default
    @Column(name = "scrap_quantity", nullable = false, precision = 18, scale = 4)
    private BigDecimal scrapQuantity = BigDecimal.ZERO;

    @Column(name = "scrap_reason", length = 300)
    private String scrapReason;

    @Builder.Default
    @Column(name = "logged_at", nullable = false)
    private LocalDateTime loggedAt = LocalDateTime.now();
}
