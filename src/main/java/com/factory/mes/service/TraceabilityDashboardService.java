package com.factory.mes.service;

import com.factory.mes.common.BusinessException;
import com.factory.mes.dto.EquipmentDtos.OeeReportResponse;
import com.factory.mes.dto.TraceabilityDtos.*;
import com.factory.mes.entity.*;
import com.factory.mes.entity.enums.MachineStatus;
import com.factory.mes.entity.enums.WorkOrderStatus;
import com.factory.mes.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class TraceabilityDashboardService {

    private final MaterialLotRepository lotRepository;
    private final MaterialConsumptionRepository consumptionRepository;
    private final WorkOrderRepository workOrderRepository;
    private final WorkOrderOperationRepository operationRepository;
    private final QualityInspectionRepository inspectionRepository;
    private final WorkCenterRepository workCenterRepository;
    private final ProductionLogRepository productionLogRepository;
    private final WorkOrderService workOrderService;
    private final QualityService qualityService;
    private final EquipmentOeeService equipmentOeeService;

    @Transactional(readOnly = true)
    public BackwardTraceResponse traceBackwardByLot(String lotNumber) {
        MaterialLot fgLot = lotRepository.findByLotNumber(lotNumber.trim())
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy mã Lô: " + lotNumber));
        WorkOrder wo = fgLot.getProducedByWorkOrder();
        if (wo == null) {
            throw new BusinessException("Lô " + lotNumber + " là lô nguyên vật liệu nhập ngoài (không do Work Order sản xuất). Hãy dùng truy xuất xuôi (Forward Trace).");
        }

        List<WorkOrderOperation> ops = operationRepository.findByWorkOrderIdOrderBySequenceOrderAsc(wo.getId());
        List<ConsumedLotSummary> consumed = consumptionRepository.findByWorkOrderIdOrderByConsumedAtAsc(wo.getId()).stream()
                .map(mc -> ConsumedLotSummary.builder()
                        .lotNumber(mc.getMaterialLot().getLotNumber())
                        .productCode(mc.getMaterialLot().getProduct().getCode())
                        .productName(mc.getMaterialLot().getProduct().getName())
                        .supplierName(mc.getMaterialLot().getSupplierName())
                        .quantityConsumed(mc.getQuantityConsumed())
                        .operationName(mc.getWorkOrderOperation().getOperationName())
                        .consumedBy(mc.getConsumedBy())
                        .consumedAt(mc.getConsumedAt())
                        .build())
                .toList();

        List<QualityInspection> inspections = inspectionRepository.findByWorkOrderIdOrderByInspectedAtDesc(wo.getId());

        return BackwardTraceResponse.builder()
                .finishedGoodLotNumber(fgLot.getLotNumber())
                .productCode(fgLot.getProduct().getCode())
                .productName(fgLot.getProduct().getName())
                .lotQuantity(fgLot.getInitialQuantity())
                .lotStatus(fgLot.getStatus())
                .workOrderCode(wo.getCode())
                .workOrderStatus(wo.getStatus())
                .productionLineCode(wo.getProductionLine().getCode())
                .actualStartTime(wo.getActualStartTime())
                .actualEndTime(wo.getActualEndTime())
                .operations(ops.stream().map(workOrderService::toOperationResponse).toList())
                .consumedMaterialLots(consumed)
                .qualityInspections(inspections.stream().map(qualityService::toResponse).toList())
                .build();
    }

    @Transactional(readOnly = true)
    public ForwardTraceResponse traceForwardByMaterialLot(String materialLotNumber) {
        MaterialLot lot = lotRepository.findByLotNumber(materialLotNumber.trim())
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy mã Lô NVL: " + materialLotNumber));
        List<MaterialConsumption> consumptions = consumptionRepository.findByMaterialLotIdOrderByConsumedAtAsc(lot.getId());

        Map<Long, BigDecimal> qtyByWoId = new LinkedHashMap<>();
        Map<Long, WorkOrder> woMap = new LinkedHashMap<>();
        for (MaterialConsumption mc : consumptions) {
            WorkOrder wo = mc.getWorkOrder();
            woMap.put(wo.getId(), wo);
            qtyByWoId.merge(wo.getId(), mc.getQuantityConsumed(), BigDecimal::add);
        }

        List<AffectedWorkOrderSummary> affected = new ArrayList<>();
        for (Map.Entry<Long, WorkOrder> entry : woMap.entrySet()) {
            WorkOrder wo = entry.getValue();
            List<String> fgLots = lotRepository.findByProducedByWorkOrderId(wo.getId()).stream()
                    .map(MaterialLot::getLotNumber)
                    .toList();
            affected.add(AffectedWorkOrderSummary.builder()
                    .workOrderCode(wo.getCode())
                    .finishedProductCode(wo.getProduct().getCode())
                    .finishedProductName(wo.getProduct().getName())
                    .workOrderStatus(wo.getStatus())
                    .quantityConsumedFromLot(qtyByWoId.get(wo.getId()))
                    .producedFinishedGoodLots(fgLots)
                    .build());
        }

        return ForwardTraceResponse.builder()
                .materialLotNumber(lot.getLotNumber())
                .productCode(lot.getProduct().getCode())
                .productName(lot.getProduct().getName())
                .supplierName(lot.getSupplierName())
                .initialQuantity(lot.getInitialQuantity())
                .remainingQuantity(lot.getRemainingQuantity())
                .lotStatus(lot.getStatus())
                .affectedWorkOrders(affected)
                .build();
    }

    @Transactional(readOnly = true)
    public DashboardOverviewResponse getDashboardOverview() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime shiftStart = now.minusHours(8);

        List<WorkCenter> workCenters = workCenterRepository.findAll();
        List<OeeReportResponse> oeeList = workCenters.stream()
                .map(wc -> equipmentOeeService.calculateWorkCenterOee(wc.getId(), shiftStart, now, BigDecimal.valueOf(480)))
                .toList();

        BigDecimal avgOee = BigDecimal.ZERO;
        if (!oeeList.isEmpty()) {
            BigDecimal sum = oeeList.stream().map(OeeReportResponse::getOeePercent).reduce(BigDecimal.ZERO, BigDecimal::add);
            avgOee = sum.divide(BigDecimal.valueOf(oeeList.size()), 2, RoundingMode.HALF_UP);
        }

        List<ProductionLog> allLogs = productionLogRepository.findAll();
        BigDecimal totalGood = allLogs.stream().map(ProductionLog::getGoodQuantity).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalScrap = allLogs.stream().map(ProductionLog::getScrapQuantity).reduce(BigDecimal.ZERO, BigDecimal::add);

        return DashboardOverviewResponse.builder()
                .totalWorkOrders(workOrderRepository.count())
                .plannedWorkOrders(workOrderRepository.countByStatus(WorkOrderStatus.PLANNED))
                .releasedWorkOrders(workOrderRepository.countByStatus(WorkOrderStatus.RELEASED))
                .inProgressWorkOrders(workOrderRepository.countByStatus(WorkOrderStatus.IN_PROGRESS))
                .onHoldWorkOrders(workOrderRepository.countByStatus(WorkOrderStatus.ON_HOLD))
                .completedWorkOrders(workOrderRepository.countByStatus(WorkOrderStatus.COMPLETED))
                .totalWorkCenters(workCenters.size())
                .runningWorkCenters(workCenterRepository.countByStatus(MachineStatus.RUNNING))
                .idleWorkCenters(workCenterRepository.countByStatus(MachineStatus.IDLE))
                .downWorkCenters(workCenterRepository.countByStatus(MachineStatus.DOWN))
                .maintenanceWorkCenters(workCenterRepository.countByStatus(MachineStatus.MAINTENANCE))
                .openHolds(inspectionRepository.countByHoldAppliedTrueAndHoldResolvedFalse())
                .totalNcr(inspectionRepository.countByNcrCodeIsNotNull())
                .totalGoodOutput(totalGood.setScale(2, RoundingMode.HALF_UP))
                .totalScrapOutput(totalScrap.setScale(2, RoundingMode.HALF_UP))
                .averageOeePercent(avgOee)
                .workCenterOeeList(oeeList)
                .build();
    }
}
