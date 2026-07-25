package com.factory.mes.controller;

import com.factory.mes.common.ApiResponse;
import com.factory.mes.dto.QualityDtos.*;
import com.factory.mes.service.QualityService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/quality")
@RequiredArgsConstructor
@Tag(name = "5. Quality & NCR", description = "Kiểm soát chất lượng IQC/IPQC/FQC, báo cáo NCR & khóa/mở khóa")
public class QualityController {

    private final QualityService qualityService;

    @GetMapping("/inspections")
    public ApiResponse<List<QualityInspectionResponse>> listInspections() {
        return ApiResponse.ok(qualityService.listInspections());
    }

    @PostMapping("/inspections")
    public ResponseEntity<ApiResponse<QualityInspectionResponse>> createInspection(
            @Valid @RequestBody CreateInspectionRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Đã tạo phiếu kiểm tra chất lượng", qualityService.createInspection(req)));
    }

    @PostMapping("/inspections/{id}/resolve-hold")
    public ApiResponse<QualityInspectionResponse> resolveHold(
            @PathVariable Long id,
            @Valid @RequestBody ResolveHoldRequest req) {
        return ApiResponse.ok("Đã xử lý NCR và mở khóa", qualityService.resolveHold(id, req));
    }
}
