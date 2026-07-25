package com.factory.mes.controller;

import com.factory.mes.common.ApiResponse;
import com.factory.mes.dto.MasterDataDtos.*;
import com.factory.mes.entity.enums.LotStatus;
import com.factory.mes.service.InventoryLotService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/inventory/lots")
@RequiredArgsConstructor
@Tag(name = "2. Inventory Lot", description = "Quản lý tồn kho theo Lô & Kiểm tra định mức BOM")
public class InventoryLotController {

    private final InventoryLotService inventoryLotService;

    @GetMapping
    public ApiResponse<List<MaterialLotResponse>> listLots(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) LotStatus status) {
        return ApiResponse.ok(inventoryLotService.listLots(productId, status));
    }

    @PostMapping("/receive")
    public ResponseEntity<ApiResponse<MaterialLotResponse>> receiveLot(@Valid @RequestBody ReceiveLotRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Nhập kho lô NVL thành công", inventoryLotService.receiveLot(req)));
    }

    @GetMapping("/availability")
    public ApiResponse<BomAvailabilityResponse> checkAvailability(
            @RequestParam Long bomId,
            @RequestParam BigDecimal plannedQty) {
        return ApiResponse.ok(inventoryLotService.checkBomAvailability(bomId, plannedQty));
    }
}
