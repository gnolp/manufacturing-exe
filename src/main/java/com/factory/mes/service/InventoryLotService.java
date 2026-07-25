package com.factory.mes.service;

import com.factory.mes.common.BusinessException;
import com.factory.mes.dto.MasterDataDtos.*;
import com.factory.mes.entity.BomHeader;
import com.factory.mes.entity.BomItem;
import com.factory.mes.entity.MaterialLot;
import com.factory.mes.entity.Product;
import com.factory.mes.entity.enums.LotStatus;
import com.factory.mes.repository.BomHeaderRepository;
import com.factory.mes.repository.MaterialLotRepository;
import com.factory.mes.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class InventoryLotService {

    private final MaterialLotRepository lotRepository;
    private final ProductRepository productRepository;
    private final BomHeaderRepository bomHeaderRepository;

    @Transactional
    public MaterialLotResponse receiveLot(ReceiveLotRequest req) {
        if (lotRepository.existsByLotNumber(req.getLotNumber())) {
            throw BusinessException.conflict("Mã lô đã tồn tại: " + req.getLotNumber());
        }
        Product product = productRepository.findById(req.getProductId())
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy vật tư/sản phẩm ID=" + req.getProductId()));
        MaterialLot lot = MaterialLot.builder()
                .lotNumber(req.getLotNumber().trim())
                .product(product)
                .initialQuantity(req.getQuantity())
                .remainingQuantity(req.getQuantity())
                .supplierName(req.getSupplierName())
                .status(LotStatus.AVAILABLE)
                .expiryDate(req.getExpiryDate())
                .build();
        return toLotResponse(lotRepository.save(lot));
    }

    @Transactional(readOnly = true)
    public List<MaterialLotResponse> listLots(Long productId, LotStatus status) {
        List<MaterialLot> lots;
        if (productId != null && status != null) {
            lots = lotRepository.findByProductIdAndStatus(productId, status);
        } else if (productId != null) {
            lots = lotRepository.findByProductId(productId);
        } else if (status != null) {
            lots = lotRepository.findByStatus(status);
        } else {
            lots = lotRepository.findAll();
        }
        return lots.stream().map(this::toLotResponse).toList();
    }

    @Transactional(readOnly = true)
    public BomAvailabilityResponse checkBomAvailability(Long bomId, BigDecimal plannedQty) {
        if (plannedQty == null || plannedQty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Số lượng kế hoạch phải lớn hơn 0.");
        }
        BomHeader bom = bomHeaderRepository.findById(bomId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy BOM ID=" + bomId));
        List<MaterialRequirementCheck> checks = new ArrayList<>();
        boolean allSufficient = true;
        for (BomItem item : bom.getItems()) {
            BigDecimal scrapMultiplier = BigDecimal.ONE.add(
                    item.getScrapRatePercent().divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP));
            BigDecimal required = plannedQty
                    .multiply(item.getQuantityPerUnit())
                    .multiply(scrapMultiplier)
                    .setScale(4, RoundingMode.HALF_UP);
            BigDecimal available = lotRepository.sumRemainingByProductIdAndStatus(
                    item.getComponentProduct().getId(), LotStatus.AVAILABLE);
            BigDecimal shortage = required.subtract(available).max(BigDecimal.ZERO);
            boolean sufficient = shortage.compareTo(BigDecimal.ZERO) == 0;
            if (!sufficient) {
                allSufficient = false;
            }
            checks.add(MaterialRequirementCheck.builder()
                    .componentProductId(item.getComponentProduct().getId())
                    .componentProductCode(item.getComponentProduct().getCode())
                    .componentProductName(item.getComponentProduct().getName())
                    .uom(item.getComponentProduct().getUom())
                    .requiredQuantity(required)
                    .availableQuantity(available)
                    .shortageQuantity(shortage)
                    .sufficient(sufficient)
                    .build());
        }
        return BomAvailabilityResponse.builder()
                .bomId(bom.getId())
                .bomCode(bom.getCode())
                .plannedQuantity(plannedQty)
                .allSufficient(allSufficient)
                .requirements(checks)
                .build();
    }

    public MaterialLotResponse toLotResponse(MaterialLot l) {
        return MaterialLotResponse.builder()
                .id(l.getId())
                .lotNumber(l.getLotNumber())
                .productId(l.getProduct().getId())
                .productCode(l.getProduct().getCode())
                .productName(l.getProduct().getName())
                .productType(l.getProduct().getProductType())
                .uom(l.getProduct().getUom())
                .initialQuantity(l.getInitialQuantity())
                .remainingQuantity(l.getRemainingQuantity())
                .supplierName(l.getSupplierName())
                .status(l.getStatus())
                .producedByWorkOrderId(l.getProducedByWorkOrder() != null ? l.getProducedByWorkOrder().getId() : null)
                .producedByWorkOrderCode(l.getProducedByWorkOrder() != null ? l.getProducedByWorkOrder().getCode() : null)
                .receivedAt(l.getReceivedAt())
                .expiryDate(l.getExpiryDate())
                .build();
    }
}
