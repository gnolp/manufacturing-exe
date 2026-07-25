package com.factory.mes.service;

import com.factory.mes.common.BusinessException;
import com.factory.mes.dto.QualityDtos.*;
import com.factory.mes.entity.*;
import com.factory.mes.entity.enums.*;
import com.factory.mes.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class QualityService {

    private final QualityInspectionRepository inspectionRepository;
    private final WorkOrderRepository workOrderRepository;
    private final WorkOrderOperationRepository operationRepository;
    private final MaterialLotRepository lotRepository;

    @Transactional
    public QualityInspectionResponse createInspection(CreateInspectionRequest req) {
        WorkOrder wo = null;
        if (req.getWorkOrderId() != null) {
            wo = workOrderRepository.findById(req.getWorkOrderId())
                    .orElseThrow(() -> BusinessException.notFound("Không tìm thấy Work Order ID=" + req.getWorkOrderId()));
        }
        WorkOrderOperation op = null;
        if (req.getWorkOrderOperationId() != null) {
            op = operationRepository.findById(req.getWorkOrderOperationId())
                    .orElseThrow(() -> BusinessException.notFound("Không tìm thấy công đoạn ID=" + req.getWorkOrderOperationId()));
            if (wo == null) {
                wo = op.getWorkOrder();
            }
        }
        MaterialLot lot = null;
        if (req.getMaterialLotId() != null) {
            lot = lotRepository.findById(req.getMaterialLotId())
                    .orElseThrow(() -> BusinessException.notFound("Không tìm thấy Lô ID=" + req.getMaterialLotId()));
        }

        String datePart = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        long seq = inspectionRepository.count() + 1;
        String inspCode = String.format("QC-%s-%04d", datePart, seq);
        String ncrCode = null;
        boolean holdApplied = false;

        if (req.getResult() == InspectionResult.FAIL) {
            long ncrSeq = inspectionRepository.countByNcrCodeIsNotNull() + 1;
            ncrCode = String.format("NCR-%s-%04d", datePart, ncrSeq);

            if (req.isHoldOnFail()) {
                if (lot != null && lot.getStatus() == LotStatus.AVAILABLE) {
                    lot.setStatus(LotStatus.QUARANTINE);
                    lotRepository.save(lot);
                    holdApplied = true;
                }
                if (wo != null && wo.getStatus() != WorkOrderStatus.COMPLETED && wo.getStatus() != WorkOrderStatus.CANCELLED) {
                    wo.setStatus(WorkOrderStatus.ON_HOLD);
                    workOrderRepository.save(wo);
                    holdApplied = true;
                }
            }
        }

        QualityInspection qi = QualityInspection.builder()
                .inspectionCode(inspCode)
                .inspectionType(req.getInspectionType())
                .workOrder(wo)
                .workOrderOperation(op)
                .materialLot(lot)
                .result(req.getResult())
                .sampleSize(req.getSampleSize() != null ? req.getSampleSize() : BigDecimal.ONE)
                .defectQuantity(req.getDefectQuantity() != null ? req.getDefectQuantity() : BigDecimal.ZERO)
                .defectReason(req.getDefectReason())
                .ncrCode(ncrCode)
                .holdApplied(holdApplied)
                .holdResolved(!holdApplied)
                .inspectorName(req.getInspectorName().trim())
                .inspectedAt(LocalDateTime.now())
                .build();
        return toResponse(inspectionRepository.save(qi));
    }

    @Transactional
    public QualityInspectionResponse resolveHold(Long inspectionId, ResolveHoldRequest req) {
        QualityInspection qi = inspectionRepository.findById(inspectionId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy phiếu QC ID=" + inspectionId));
        if (!Boolean.TRUE.equals(qi.getHoldApplied())) {
            throw new BusinessException("Phiếu QC này không có lệnh tạm khóa (HOLD) nào cần mở.");
        }
        if (Boolean.TRUE.equals(qi.getHoldResolved())) {
            throw new BusinessException("Lệnh tạm khóa của phiếu QC này đã được xử lý trước đó.");
        }

        if (qi.getMaterialLot() != null && req.getTargetLotStatus() != null) {
            MaterialLot lot = qi.getMaterialLot();
            lot.setStatus(req.getTargetLotStatus());
            lotRepository.save(lot);
        }
        if (qi.getWorkOrder() != null && req.isResumeWorkOrder()) {
            WorkOrder wo = qi.getWorkOrder();
            if (wo.getStatus() == WorkOrderStatus.ON_HOLD) {
                List<WorkOrderOperation> ops = operationRepository.findByWorkOrderIdOrderBySequenceOrderAsc(wo.getId());
                boolean anyStarted = ops.stream().anyMatch(o -> o.getStartedAt() != null);
                wo.setStatus(anyStarted ? WorkOrderStatus.IN_PROGRESS : WorkOrderStatus.RELEASED);
                workOrderRepository.save(wo);
            }
        }

        qi.setHoldResolved(true);
        qi.setResolutionNotes(req.getResolutionNotes());
        return toResponse(inspectionRepository.save(qi));
    }

    @Transactional(readOnly = true)
    public List<QualityInspectionResponse> listInspections() {
        return inspectionRepository.findAll().stream()
                .sorted(Comparator.comparing(QualityInspection::getId).reversed())
                .map(this::toResponse)
                .toList();
    }

    public QualityInspectionResponse toResponse(QualityInspection qi) {
        return QualityInspectionResponse.builder()
                .id(qi.getId())
                .inspectionCode(qi.getInspectionCode())
                .inspectionType(qi.getInspectionType())
                .workOrderId(qi.getWorkOrder() != null ? qi.getWorkOrder().getId() : null)
                .workOrderCode(qi.getWorkOrder() != null ? qi.getWorkOrder().getCode() : null)
                .workOrderOperationId(qi.getWorkOrderOperation() != null ? qi.getWorkOrderOperation().getId() : null)
                .operationName(qi.getWorkOrderOperation() != null ? qi.getWorkOrderOperation().getOperationName() : null)
                .materialLotId(qi.getMaterialLot() != null ? qi.getMaterialLot().getId() : null)
                .lotNumber(qi.getMaterialLot() != null ? qi.getMaterialLot().getLotNumber() : null)
                .result(qi.getResult())
                .sampleSize(qi.getSampleSize())
                .defectQuantity(qi.getDefectQuantity())
                .defectReason(qi.getDefectReason())
                .ncrCode(qi.getNcrCode())
                .holdApplied(qi.getHoldApplied())
                .holdResolved(qi.getHoldResolved())
                .resolutionNotes(qi.getResolutionNotes())
                .inspectorName(qi.getInspectorName())
                .inspectedAt(qi.getInspectedAt())
                .build();
    }
}
