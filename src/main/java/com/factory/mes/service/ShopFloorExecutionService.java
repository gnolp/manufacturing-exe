package com.factory.mes.service;

import com.factory.mes.common.BusinessException;
import com.factory.mes.dto.WorkOrderDtos.*;
import com.factory.mes.entity.*;
import com.factory.mes.entity.enums.*;
import com.factory.mes.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ShopFloorExecutionService {

    private final WorkOrderOperationRepository operationRepository;
    private final WorkOrderRepository workOrderRepository;
    private final WorkCenterRepository workCenterRepository;
    private final MaterialLotRepository lotRepository;
    private final MaterialConsumptionRepository consumptionRepository;
    private final ProductionLogRepository productionLogRepository;
    private final WorkOrderService workOrderService;

    @Transactional
    public OperationResponse startOperation(Long operationId, StartOperationRequest req) {
        WorkOrderOperation op = getOperation(operationId);
        WorkOrder wo = op.getWorkOrder();
        WorkCenter wc = op.getWorkCenter();

        if (wo.getStatus() == WorkOrderStatus.ON_HOLD || wo.getStatus() == WorkOrderStatus.CANCELLED
                || wo.getStatus() == WorkOrderStatus.COMPLETED || wo.getStatus() == WorkOrderStatus.PLANNED) {
            throw new BusinessException("Không thể bắt đầu công đoạn khi Work Order đang ở trạng thái: " + wo.getStatus());
        }
        if (op.getStatus() != OperationStatus.READY && op.getStatus() != OperationStatus.IN_PROGRESS) {
            throw new BusinessException("Công đoạn chưa sẵn sàng để bắt đầu. Trạng thái hiện tại: " + op.getStatus());
        }
        if (wc.getStatus() == MachineStatus.DOWN || wc.getStatus() == MachineStatus.MAINTENANCE) {
            throw new BusinessException("Trạm máy " + wc.getCode() + " đang ở trạng thái " + wc.getStatus()
                    + ". Vui lòng xử lý sự cố dừng máy trước khi sản xuất.");
        }

        LocalDateTime now = LocalDateTime.now();
        wc.setStatus(MachineStatus.RUNNING);
        workCenterRepository.save(wc);

        op.setStatus(OperationStatus.IN_PROGRESS);
        op.setOperatorName(req.getOperatorName().trim());
        if (op.getStartedAt() == null) {
            op.setStartedAt(now);
        }
        operationRepository.save(op);

        if (wo.getStatus() == WorkOrderStatus.RELEASED) {
            wo.setStatus(WorkOrderStatus.IN_PROGRESS);
            if (wo.getActualStartTime() == null) {
                wo.setActualStartTime(now);
            }
            workOrderRepository.save(wo);
        }
        return workOrderService.toOperationResponse(op);
    }

    @Transactional
    public MaterialConsumptionResponse consumeMaterial(Long operationId, ConsumeMaterialRequest req) {
        WorkOrderOperation op = getOperation(operationId);
        WorkOrder wo = op.getWorkOrder();
        if (wo.getStatus() == WorkOrderStatus.ON_HOLD || wo.getStatus() == WorkOrderStatus.CANCELLED
                || wo.getStatus() == WorkOrderStatus.COMPLETED) {
            throw new BusinessException("Không thể xuất NVL khi Work Order đang ở trạng thái: " + wo.getStatus());
        }

        MaterialLot lot = lotRepository.findByLotNumber(req.getLotNumber().trim())
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy mã lô NVL: " + req.getLotNumber()));
        if (lot.getStatus() != LotStatus.AVAILABLE) {
            throw new BusinessException("Lô NVL " + lot.getLotNumber() + " không ở trạng thái AVAILABLE (hiện tại: " + lot.getStatus() + ").");
        }
        if (lot.getRemainingQuantity().compareTo(req.getQuantity()) < 0) {
            throw new BusinessException("Số lượng tồn lô " + lot.getLotNumber() + " không đủ (còn "
                    + lot.getRemainingQuantity() + ", yêu cầu " + req.getQuantity() + ").");
        }

        lot.setRemainingQuantity(lot.getRemainingQuantity().subtract(req.getQuantity()));
        if (lot.getRemainingQuantity().compareTo(BigDecimal.ZERO) == 0) {
            lot.setStatus(LotStatus.CONSUMED);
        }
        lotRepository.save(lot);

        MaterialConsumption mc = MaterialConsumption.builder()
                .workOrder(wo)
                .workOrderOperation(op)
                .materialLot(lot)
                .quantityConsumed(req.getQuantity())
                .consumedBy(req.getConsumedBy().trim())
                .consumedAt(LocalDateTime.now())
                .build();
        mc = consumptionRepository.save(mc);

        return MaterialConsumptionResponse.builder()
                .id(mc.getId())
                .workOrderId(wo.getId())
                .workOrderCode(wo.getCode())
                .workOrderOperationId(op.getId())
                .operationName(op.getOperationName())
                .materialLotId(lot.getId())
                .lotNumber(lot.getLotNumber())
                .productCode(lot.getProduct().getCode())
                .productName(lot.getProduct().getName())
                .quantityConsumed(mc.getQuantityConsumed())
                .consumedBy(mc.getConsumedBy())
                .consumedAt(mc.getConsumedAt())
                .build();
    }

    @Transactional
    public ProductionLogResponse reportProduction(Long operationId, ReportProductionRequest req) {
        WorkOrderOperation op = getOperation(operationId);
        WorkOrder wo = op.getWorkOrder();
        if (wo.getStatus() == WorkOrderStatus.ON_HOLD || wo.getStatus() == WorkOrderStatus.CANCELLED
                || wo.getStatus() == WorkOrderStatus.COMPLETED) {
            throw new BusinessException("Không thể báo cáo sản lượng khi Work Order đang ở trạng thái: " + wo.getStatus());
        }
        if (op.getStatus() != OperationStatus.IN_PROGRESS) {
            throw new BusinessException("Vui lòng bắt đầu (START) công đoạn trước khi báo cáo sản lượng.");
        }
        BigDecimal totalNew = req.getGoodQuantity().add(req.getScrapQuantity());
        if (totalNew.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Tổng sản lượng đạt + phế phẩm phải lớn hơn 0.");
        }

        // Nguyên lý bảo toàn WIP giữa các trạm sản xuất liên tiếp
        Optional<WorkOrderOperation> prevOpt = operationRepository
                .findFirstByWorkOrderIdAndSequenceOrderLessThanOrderBySequenceOrderDesc(wo.getId(), op.getSequenceOrder());
        if (prevOpt.isPresent()) {
            WorkOrderOperation prevOp = prevOpt.get();
            BigDecimal newCumulativeProcessed = op.getCompletedQuantity().add(op.getScrapQuantity()).add(totalNew);
            if (newCumulativeProcessed.compareTo(prevOp.getCompletedQuantity()) > 0) {
                throw new BusinessException("Vi phạm bảo toàn WIP: Tổng sản lượng xử lý công đoạn " + op.getSequenceOrder()
                        + " (" + newCumulativeProcessed + ") không được vượt quá sản lượng đạt của công đoạn trước "
                        + prevOp.getSequenceOrder() + " (" + prevOp.getCompletedQuantity() + ").");
            }
        }

        op.setCompletedQuantity(op.getCompletedQuantity().add(req.getGoodQuantity()));
        op.setScrapQuantity(op.getScrapQuantity().add(req.getScrapQuantity()));
        operationRepository.save(op);

        ProductionLog log = ProductionLog.builder()
                .workOrderOperation(op)
                .workCenter(op.getWorkCenter())
                .operatorName(req.getOperatorName().trim())
                .goodQuantity(req.getGoodQuantity())
                .scrapQuantity(req.getScrapQuantity())
                .scrapReason(req.getScrapReason())
                .loggedAt(req.getLoggedAt() != null ? req.getLoggedAt() : LocalDateTime.now())
                .build();
        log = productionLogRepository.save(log);

        return ProductionLogResponse.builder()
                .id(log.getId())
                .workOrderOperationId(op.getId())
                .workCenterId(op.getWorkCenter().getId())
                .workCenterCode(op.getWorkCenter().getCode())
                .operatorName(log.getOperatorName())
                .goodQuantity(log.getGoodQuantity())
                .scrapQuantity(log.getScrapQuantity())
                .scrapReason(log.getScrapReason())
                .loggedAt(log.getLoggedAt())
                .build();
    }

    @Transactional
    public CompleteOperationResponse completeOperation(Long operationId) {
        WorkOrderOperation op = getOperation(operationId);
        WorkOrder wo = op.getWorkOrder();
        if (wo.getStatus() == WorkOrderStatus.ON_HOLD || wo.getStatus() == WorkOrderStatus.CANCELLED) {
            throw new BusinessException("Không thể hoàn tất công đoạn khi Work Order đang ở trạng thái: " + wo.getStatus());
        }
        if (op.getStatus() != OperationStatus.IN_PROGRESS) {
            throw new BusinessException("Chỉ có thể hoàn tất công đoạn đang IN_PROGRESS. Hiện tại: " + op.getStatus());
        }

        LocalDateTime now = LocalDateTime.now();
        op.setStatus(OperationStatus.COMPLETED);
        op.setCompletedAt(now);
        operationRepository.save(op);

        WorkCenter wc = op.getWorkCenter();
        if (wc.getStatus() == MachineStatus.RUNNING) {
            wc.setStatus(MachineStatus.IDLE);
            workCenterRepository.save(wc);
        }

        Optional<WorkOrderOperation> nextOpt = operationRepository
                .findFirstByWorkOrderIdAndSequenceOrderGreaterThanOrderBySequenceOrderAsc(wo.getId(), op.getSequenceOrder());
        OperationResponse nextResponse = null;
        String fgLotNumber = null;

        if (nextOpt.isPresent()) {
            WorkOrderOperation nextOp = nextOpt.get();
            if (nextOp.getStatus() == OperationStatus.PENDING) {
                nextOp.setStatus(OperationStatus.READY);
                operationRepository.save(nextOp);
            }
            nextResponse = workOrderService.toOperationResponse(nextOp);
        } else {
            // Công đoạn cuối cùng -> Hoàn tất Work Order & tự động nhập kho Lô Thành phẩm (Genealogy)
            List<WorkOrderOperation> allOps = operationRepository.findByWorkOrderIdOrderBySequenceOrderAsc(wo.getId());
            BigDecimal totalScrap = allOps.stream()
                    .map(WorkOrderOperation::getScrapQuantity)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            wo.setCompletedQuantity(op.getCompletedQuantity());
            wo.setScrapQuantity(totalScrap);
            wo.setStatus(WorkOrderStatus.COMPLETED);
            wo.setActualEndTime(now);
            workOrderRepository.save(wo);

            if (op.getCompletedQuantity().compareTo(BigDecimal.ZERO) > 0) {
                fgLotNumber = "FG-" + wo.getCode();
                if (lotRepository.existsByLotNumber(fgLotNumber)) {
                    fgLotNumber = fgLotNumber + "-" + System.currentTimeMillis();
                }
                MaterialLot fgLot = MaterialLot.builder()
                        .lotNumber(fgLotNumber)
                        .product(wo.getProduct())
                        .initialQuantity(op.getCompletedQuantity())
                        .remainingQuantity(op.getCompletedQuantity())
                        .supplierName("SẢN XUẤT NỘI BỘ - " + wo.getProductionLine().getCode())
                        .status(LotStatus.AVAILABLE)
                        .producedByWorkOrder(wo)
                        .receivedAt(now)
                        .build();
                lotRepository.save(fgLot);
            }
        }

        return CompleteOperationResponse.builder()
                .completedOperation(workOrderService.toOperationResponse(op))
                .nextOperation(nextResponse)
                .workOrderStatus(wo.getStatus())
                .producedFinishedGoodLotNumber(fgLotNumber)
                .build();
    }

    private WorkOrderOperation getOperation(Long id) {
        return operationRepository.findById(id)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy công đoạn ID=" + id));
    }
}
