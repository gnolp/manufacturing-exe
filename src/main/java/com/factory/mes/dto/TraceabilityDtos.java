package com.factory.mes.dto;

import com.factory.mes.entity.enums.LotStatus;
import com.factory.mes.entity.enums.WorkOrderStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class TraceabilityDtos {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class BackwardTraceResponse {
        private String finishedGoodLotNumber;
        private String productCode;
        private String productName;
        private BigDecimal lotQuantity;
        private LotStatus lotStatus;
        private String workOrderCode;
        private WorkOrderStatus workOrderStatus;
        private String productionLineCode;
        private LocalDateTime actualStartTime;
        private LocalDateTime actualEndTime;
        private List<WorkOrderDtos.OperationResponse> operations;
        private List<ConsumedLotSummary> consumedMaterialLots;
        private List<QualityDtos.QualityInspectionResponse> qualityInspections;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ConsumedLotSummary {
        private String lotNumber;
        private String productCode;
        private String productName;
        private String supplierName;
        private BigDecimal quantityConsumed;
        private String operationName;
        private String consumedBy;
        private LocalDateTime consumedAt;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ForwardTraceResponse {
        private String materialLotNumber;
        private String productCode;
        private String productName;
        private String supplierName;
        private BigDecimal initialQuantity;
        private BigDecimal remainingQuantity;
        private LotStatus lotStatus;
        private List<AffectedWorkOrderSummary> affectedWorkOrders;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class AffectedWorkOrderSummary {
        private String workOrderCode;
        private String finishedProductCode;
        private String finishedProductName;
        private WorkOrderStatus workOrderStatus;
        private BigDecimal quantityConsumedFromLot;
        private List<String> producedFinishedGoodLots;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class DashboardOverviewResponse {
        private long totalWorkOrders;
        private long plannedWorkOrders;
        private long releasedWorkOrders;
        private long inProgressWorkOrders;
        private long onHoldWorkOrders;
        private long completedWorkOrders;
        private long totalWorkCenters;
        private long runningWorkCenters;
        private long idleWorkCenters;
        private long downWorkCenters;
        private long maintenanceWorkCenters;
        private long openHolds;
        private long totalNcr;
        private BigDecimal totalGoodOutput;
        private BigDecimal totalScrapOutput;
        private BigDecimal averageOeePercent;
        private List<EquipmentDtos.OeeReportResponse> workCenterOeeList;
    }
}
