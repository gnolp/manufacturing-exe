package com.factory.mes.controller;

import com.factory.mes.common.ApiResponse;
import com.factory.mes.dto.MasterDataDtos.*;
import com.factory.mes.service.MasterDataService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/master")
@RequiredArgsConstructor
@Tag(name = "1. Master Data", description = "Sản phẩm, Dây chuyền, Trạm máy, BOM, Routing")
public class MasterDataController {

    private final MasterDataService masterDataService;

    @GetMapping("/products")
    public ApiResponse<List<ProductResponse>> listProducts() {
        return ApiResponse.ok(masterDataService.listProducts());
    }

    @PostMapping("/products")
    public ResponseEntity<ApiResponse<ProductResponse>> createProduct(@Valid @RequestBody CreateProductRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Tạo sản phẩm thành công", masterDataService.createProduct(req)));
    }

    @GetMapping("/lines")
    public ApiResponse<List<LineResponse>> listLines() {
        return ApiResponse.ok(masterDataService.listLines());
    }

    @PostMapping("/lines")
    public ResponseEntity<ApiResponse<LineResponse>> createLine(@Valid @RequestBody CreateLineRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Tạo dây chuyền thành công", masterDataService.createLine(req)));
    }

    @GetMapping("/work-centers")
    public ApiResponse<List<WorkCenterResponse>> listWorkCenters() {
        return ApiResponse.ok(masterDataService.listWorkCenters());
    }

    @PostMapping("/work-centers")
    public ResponseEntity<ApiResponse<WorkCenterResponse>> createWorkCenter(@Valid @RequestBody CreateWorkCenterRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Tạo trạm máy thành công", masterDataService.createWorkCenter(req)));
    }

    @GetMapping("/boms")
    public ApiResponse<List<BomResponse>> listBoms() {
        return ApiResponse.ok(masterDataService.listBoms());
    }

    @PostMapping("/boms")
    public ResponseEntity<ApiResponse<BomResponse>> createBom(@Valid @RequestBody CreateBomRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Tạo định mức BOM thành công", masterDataService.createBom(req)));
    }

    @GetMapping("/routings")
    public ApiResponse<List<RoutingResponse>> listRoutings() {
        return ApiResponse.ok(masterDataService.listRoutings());
    }

    @PostMapping("/routings")
    public ResponseEntity<ApiResponse<RoutingResponse>> createRouting(@Valid @RequestBody CreateRoutingRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Tạo quy trình Routing thành công", masterDataService.createRouting(req)));
    }
}
