package com.factory.mes.dto;

import com.factory.mes.entity.enums.OperationStatus;
import com.factory.mes.entity.enums.WorkOrderStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class WorkOrderDtos {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CreateWorkOrderRequest {
        @NotBlank private String code;
        @NotNull private Long productId;
        @NotNull private Long bomHeaderId;
        @NotNull private Long routingId;
        @NotNull private Long productionLineId;
        @NotNull @DecimalMin("0.0001") private BigDecimal plannedQuantity;
        @Min(1) private Integer priority;
        private LocalDateTime plannedStartTime;
        private LocalDateTime plannedEndTime;
        private String notes;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class OperationResponse {
        private Long id;
        private Long workOrderId;
        private String workOrderCode;
        private Integer sequenceOrder;
        private String operationName;
        private Long workCenterId;
        private String workCenterCode;
        private String workCenterName;
        private OperationStatus status;
        private BigDecimal targetQuantity;
        private BigDecimal completedQuantity;
        private BigDecimal scrapQuantity;
        private Boolean qcRequired;
        private String operatorName;
        private LocalDateTime startedAt;
        private LocalDateTime completedAt;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class WorkOrderResponse {
        private Long id;
        private String code;
        private Long productId;
        private String productCode;
        private String productName;
        private String uom;
        private Long bomHeaderId;
        private String bomCode;
        private Long routingId;
        private String routingCode;
        private Long productionLineId;
        private String productionLineCode;
        private String productionLineName;
        private BigDecimal plannedQuantity;
        private BigDecimal completedQuantity;
        private BigDecimal scrapQuantity;
        private WorkOrderStatus status;
        private Integer priority;
        private LocalDateTime plannedStartTime;
        private LocalDateTime plannedEndTime;
        private LocalDateTime actualStartTime;
        private LocalDateTime actualEndTime;
        private String notes;
        private LocalDateTime createdAt;
        private List<OperationResponse> operations;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class StartOperationRequest {
        @NotBlank private String operatorName;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ConsumeMaterialRequest {
        @NotBlank private String lotNumber;
        @NotNull @DecimalMin("0.0001") private BigDecimal quantity;
        @NotBlank private String consumedBy;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class MaterialConsumptionResponse {
        private Long id;
        private Long workOrderId;
        private String workOrderCode;
        private Long workOrderOperationId;
        private String operationName;
        private Long materialLotId;
        private String lotNumber;
        private String productCode;
        private String productName;
        private BigDecimal quantityConsumed;
        private String consumedBy;
        private LocalDateTime consumedAt;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ReportProductionRequest {
        @NotNull @DecimalMin("0.0") private BigDecimal goodQuantity;
        @NotNull @DecimalMin("0.0") private BigDecimal scrapQuantity;
        private String scrapReason;
        @NotBlank private String operatorName;
        private LocalDateTime loggedAt;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ProductionLogResponse {
        private Long id;
        private Long workOrderOperationId;
        private Long workCenterId;
        private String workCenterCode;
        private String operatorName;
        private BigDecimal goodQuantity;
        private BigDecimal scrapQuantity;
        private String scrapReason;
        private LocalDateTime loggedAt;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CompleteOperationResponse {
        private OperationResponse completedOperation;
        private OperationResponse nextOperation;
        private WorkOrderStatus workOrderStatus;
        private String producedFinishedGoodLotNumber;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class WorkOrderActionRequest {
        private String reason;
    }
}
