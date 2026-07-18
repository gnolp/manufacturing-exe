package com.factory.mes.dto;

import com.factory.mes.entity.enums.LotStatus;
import com.factory.mes.entity.enums.MachineStatus;
import com.factory.mes.entity.enums.ProductType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class MasterDataDtos {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CreateProductRequest {
        @NotBlank private String code;
        @NotBlank private String name;
        @NotNull private ProductType productType;
        @NotBlank private String uom;
        private String description;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ProductResponse {
        private Long id;
        private String code;
        private String name;
        private ProductType productType;
        private String uom;
        private String description;
        private Boolean active;
        private LocalDateTime createdAt;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CreateLineRequest {
        @NotBlank private String code;
        @NotBlank private String name;
        private String department;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class LineResponse {
        private Long id;
        private String code;
        private String name;
        private String department;
        private Boolean active;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CreateWorkCenterRequest {
        @NotBlank private String code;
        @NotBlank private String name;
        @NotNull private Long productionLineId;
        @NotNull @DecimalMin("0.1") private BigDecimal idealCycleTimeSeconds;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class WorkCenterResponse {
        private Long id;
        private String code;
        private String name;
        private Long productionLineId;
        private String productionLineCode;
        private String productionLineName;
        private MachineStatus status;
        private BigDecimal idealCycleTimeSeconds;
        private Boolean active;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class BomItemRequest {
        @NotNull private Long componentProductId;
        @NotNull @DecimalMin("0.0001") private BigDecimal quantityPerUnit;
        @DecimalMin("0.0") @DecimalMax("99.99") private BigDecimal scrapRatePercent;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CreateBomRequest {
        @NotBlank private String code;
        @NotNull private Long productId;
        private String revision;
        private String notes;
        @NotEmpty @Valid private List<BomItemRequest> items;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class BomItemResponse {
        private Long id;
        private Long componentProductId;
        private String componentProductCode;
        private String componentProductName;
        private String uom;
        private BigDecimal quantityPerUnit;
        private BigDecimal scrapRatePercent;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class BomResponse {
        private Long id;
        private String code;
        private Long productId;
        private String productCode;
        private String productName;
        private String revision;
        private Boolean active;
        private String notes;
        private List<BomItemResponse> items;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class RoutingStepRequest {
        @NotNull @Min(1) private Integer sequenceOrder;
        @NotBlank private String operationName;
        @NotNull private Long workCenterId;
        @DecimalMin("0.1") private BigDecimal standardMinutes;
        private Boolean qcRequired;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CreateRoutingRequest {
        @NotBlank private String code;
        @NotNull private Long productId;
        private String revision;
        private String description;
        @NotEmpty @Valid private List<RoutingStepRequest> steps;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class RoutingStepResponse {
        private Long id;
        private Integer sequenceOrder;
        private String operationName;
        private Long workCenterId;
        private String workCenterCode;
        private String workCenterName;
        private BigDecimal standardMinutes;
        private Boolean qcRequired;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class RoutingResponse {
        private Long id;
        private String code;
        private Long productId;
        private String productCode;
        private String productName;
        private String revision;
        private Boolean active;
        private String description;
        private List<RoutingStepResponse> steps;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ReceiveLotRequest {
        @NotBlank private String lotNumber;
        @NotNull private Long productId;
        @NotNull @DecimalMin("0.0001") private BigDecimal quantity;
        private String supplierName;
        private LocalDateTime expiryDate;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class MaterialLotResponse {
        private Long id;
        private String lotNumber;
        private Long productId;
        private String productCode;
        private String productName;
        private ProductType productType;
        private String uom;
        private BigDecimal initialQuantity;
        private BigDecimal remainingQuantity;
        private String supplierName;
        private LotStatus status;
        private Long producedByWorkOrderId;
        private String producedByWorkOrderCode;
        private LocalDateTime receivedAt;
        private LocalDateTime expiryDate;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class MaterialRequirementCheck {
        private Long componentProductId;
        private String componentProductCode;
        private String componentProductName;
        private String uom;
        private BigDecimal requiredQuantity;
        private BigDecimal availableQuantity;
        private BigDecimal shortageQuantity;
        private boolean sufficient;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class BomAvailabilityResponse {
        private Long bomId;
        private String bomCode;
        private BigDecimal plannedQuantity;
        private boolean allSufficient;
        private List<MaterialRequirementCheck> requirements;
    }
}
