package com.factory.mes.dto;

import com.factory.mes.entity.enums.InspectionResult;
import com.factory.mes.entity.enums.InspectionType;
import com.factory.mes.entity.enums.LotStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class QualityDtos {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CreateInspectionRequest {
        @NotNull private InspectionType inspectionType;
        private Long workOrderId;
        private Long workOrderOperationId;
        private Long materialLotId;
        @NotNull private InspectionResult result;
        @DecimalMin("0.0001") private BigDecimal sampleSize;
        @DecimalMin("0.0") private BigDecimal defectQuantity;
        private String defectReason;
        @NotBlank private String inspectorName;
        @Builder.Default private boolean holdOnFail = true;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ResolveHoldRequest {
        @NotBlank private String resolutionNotes;
        /** RELEASE_TO_WORK / QUARANTINE / REJECT_LOT */
        private LotStatus targetLotStatus;
        private boolean resumeWorkOrder;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class QualityInspectionResponse {
        private Long id;
        private String inspectionCode;
        private InspectionType inspectionType;
        private Long workOrderId;
        private String workOrderCode;
        private Long workOrderOperationId;
        private String operationName;
        private Long materialLotId;
        private String lotNumber;
        private InspectionResult result;
        private BigDecimal sampleSize;
        private BigDecimal defectQuantity;
        private String defectReason;
        private String ncrCode;
        private Boolean holdApplied;
        private Boolean holdResolved;
        private String resolutionNotes;
        private String inspectorName;
        private LocalDateTime inspectedAt;
    }
}
