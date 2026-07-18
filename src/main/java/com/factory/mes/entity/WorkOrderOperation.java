package com.factory.mes.entity;

import com.factory.mes.entity.enums.OperationStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "work_order_operations", uniqueConstraints = {
        @UniqueConstraint(name = "uq_woo_wo_seq", columnNames = {"work_order_id", "sequence_order"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkOrderOperation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "work_order_id", nullable = false)
    private WorkOrder workOrder;

    @Column(name = "sequence_order", nullable = false)
    private Integer sequenceOrder;

    @Column(name = "operation_name", nullable = false, length = 200)
    private String operationName;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "work_center_id", nullable = false)
    private WorkCenter workCenter;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OperationStatus status = OperationStatus.PENDING;

    @Column(name = "target_quantity", nullable = false, precision = 18, scale = 4)
    private BigDecimal targetQuantity;

    @Builder.Default
    @Column(name = "completed_quantity", nullable = false, precision = 18, scale = 4)
    private BigDecimal completedQuantity = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "scrap_quantity", nullable = false, precision = 18, scale = 4)
    private BigDecimal scrapQuantity = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "qc_required", nullable = false)
    private Boolean qcRequired = false;

    @Column(name = "operator_name", length = 120)
    private String operatorName;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Version
    @Builder.Default
    @Column(nullable = false)
    private Long version = 0L;
}
