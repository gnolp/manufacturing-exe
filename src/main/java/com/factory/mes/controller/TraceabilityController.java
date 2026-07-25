package com.factory.mes.controller;

import com.factory.mes.common.ApiResponse;
import com.factory.mes.dto.TraceabilityDtos.*;
import com.factory.mes.service.TraceabilityDashboardService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "7. Traceability & Dashboard", description = "Truy xuất nguồn gốc 2 chiều & KPI tổng quan nhà xưởng")
public class TraceabilityController {

    private final TraceabilityDashboardService traceabilityDashboardService;

    @GetMapping("/traceability/backward/{lotNumber}")
    public ApiResponse<BackwardTraceResponse> traceBackward(@PathVariable String lotNumber) {
        return ApiResponse.ok(traceabilityDashboardService.traceBackwardByLot(lotNumber));
    }

    @GetMapping("/traceability/forward/{lotNumber}")
    public ApiResponse<ForwardTraceResponse> traceForward(@PathVariable String lotNumber) {
        return ApiResponse.ok(traceabilityDashboardService.traceForwardByMaterialLot(lotNumber));
    }

    @GetMapping("/dashboard/overview")
    public ApiResponse<DashboardOverviewResponse> getDashboardOverview() {
        return ApiResponse.ok(traceabilityDashboardService.getDashboardOverview());
    }
}
