package com.factory.mes;

import com.factory.mes.dto.MasterDataDtos.*;
import com.factory.mes.entity.enums.ProductType;
import com.factory.mes.integration.MachineEventMessage;
import com.factory.mes.integration.MqttGatewayService;
import com.factory.mes.integration.TcpEquipmentSocketServer;
import com.factory.mes.integration.ZplPrinterClient;
import com.factory.mes.service.InventoryLotService;
import com.factory.mes.service.MasterDataService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Không dùng @Transactional trên class test để worker thread của TCP Socket Server
 * đọc được dữ liệu đã commit thật trong DB (giống hệt môi trường chạy thực tế).
 */
@SpringBootTest
@ActiveProfiles("test")
class HardwareIntegrationTest {

    @Autowired private MasterDataService masterDataService;
    @Autowired private InventoryLotService inventoryLotService;
    @Autowired private TcpEquipmentSocketServer tcpSocketServer;
    @Autowired private MqttGatewayService mqttGatewayService;
    @Autowired private ZplPrinterClient zplPrinterClient;

    @Test
    void tcpSocketMqttAndZplWorkEndToEnd() {
        ProductResponse rm = masterDataService.createProduct(CreateProductRequest.builder()
                .code("RM-IOT-01").name("Cuộn băng dính").productType(ProductType.RAW_MATERIAL).uom("ROLL").build());
        MaterialLotResponse lot = inventoryLotService.receiveLot(ReceiveLotRequest.builder()
                .lotNumber("RM-IOT-LOT-01").productId(rm.getId()).quantity(BigDecimal.valueOf(50))
                .supplierName("NCC Hàn Quốc").build());
        LineResponse line = masterDataService.createLine(CreateLineRequest.builder()
                .code("L-IOT").name("Chuyền Tự động").department("Film").build());
        masterDataService.createWorkCenter(CreateWorkCenterRequest.builder()
                .code("WC-IOT-01").name("Máy chia cuộn").productionLineId(line.getId())
                .idealCycleTimeSeconds(BigDecimal.valueOf(20)).build());

        // 1. Real TCP Socket loopback (java.net.Socket -> TcpEquipmentSocketServer)
        assertTrue(tcpSocketServer.isRunning());
        String alarmAck = tcpSocketServer.sendLoopbackFrame("ALARM|WC-IOT-01|TEMP_HIGH|Quá nhiệt PLC");
        assertTrue(alarmAck != null && alarmAck.startsWith("ACK|"), "Expected ACK from TCP ALARM, got: " + alarmAck);

        String clearAck = tcpSocketServer.sendLoopbackFrame("CLEAR|WC-IOT-01");
        assertTrue(clearAck != null && clearAck.startsWith("ACK|"), "Expected ACK from TCP CLEAR, got: " + clearAck);

        String badCmd = tcpSocketServer.sendLoopbackFrame("UNKNOWN_CMD|WC-IOT-01");
        assertTrue(badCmd != null && badCmd.startsWith("ERR|"), "Expected ERR for unknown cmd, got: " + badCmd);

        // 2. Real MQTT topic callback handler (Eclipse Paho) - pure MES alarm & clear
        MachineEventMessage mqttAlarm = mqttGatewayService.handleIncomingMessage(
                "factory/WC-IOT-01/alarm",
                "{\"reasonCode\":\"OIL_LOW\",\"description\":\"Thiếu dầu bôi trơn\"}");
        assertEquals("ACK", mqttAlarm.getStatus());
        assertEquals("MQTT", mqttAlarm.getProtocol());

        MachineEventMessage mqttClear = mqttGatewayService.handleIncomingMessage(
                "factory/WC-IOT-01/clear", "{}");
        assertEquals("ACK", mqttClear.getStatus());

        // 3. ZPL Barcode/QR Label generator for Zebra TCP 9100
        String zpl = zplPrinterClient.buildLotLabelZpl(lot.getLotNumber());
        assertTrue(zpl.startsWith("^XA") && zpl.endsWith("^XZ"));
        assertTrue(zpl.contains("RM-IOT-LOT-01"));
    }
}
