package com.factory.mes.controller;

import com.factory.mes.common.ApiResponse;
import com.factory.mes.dto.WorkOrderDtos.*;
import com.factory.mes.service.ShopFloorExecutionService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/shop-floor")
@RequiredArgsConstructor
@Tag(name = "4. Shop-floor Execution", description = "Thực thi công đoạn tại trạm máy, tiêu hao NVL, báo cáo sản lượng")
public class ShopFloorController {

    private final ShopFloorExecutionService executionService;

    @PostMapping("/operations/{operationId}/start")
    public ApiResponse<OperationResponse> startOperation(
            @PathVariable Long operationId,
            @Valid @RequestBody StartOperationRequest req) {
        return ApiResponse.ok("Đã bắt đầu công đoạn", executionService.startOperation(operationId, req));
    }

    @PostMapping("/operations/{operationId}/consume-material")
    public ApiResponse<MaterialConsumptionResponse> consumeMaterial(
            @PathVariable Long operationId,
            @Valid @RequestBody ConsumeMaterialRequest req) {
        return ApiResponse.ok("Đã tiêu hao lô nguyên vật liệu", executionService.consumeMaterial(operationId, req));
    }

    @PostMapping("/operations/{operationId}/report-production")
    public ApiResponse<ProductionLogResponse> reportProduction(
            @PathVariable Long operationId,
            @Valid @RequestBody ReportProductionRequest req) {
        return ApiResponse.ok("Đã ghi nhận sản lượng", executionService.reportProduction(operationId, req));
    }

    @PostMapping("/operations/{operationId}/complete")
    public ApiResponse<CompleteOperationResponse> completeOperation(@PathVariable Long operationId) {
        return ApiResponse.ok("Đã hoàn tất công đoạn", executionService.completeOperation(operationId));
    }
}
