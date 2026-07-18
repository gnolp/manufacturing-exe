package com.factory.mes.entity;

import com.factory.mes.entity.enums.InspectionResult;
import com.factory.mes.entity.enums.InspectionType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "quality_inspections")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QualityInspection {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "inspection_code", nullable = false, unique = true, length = 64)
    private String inspectionCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "inspection_type", nullable = false, length = 20)
    private InspectionType inspectionType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "work_order_id")
    private WorkOrder workOrder;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "work_order_operation_id")
    private WorkOrderOperation workOrderOperation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "material_lot_id")
    private MaterialLot materialLot;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InspectionResult result;

    @Builder.Default
    @Column(name = "sample_size", nullable = false, precision = 18, scale = 4)
    private BigDecimal sampleSize = BigDecimal.ONE;

    @Builder.Default
    @Column(name = "defect_quantity", nullable = false, precision = 18, scale = 4)
    private BigDecimal defectQuantity = BigDecimal.ZERO;

    @Column(name = "defect_reason", length = 500)
    private String defectReason;

    @Column(name = "ncr_code", length = 64)
    private String ncrCode;

    @Builder.Default
    @Column(name = "hold_applied", nullable = false)
    private Boolean holdApplied = false;

    @Builder.Default
    @Column(name = "hold_resolved", nullable = false)
    private Boolean holdResolved = false;

    @Column(name = "resolution_notes", length = 500)
    private String resolutionNotes;

    @Column(name = "inspector_name", nullable = false, length = 120)
    private String inspectorName;

    @Builder.Default
    @Column(name = "inspected_at", nullable = false)
    private LocalDateTime inspectedAt = LocalDateTime.now();
}
