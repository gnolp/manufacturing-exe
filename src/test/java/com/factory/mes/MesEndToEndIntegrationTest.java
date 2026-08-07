package com.factory.mes;

import com.factory.mes.common.BusinessException;
import com.factory.mes.dto.EquipmentDtos.*;
import com.factory.mes.dto.MasterDataDtos.*;
import com.factory.mes.dto.QualityDtos.*;
import com.factory.mes.dto.TraceabilityDtos.*;
import com.factory.mes.dto.WorkOrderDtos.*;
import com.factory.mes.entity.enums.*;
import com.factory.mes.integration.*;
import com.factory.mes.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MesEndToEndIntegrationTest {

    @Autowired private MockMvc mockMvc;

    @Autowired private MasterDataService masterDataService;
    @Autowired private InventoryLotService inventoryLotService;
    @Autowired private WorkOrderService workOrderService;
    @Autowired private ShopFloorExecutionService shopFloorService;
    @Autowired private QualityService qualityService;
    @Autowired private EquipmentOeeService equipmentOeeService;
    @Autowired private TraceabilityDashboardService traceabilityService;
    @Autowired private TcpEquipmentSocketServer tcpSocketServer;
    @Autowired private MqttGatewayService mqttGatewayService;
    @Autowired private ZplPrinterClient zplPrinterClient;

    @Test
    void fullMesManufacturingFlowAndBusinessGuards() {
        // 1. Thiết lập Master Data: RM, FG, Line, WorkCenters, BOM, Routing
        ProductResponse rmAlu = masterDataService.createProduct(CreateProductRequest.builder()
                .code("RM-ALU-TEST").name("Nhôm tấm 6061").productType(ProductType.RAW_MATERIAL).uom("KG").build());
        ProductResponse fgFrame = masterDataService.createProduct(CreateProductRequest.builder()
                .code("FG-FRAME-TEST").name("Khung xe E1").productType(ProductType.FINISHED_GOOD).uom("SET").build());

        LineResponse line = masterDataService.createLine(CreateLineRequest.builder()
                .code("L1-TEST").name("Dây chuyền 1").department("Cơ khí").build());
        WorkCenterResponse wcCut = masterDataService.createWorkCenter(CreateWorkCenterRequest.builder()
                .code("WC-CUT-T").name("Máy cắt").productionLineId(line.getId())
                .idealCycleTimeSeconds(BigDecimal.valueOf(60)).build());
        WorkCenterResponse wcWeld = masterDataService.createWorkCenter(CreateWorkCenterRequest.builder()
                .code("WC-WELD-T").name("Máy hàn").productionLineId(line.getId())
                .idealCycleTimeSeconds(BigDecimal.valueOf(60)).build());

        BomResponse bom = masterDataService.createBom(CreateBomRequest.builder()
                .code("BOM-T1").productId(fgFrame.getId()).revision("v1.0")
                .items(List.of(BomItemRequest.builder()
                        .componentProductId(rmAlu.getId())
                        .quantityPerUnit(BigDecimal.valueOf(2))
                        .scrapRatePercent(BigDecimal.valueOf(10))
                        .build()))
                .build());

        RoutingResponse routing = masterDataService.createRouting(CreateRoutingRequest.builder()
                .code("RT-T1").productId(fgFrame.getId()).revision("v1.0")
                .steps(List.of(
                        RoutingStepRequest.builder().sequenceOrder(10).operationName("Cắt phôi")
                                .workCenterId(wcCut.getId()).standardMinutes(BigDecimal.valueOf(10)).qcRequired(false).build(),
                        RoutingStepRequest.builder().sequenceOrder(20).operationName("Hàn khung")
                                .workCenterId(wcWeld.getId()).standardMinutes(BigDecimal.valueOf(15)).qcRequired(true).build()
                ))
                .build());

        // 2. Tạo Work Order 10 sản phẩm (cần 10 * 2 * 1.1 = 22 KG nhôm)
        WorkOrderResponse wo = workOrderService.createWorkOrder(CreateWorkOrderRequest.builder()
                .code("WO-E2E-001").productId(fgFrame.getId()).bomHeaderId(bom.getId())
                .routingId(routing.getId()).productionLineId(line.getId())
                .plannedQuantity(BigDecimal.valueOf(10)).build());
        assertEquals(WorkOrderStatus.PLANNED, wo.getStatus());

        // 3. Thử phát hành khi chưa có NVL -> BỊ CHẶN
        assertThrows(BusinessException.class, () -> workOrderService.releaseWorkOrder(wo.getId(), false));

        // 4. Nhập Lô NVL đủ số lượng (100 KG) rồi phát hành WO
        MaterialLotResponse rmLot = inventoryLotService.receiveLot(ReceiveLotRequest.builder()
                .lotNumber("RM-ALU-LOT-99").productId(rmAlu.getId())
                .quantity(BigDecimal.valueOf(100)).supplierName("Nhôm Việt Mỹ").build());
        assertEquals(LotStatus.AVAILABLE, rmLot.getStatus());

        WorkOrderResponse released = workOrderService.releaseWorkOrder(wo.getId(), false);
        assertEquals(WorkOrderStatus.RELEASED, released.getStatus());
        assertEquals(2, released.getOperations().size());
        Long op1Id = released.getOperations().get(0).getId();
        Long op2Id = released.getOperations().get(1).getId();
        assertEquals(OperationStatus.READY, released.getOperations().get(0).getStatus());
        assertEquals(OperationStatus.PENDING, released.getOperations().get(1).getStatus());

        // 5. Thử báo dừng máy wcCut -> không cho START công đoạn 1
        DowntimeResponse dt = equipmentOeeService.reportDowntime(ReportDowntimeRequest.builder()
                .workCenterId(wcCut.getId()).downtimeType(DowntimeType.UNPLANNED)
                .reasonCode("MOTOR_OVERHEAT").startTime(LocalDateTime.now().minusMinutes(60))
                .reportedBy("KTV-1").build());
        assertThrows(BusinessException.class, () -> shopFloorService.startOperation(op1Id,
                StartOperationRequest.builder().operatorName("OP-1").build()));

        // Khôi phục máy wcCut (dừng 60 phút trong ca 480 phút)
        DowntimeResponse resolvedDt = equipmentOeeService.resolveDowntime(dt.getId(),
                ResolveDowntimeRequest.builder().endTime(LocalDateTime.now()).build());
        assertNotNull(resolvedDt.getDurationMinutes());

        // 6. Start công đoạn 1 -> Tiêu hao NVL -> Báo cáo sản lượng (9 đạt, 1 phế phẩm)
        OperationResponse started1 = shopFloorService.startOperation(op1Id,
                StartOperationRequest.builder().operatorName("OP-1").build());
        assertEquals(OperationStatus.IN_PROGRESS, started1.getStatus());

        // Xuất quá tồn kho -> BỊ CHẶN
        assertThrows(BusinessException.class, () -> shopFloorService.consumeMaterial(op1Id,
                ConsumeMaterialRequest.builder().lotNumber("RM-ALU-LOT-99")
                        .quantity(BigDecimal.valueOf(999)).consumedBy("OP-1").build()));

        MaterialConsumptionResponse mc = shopFloorService.consumeMaterial(op1Id,
                ConsumeMaterialRequest.builder().lotNumber("RM-ALU-LOT-99")
                        .quantity(BigDecimal.valueOf(22)).consumedBy("OP-1").build());
        assertEquals(0, new BigDecimal("22").compareTo(mc.getQuantityConsumed()));

        shopFloorService.reportProduction(op1Id, ReportProductionRequest.builder()
                .goodQuantity(BigDecimal.valueOf(9)).scrapQuantity(BigDecimal.ONE)
                .scrapReason("Lệch kích thước").operatorName("OP-1")
                .loggedAt(LocalDateTime.now().minusMinutes(5)).build());

        CompleteOperationResponse comp1 = shopFloorService.completeOperation(op1Id);
        assertEquals(OperationStatus.READY, comp1.getNextOperation().getStatus());

        // 7. Start công đoạn 2 & Kiểm tra ràng buộc bảo toàn WIP (không được báo cáo > 9)
        shopFloorService.startOperation(op2Id, StartOperationRequest.builder().operatorName("OP-2").build());
        assertThrows(BusinessException.class, () -> shopFloorService.reportProduction(op2Id,
                ReportProductionRequest.builder().goodQuantity(BigDecimal.valueOf(10))
                        .scrapQuantity(BigDecimal.ZERO).operatorName("OP-2").build()));

        // 8. Kiểm tra QC FAIL -> Tự động sinh NCR và HOLD Work Order
        QualityInspectionResponse failQc = qualityService.createInspection(CreateInspectionRequest.builder()
                .inspectionType(InspectionType.IPQC).workOrderId(wo.getId()).workOrderOperationId(op2Id)
                .result(InspectionResult.FAIL).sampleSize(BigDecimal.valueOf(2))
                .defectQuantity(BigDecimal.ONE).defectReason("Mối hàn rỗ khí")
                .inspectorName("QA-1").holdOnFail(true).build());
        assertNotNull(failQc.getNcrCode());
        assertTrue(failQc.getHoldApplied());
        assertEquals(WorkOrderStatus.ON_HOLD, workOrderService.getWorkOrder(wo.getId()).getStatus());

        // Khi ON_HOLD không cho báo cáo sản lượng
        assertThrows(BusinessException.class, () -> shopFloorService.reportProduction(op2Id,
                ReportProductionRequest.builder().goodQuantity(BigDecimal.valueOf(9))
                        .scrapQuantity(BigDecimal.ZERO).operatorName("OP-2").build()));

        // Mở khóa NCR -> WO quay lại IN_PROGRESS
        QualityInspectionResponse resolvedQc = qualityService.resolveHold(failQc.getId(),
                ResolveHoldRequest.builder().resolutionNotes("Đã hàn sửa lại đạt chuẩn").resumeWorkOrder(true).build());
        assertTrue(resolvedQc.getHoldResolved());
        assertEquals(WorkOrderStatus.IN_PROGRESS, workOrderService.getWorkOrder(wo.getId()).getStatus());

        // 9. Báo cáo sản lượng công đoạn 2 (9 đạt) và hoàn tất -> Tự sinh Lô Thành phẩm FG-WO-E2E-001
        shopFloorService.reportProduction(op2Id, ReportProductionRequest.builder()
                .goodQuantity(BigDecimal.valueOf(9)).scrapQuantity(BigDecimal.ZERO)
                .operatorName("OP-2").loggedAt(LocalDateTime.now().minusMinutes(2)).build());
        CompleteOperationResponse comp2 = shopFloorService.completeOperation(op2Id);
        assertEquals(WorkOrderStatus.COMPLETED, comp2.getWorkOrderStatus());
        assertNotNull(comp2.getProducedFinishedGoodLotNumber());

        // 10. Kiểm tra tính OEE của máy cắt wcCut
        OeeReportResponse oee = equipmentOeeService.calculateWorkCenterOee(
                wcCut.getId(), LocalDateTime.now().minusHours(8), LocalDateTime.now(), BigDecimal.valueOf(480));
        assertTrue(oee.getAvailabilityPercent().compareTo(BigDecimal.ZERO) > 0);
        assertTrue(oee.getAvailabilityPercent().compareTo(BigDecimal.valueOf(100)) < 0);
        assertEquals(0, new BigDecimal("90.00").compareTo(oee.getQualityPercent())); // 9 good / 10 total = 90%

        // 11. Kiểm tra Truy xuất nguồn gốc 2 chiều (Genealogy)
        BackwardTraceResponse backward = traceabilityService.traceBackwardByLot(comp2.getProducedFinishedGoodLotNumber());
        assertEquals("WO-E2E-001", backward.getWorkOrderCode());
        assertEquals(1, backward.getConsumedMaterialLots().size());
        assertEquals("RM-ALU-LOT-99", backward.getConsumedMaterialLots().get(0).getLotNumber());
        assertEquals(1, backward.getQualityInspections().size());

        ForwardTraceResponse forward = traceabilityService.traceForwardByMaterialLot("RM-ALU-LOT-99");
        assertEquals(0, new BigDecimal("78").compareTo(forward.getRemainingQuantity())); // 100 - 22 = 78
        assertEquals(1, forward.getAffectedWorkOrders().size());
        assertTrue(forward.getAffectedWorkOrders().get(0).getProducedFinishedGoodLots()
                .contains(comp2.getProducedFinishedGoodLotNumber()));
    }

    @Test
    void restApiEndpointsAndDashboardOverviewWork() throws Exception {
        // 1. Tạo sản phẩm qua REST API
        String body = """
                {
                  "code": "RM-API-001",
                  "name": "Thép ống API Test",
                  "productType": "RAW_MATERIAL",
                  "uom": "KG",
                  "description": "Test tạo từ MockMvc"
                }
                """;
        mockMvc.perform(post("/api/v1/master/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.code").value("RM-API-001"));

        // 2. Lấy KPI tổng quan Dashboard
        mockMvc.perform(get("/api/v1/dashboard/overview"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalWorkOrders").isNumber())
                .andExpect(jsonPath("$.data.averageOeePercent").isNumber());

        // 3. Kiểm tra trang giao diện Web UI index.html
        mockMvc.perform(get("/"))
                .andExpect(status().isOk());
    }
}
