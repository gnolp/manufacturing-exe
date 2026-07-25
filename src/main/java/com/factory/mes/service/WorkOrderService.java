package com.factory.mes.service;

import com.factory.mes.common.BusinessException;
import com.factory.mes.dto.MasterDataDtos.BomAvailabilityResponse;
import com.factory.mes.dto.MasterDataDtos.MaterialRequirementCheck;
import com.factory.mes.dto.WorkOrderDtos.*;
import com.factory.mes.entity.*;
import com.factory.mes.entity.enums.OperationStatus;
import com.factory.mes.entity.enums.ProductType;
import com.factory.mes.entity.enums.WorkOrderStatus;
import com.factory.mes.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class WorkOrderService {

    private final WorkOrderRepository workOrderRepository;
    private final WorkOrderOperationRepository operationRepository;
    private final ProductRepository productRepository;
    private final BomHeaderRepository bomHeaderRepository;
    private final RoutingRepository routingRepository;
    private final ProductionLineRepository lineRepository;
    private final InventoryLotService inventoryLotService;

    @Transactional
    public WorkOrderResponse createWorkOrder(CreateWorkOrderRequest req) {
        if (workOrderRepository.existsByCode(req.getCode())) {
            throw BusinessException.conflict("Mã Lệnh sản xuất đã tồn tại: " + req.getCode());
        }
        Product product = productRepository.findById(req.getProductId())
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy sản phẩm ID=" + req.getProductId()));
        if (product.getProductType() == ProductType.RAW_MATERIAL) {
            throw new BusinessException("Không thể tạo Lệnh sản xuất cho nguyên vật liệu thô (RAW_MATERIAL).");
        }
        BomHeader bom = bomHeaderRepository.findById(req.getBomHeaderId())
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy BOM ID=" + req.getBomHeaderId()));
        if (!Boolean.TRUE.equals(bom.getActive())) {
            throw new BusinessException("BOM đã ngừng kích hoạt: " + bom.getCode());
        }
        Routing routing = routingRepository.findById(req.getRoutingId())
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy Routing ID=" + req.getRoutingId()));
        if (!Boolean.TRUE.equals(routing.getActive())) {
            throw new BusinessException("Routing đã ngừng kích hoạt: " + routing.getCode());
        }
        ProductionLine line = lineRepository.findById(req.getProductionLineId())
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy dây chuyền ID=" + req.getProductionLineId()));

        WorkOrder wo = WorkOrder.builder()
                .code(req.getCode().trim())
                .product(product)
                .bomHeader(bom)
                .routing(routing)
                .productionLine(line)
                .plannedQuantity(req.getPlannedQuantity())
                .priority(req.getPriority() != null ? req.getPriority() : 3)
                .plannedStartTime(req.getPlannedStartTime())
                .plannedEndTime(req.getPlannedEndTime())
                .notes(req.getNotes())
                .status(WorkOrderStatus.PLANNED)
                .build();
        return toWorkOrderResponse(workOrderRepository.save(wo), List.of());
    }

    @Transactional
    public WorkOrderResponse releaseWorkOrder(Long workOrderId, boolean allowPartialMaterial) {
        WorkOrder wo = workOrderRepository.findById(workOrderId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy Work Order ID=" + workOrderId));
        if (wo.getStatus() != WorkOrderStatus.PLANNED) {
            throw new BusinessException("Chỉ có thể phát hành Work Order ở trạng thái PLANNED. Hiện tại: " + wo.getStatus());
        }

        BomAvailabilityResponse availability = inventoryLotService.checkBomAvailability(
                wo.getBomHeader().getId(), wo.getPlannedQuantity());
        if (!availability.isAllSufficient() && !allowPartialMaterial) {
            String missing = availability.getRequirements().stream()
                    .filter(r -> !r.isSufficient())
                    .map(r -> r.getComponentProductCode() + " (thiếu " + r.getShortageQuantity() + " " + r.getUom() + ")")
                    .collect(Collectors.joining(", "));
            throw new BusinessException("Không đủ tồn kho NVL theo BOM để phát hành lệnh: " + missing);
        }

        List<RoutingStep> steps = wo.getRouting().getSteps().stream()
                .sorted(Comparator.comparing(RoutingStep::getSequenceOrder))
                .toList();
        if (steps.isEmpty()) {
            throw new BusinessException("Routing " + wo.getRouting().getCode() + " chưa có bước công đoạn nào.");
        }

        for (int i = 0; i < steps.size(); i++) {
            RoutingStep step = steps.get(i);
            WorkOrderOperation op = WorkOrderOperation.builder()
                    .workOrder(wo)
                    .sequenceOrder(step.getSequenceOrder())
                    .operationName(step.getOperationName())
                    .workCenter(step.getWorkCenter())
                    .targetQuantity(wo.getPlannedQuantity())
                    .qcRequired(step.getQcRequired())
                    .status(i == 0 ? OperationStatus.READY : OperationStatus.PENDING)
                    .build();
            operationRepository.save(op);
        }

        wo.setStatus(WorkOrderStatus.RELEASED);
        workOrderRepository.save(wo);
        List<WorkOrderOperation> ops = operationRepository.findByWorkOrderIdOrderBySequenceOrderAsc(wo.getId());
        return toWorkOrderResponse(wo, ops);
    }

    @Transactional
    public WorkOrderResponse holdWorkOrder(Long workOrderId, String reason) {
        WorkOrder wo = workOrderRepository.findById(workOrderId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy Work Order ID=" + workOrderId));
        if (wo.getStatus() == WorkOrderStatus.COMPLETED || wo.getStatus() == WorkOrderStatus.CANCELLED) {
            throw new BusinessException("Không thể tạm dừng Work Order đã hoàn tất hoặc đã hủy.");
        }
        wo.setStatus(WorkOrderStatus.ON_HOLD);
        if (reason != null && !reason.isBlank()) {
            wo.setNotes((wo.getNotes() != null ? wo.getNotes() + " | " : "") + "HOLD: " + reason);
        }
        workOrderRepository.save(wo);
        return getWorkOrder(wo.getId());
    }

    @Transactional
    public WorkOrderResponse resumeWorkOrder(Long workOrderId, String reason) {
        WorkOrder wo = workOrderRepository.findById(workOrderId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy Work Order ID=" + workOrderId));
        if (wo.getStatus() != WorkOrderStatus.ON_HOLD) {
            throw new BusinessException("Chỉ có thể tiếp tục Work Order đang ở trạng thái ON_HOLD.");
        }
        List<WorkOrderOperation> ops = operationRepository.findByWorkOrderIdOrderBySequenceOrderAsc(wo.getId());
        boolean anyStarted = ops.stream().anyMatch(o -> o.getStartedAt() != null);
        wo.setStatus(anyStarted ? WorkOrderStatus.IN_PROGRESS : WorkOrderStatus.RELEASED);
        if (reason != null && !reason.isBlank()) {
            wo.setNotes((wo.getNotes() != null ? wo.getNotes() + " | " : "") + "RESUME: " + reason);
        }
        workOrderRepository.save(wo);
        return toWorkOrderResponse(wo, ops);
    }

    @Transactional
    public WorkOrderResponse cancelWorkOrder(Long workOrderId, String reason) {
        WorkOrder wo = workOrderRepository.findById(workOrderId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy Work Order ID=" + workOrderId));
        if (wo.getStatus() != WorkOrderStatus.PLANNED && wo.getStatus() != WorkOrderStatus.RELEASED) {
            throw new BusinessException("Chỉ có thể hủy Work Order ở trạng thái PLANNED hoặc RELEASED.");
        }
        wo.setStatus(WorkOrderStatus.CANCELLED);
        if (reason != null && !reason.isBlank()) {
            wo.setNotes((wo.getNotes() != null ? wo.getNotes() + " | " : "") + "CANCEL: " + reason);
        }
        workOrderRepository.save(wo);
        return getWorkOrder(wo.getId());
    }

    @Transactional(readOnly = true)
    public List<WorkOrderResponse> listWorkOrders(WorkOrderStatus status) {
        List<WorkOrder> list = status != null ? workOrderRepository.findByStatus(status) : workOrderRepository.findAll();
        return list.stream()
                .sorted(Comparator.comparing(WorkOrder::getId).reversed())
                .map(wo -> toWorkOrderResponse(wo, operationRepository.findByWorkOrderIdOrderBySequenceOrderAsc(wo.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public WorkOrderResponse getWorkOrder(Long id) {
        WorkOrder wo = workOrderRepository.findById(id)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy Work Order ID=" + id));
        return toWorkOrderResponse(wo, operationRepository.findByWorkOrderIdOrderBySequenceOrderAsc(id));
    }

    public OperationResponse toOperationResponse(WorkOrderOperation op) {
        return OperationResponse.builder()
                .id(op.getId())
                .workOrderId(op.getWorkOrder().getId())
                .workOrderCode(op.getWorkOrder().getCode())
                .sequenceOrder(op.getSequenceOrder())
                .operationName(op.getOperationName())
                .workCenterId(op.getWorkCenter().getId())
                .workCenterCode(op.getWorkCenter().getCode())
                .workCenterName(op.getWorkCenter().getName())
                .status(op.getStatus())
                .targetQuantity(op.getTargetQuantity())
                .completedQuantity(op.getCompletedQuantity())
                .scrapQuantity(op.getScrapQuantity())
                .qcRequired(op.getQcRequired())
                .operatorName(op.getOperatorName())
                .startedAt(op.getStartedAt())
                .completedAt(op.getCompletedAt())
                .build();
    }

    public WorkOrderResponse toWorkOrderResponse(WorkOrder wo, List<WorkOrderOperation> ops) {
        return WorkOrderResponse.builder()
                .id(wo.getId())
                .code(wo.getCode())
                .productId(wo.getProduct().getId())
                .productCode(wo.getProduct().getCode())
                .productName(wo.getProduct().getName())
                .uom(wo.getProduct().getUom())
                .bomHeaderId(wo.getBomHeader().getId())
                .bomCode(wo.getBomHeader().getCode())
                .routingId(wo.getRouting().getId())
                .routingCode(wo.getRouting().getCode())
                .productionLineId(wo.getProductionLine().getId())
                .productionLineCode(wo.getProductionLine().getCode())
                .productionLineName(wo.getProductionLine().getName())
                .plannedQuantity(wo.getPlannedQuantity())
                .completedQuantity(wo.getCompletedQuantity())
                .scrapQuantity(wo.getScrapQuantity())
                .status(wo.getStatus())
                .priority(wo.getPriority())
                .plannedStartTime(wo.getPlannedStartTime())
                .plannedEndTime(wo.getPlannedEndTime())
                .actualStartTime(wo.getActualStartTime())
                .actualEndTime(wo.getActualEndTime())
                .notes(wo.getNotes())
                .createdAt(wo.getCreatedAt())
                .operations(ops.stream().map(this::toOperationResponse).toList())
                .build();
    }
}
