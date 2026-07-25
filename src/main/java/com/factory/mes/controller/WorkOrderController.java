package com.factory.mes.controller;

import com.factory.mes.common.ApiResponse;
import com.factory.mes.dto.WorkOrderDtos.*;
import com.factory.mes.entity.enums.WorkOrderStatus;
import com.factory.mes.service.WorkOrderService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/work-orders")
@RequiredArgsConstructor
@Tag(name = "3. Work Order", description = "Vòng đời Lệnh sản xuất (PLANNED -> RELEASED -> IN_PROGRESS -> COMPLETED)")
public class WorkOrderController {

    private final WorkOrderService workOrderService;

    @GetMapping
    public ApiResponse<List<WorkOrderResponse>> list(@RequestParam(required = false) WorkOrderStatus status) {
        return ApiResponse.ok(workOrderService.listWorkOrders(status));
    }

    @GetMapping("/{id}")
    public ApiResponse<WorkOrderResponse> get(@PathVariable Long id) {
        return ApiResponse.ok(workOrderService.getWorkOrder(id));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<WorkOrderResponse>> create(@Valid @RequestBody CreateWorkOrderRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Tạo Lệnh sản xuất thành công", workOrderService.createWorkOrder(req)));
    }

    @PostMapping("/{id}/release")
    public ApiResponse<WorkOrderResponse> release(
            @PathVariable Long id,
            @RequestParam(defaultValue = "false") boolean allowPartialMaterial) {
        return ApiResponse.ok("Đã phát hành Lệnh sản xuất xuống xưởng", workOrderService.releaseWorkOrder(id, allowPartialMaterial));
    }

    @PostMapping("/{id}/hold")
    public ApiResponse<WorkOrderResponse> hold(
            @PathVariable Long id,
            @RequestBody(required = false) WorkOrderActionRequest req) {
        return ApiResponse.ok("Đã tạm dừng Lệnh sản xuất", workOrderService.holdWorkOrder(id, req != null ? req.getReason() : null));
    }

    @PostMapping("/{id}/resume")
    public ApiResponse<WorkOrderResponse> resume(
            @PathVariable Long id,
            @RequestBody(required = false) WorkOrderActionRequest req) {
        return ApiResponse.ok("Đã mở lại Lệnh sản xuất", workOrderService.resumeWorkOrder(id, req != null ? req.getReason() : null));
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<WorkOrderResponse> cancel(
            @PathVariable Long id,
            @RequestBody(required = false) WorkOrderActionRequest req) {
        return ApiResponse.ok("Đã hủy Lệnh sản xuất", workOrderService.cancelWorkOrder(id, req != null ? req.getReason() : null));
    }
}
