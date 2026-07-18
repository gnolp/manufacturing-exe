package com.factory.mes.dto;

import com.factory.mes.entity.enums.DowntimeType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class EquipmentDtos {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ReportDowntimeRequest {
        @NotNull private Long workCenterId;
        @NotNull private DowntimeType downtimeType;
        @NotBlank private String reasonCode;
        private String description;
        private LocalDateTime startTime;
        @NotBlank private String reportedBy;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ResolveDowntimeRequest {
        private LocalDateTime endTime;
        private String description;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class DowntimeResponse {
        private Long id;
        private Long workCenterId;
        private String workCenterCode;
        private String workCenterName;
        private DowntimeType downtimeType;
        private String reasonCode;
        private String description;
        private LocalDateTime startTime;
        private LocalDateTime endTime;
        private BigDecimal durationMinutes;
        private String reportedBy;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class OeeReportResponse {
        private Long workCenterId;
        private String workCenterCode;
        private String workCenterName;
        private LocalDateTime fromTime;
        private LocalDateTime toTime;
        private BigDecimal plannedWindowMinutes;
        private BigDecimal plannedDowntimeMinutes;
        private BigDecimal unplannedDowntimeMinutes;
        private BigDecimal runTimeMinutes;
        private BigDecimal idealCycleTimeSeconds;
        private BigDecimal goodQuantity;
        private BigDecimal scrapQuantity;
        private BigDecimal totalQuantity;
        private BigDecimal availabilityPercent;
        private BigDecimal performancePercent;
        private BigDecimal qualityPercent;
        private BigDecimal oeePercent;
    }
}
