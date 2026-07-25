package com.factory.mes.controller;

import com.factory.mes.common.ApiResponse;
import com.factory.mes.dto.EquipmentDtos.*;
import com.factory.mes.service.EquipmentOeeService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/equipment")
@RequiredArgsConstructor
@Tag(name = "6. Equipment, Downtime & OEE", description = "Báo dừng máy, khôi phục máy và tính toán chỉ số OEE")
public class EquipmentOeeController {

    private final EquipmentOeeService equipmentOeeService;

    @GetMapping("/downtimes")
    public ApiResponse<List<DowntimeResponse>> listDowntimes(
            @RequestParam(required = false) Long workCenterId,
            @RequestParam(defaultValue = "false") boolean activeOnly) {
        return ApiResponse.ok(equipmentOeeService.listDowntimes(workCenterId, activeOnly));
    }

    @PostMapping("/downtimes/report")
    public ResponseEntity<ApiResponse<DowntimeResponse>> reportDowntime(@Valid @RequestBody ReportDowntimeRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Đã ghi nhận dừng máy", equipmentOeeService.reportDowntime(req)));
    }

    @PostMapping("/downtimes/{id}/resolve")
    public ApiResponse<DowntimeResponse> resolveDowntime(
            @PathVariable Long id,
            @RequestBody(required = false) ResolveDowntimeRequest req) {
        return ApiResponse.ok("Đã đóng sự cố và khôi phục máy về IDLE", equipmentOeeService.resolveDowntime(id, req));
    }

    @GetMapping("/oee/{workCenterId}")
    public ApiResponse<OeeReportResponse> getOee(
            @PathVariable Long workCenterId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(defaultValue = "480") BigDecimal plannedWindowMinutes) {
        return ApiResponse.ok(equipmentOeeService.calculateWorkCenterOee(workCenterId, from, to, plannedWindowMinutes));
    }
}
