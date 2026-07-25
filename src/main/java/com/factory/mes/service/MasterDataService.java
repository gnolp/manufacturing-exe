package com.factory.mes.service;

import com.factory.mes.common.BusinessException;
import com.factory.mes.dto.MasterDataDtos.*;
import com.factory.mes.entity.*;
import com.factory.mes.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MasterDataService {

    private final ProductRepository productRepository;
    private final ProductionLineRepository lineRepository;
    private final WorkCenterRepository workCenterRepository;
    private final BomHeaderRepository bomHeaderRepository;
    private final RoutingRepository routingRepository;

    @Transactional
    public ProductResponse createProduct(CreateProductRequest req) {
        if (productRepository.existsByCode(req.getCode())) {
            throw BusinessException.conflict("Mã sản phẩm đã tồn tại: " + req.getCode());
        }
        Product product = Product.builder()
                .code(req.getCode().trim())
                .name(req.getName().trim())
                .productType(req.getProductType())
                .uom(req.getUom().trim())
                .description(req.getDescription())
                .build();
        return toProductResponse(productRepository.save(product));
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> listProducts() {
        return productRepository.findAll().stream().map(this::toProductResponse).toList();
    }

    @Transactional
    public LineResponse createLine(CreateLineRequest req) {
        if (lineRepository.existsByCode(req.getCode())) {
            throw BusinessException.conflict("Mã dây chuyền đã tồn tại: " + req.getCode());
        }
        ProductionLine line = ProductionLine.builder()
                .code(req.getCode().trim())
                .name(req.getName().trim())
                .department(req.getDepartment())
                .build();
        return toLineResponse(lineRepository.save(line));
    }

    @Transactional(readOnly = true)
    public List<LineResponse> listLines() {
        return lineRepository.findAll().stream().map(this::toLineResponse).toList();
    }

    @Transactional
    public WorkCenterResponse createWorkCenter(CreateWorkCenterRequest req) {
        if (workCenterRepository.existsByCode(req.getCode())) {
            throw BusinessException.conflict("Mã trạm máy đã tồn tại: " + req.getCode());
        }
        ProductionLine line = lineRepository.findById(req.getProductionLineId())
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy dây chuyền ID=" + req.getProductionLineId()));
        WorkCenter wc = WorkCenter.builder()
                .code(req.getCode().trim())
                .name(req.getName().trim())
                .productionLine(line)
                .idealCycleTimeSeconds(req.getIdealCycleTimeSeconds())
                .build();
        return toWorkCenterResponse(workCenterRepository.save(wc));
    }

    @Transactional(readOnly = true)
    public List<WorkCenterResponse> listWorkCenters() {
        return workCenterRepository.findAll().stream().map(this::toWorkCenterResponse).toList();
    }

    @Transactional
    public BomResponse createBom(CreateBomRequest req) {
        if (bomHeaderRepository.existsByCode(req.getCode())) {
            throw BusinessException.conflict("Mã BOM đã tồn tại: " + req.getCode());
        }
        Product parent = productRepository.findById(req.getProductId())
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy sản phẩm cha ID=" + req.getProductId()));
        BomHeader header = BomHeader.builder()
                .code(req.getCode().trim())
                .product(parent)
                .revision(req.getRevision() != null && !req.getRevision().isBlank() ? req.getRevision() : "v1.0")
                .notes(req.getNotes())
                .build();
        for (BomItemRequest itemReq : req.getItems()) {
            Product comp = productRepository.findById(itemReq.getComponentProductId())
                    .orElseThrow(() -> BusinessException.notFound("Không tìm thấy NVL ID=" + itemReq.getComponentProductId()));
            if (comp.getId().equals(parent.getId())) {
                throw new BusinessException("BOM không được chứa chính sản phẩm cha làm nguyên vật liệu.");
            }
            header.getItems().add(BomItem.builder()
                    .bomHeader(header)
                    .componentProduct(comp)
                    .quantityPerUnit(itemReq.getQuantityPerUnit())
                    .scrapRatePercent(itemReq.getScrapRatePercent() != null ? itemReq.getScrapRatePercent() : BigDecimal.ZERO)
                    .build());
        }
        return toBomResponse(bomHeaderRepository.save(header));
    }

    @Transactional(readOnly = true)
    public List<BomResponse> listBoms() {
        return bomHeaderRepository.findAll().stream().map(this::toBomResponse).toList();
    }

    @Transactional
    public RoutingResponse createRouting(CreateRoutingRequest req) {
        if (routingRepository.existsByCode(req.getCode())) {
            throw BusinessException.conflict("Mã Routing đã tồn tại: " + req.getCode());
        }
        Product product = productRepository.findById(req.getProductId())
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy sản phẩm ID=" + req.getProductId()));
        Routing routing = Routing.builder()
                .code(req.getCode().trim())
                .product(product)
                .revision(req.getRevision() != null && !req.getRevision().isBlank() ? req.getRevision() : "v1.0")
                .description(req.getDescription())
                .build();
        for (RoutingStepRequest stepReq : req.getSteps()) {
            WorkCenter wc = workCenterRepository.findById(stepReq.getWorkCenterId())
                    .orElseThrow(() -> BusinessException.notFound("Không tìm thấy trạm máy ID=" + stepReq.getWorkCenterId()));
            routing.getSteps().add(RoutingStep.builder()
                    .routing(routing)
                    .sequenceOrder(stepReq.getSequenceOrder())
                    .operationName(stepReq.getOperationName().trim())
                    .workCenter(wc)
                    .standardMinutes(stepReq.getStandardMinutes() != null ? stepReq.getStandardMinutes() : BigDecimal.TEN)
                    .qcRequired(Boolean.TRUE.equals(stepReq.getQcRequired()))
                    .build());
        }
        return toRoutingResponse(routingRepository.save(routing));
    }

    @Transactional(readOnly = true)
    public List<RoutingResponse> listRoutings() {
        return routingRepository.findAll().stream().map(this::toRoutingResponse).toList();
    }

    public ProductResponse toProductResponse(Product p) {
        return ProductResponse.builder()
                .id(p.getId())
                .code(p.getCode())
                .name(p.getName())
                .productType(p.getProductType())
                .uom(p.getUom())
                .description(p.getDescription())
                .active(p.getActive())
                .createdAt(p.getCreatedAt())
                .build();
    }

    public LineResponse toLineResponse(ProductionLine l) {
        return LineResponse.builder()
                .id(l.getId())
                .code(l.getCode())
                .name(l.getName())
                .department(l.getDepartment())
                .active(l.getActive())
                .build();
    }

    public WorkCenterResponse toWorkCenterResponse(WorkCenter wc) {
        return WorkCenterResponse.builder()
                .id(wc.getId())
                .code(wc.getCode())
                .name(wc.getName())
                .productionLineId(wc.getProductionLine().getId())
                .productionLineCode(wc.getProductionLine().getCode())
                .productionLineName(wc.getProductionLine().getName())
                .status(wc.getStatus())
                .idealCycleTimeSeconds(wc.getIdealCycleTimeSeconds())
                .active(wc.getActive())
                .build();
    }

    public BomResponse toBomResponse(BomHeader b) {
        List<BomItemResponse> items = b.getItems().stream()
                .map(i -> BomItemResponse.builder()
                        .id(i.getId())
                        .componentProductId(i.getComponentProduct().getId())
                        .componentProductCode(i.getComponentProduct().getCode())
                        .componentProductName(i.getComponentProduct().getName())
                        .uom(i.getComponentProduct().getUom())
                        .quantityPerUnit(i.getQuantityPerUnit())
                        .scrapRatePercent(i.getScrapRatePercent())
                        .build())
                .toList();
        return BomResponse.builder()
                .id(b.getId())
                .code(b.getCode())
                .productId(b.getProduct().getId())
                .productCode(b.getProduct().getCode())
                .productName(b.getProduct().getName())
                .revision(b.getRevision())
                .active(b.getActive())
                .notes(b.getNotes())
                .items(items)
                .build();
    }

    public RoutingResponse toRoutingResponse(Routing r) {
        List<RoutingStepResponse> steps = r.getSteps().stream()
                .sorted(Comparator.comparing(RoutingStep::getSequenceOrder))
                .map(s -> RoutingStepResponse.builder()
                        .id(s.getId())
                        .sequenceOrder(s.getSequenceOrder())
                        .operationName(s.getOperationName())
                        .workCenterId(s.getWorkCenter().getId())
                        .workCenterCode(s.getWorkCenter().getCode())
                        .workCenterName(s.getWorkCenter().getName())
                        .standardMinutes(s.getStandardMinutes())
                        .qcRequired(s.getQcRequired())
                        .build())
                .toList();
        return RoutingResponse.builder()
                .id(r.getId())
                .code(r.getCode())
                .productId(r.getProduct().getId())
                .productCode(r.getProduct().getCode())
                .productName(r.getProduct().getName())
                .revision(r.getRevision())
                .active(r.getActive())
                .description(r.getDescription())
                .steps(steps)
                .build();
    }
}
