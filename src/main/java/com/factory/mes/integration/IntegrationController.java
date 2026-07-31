package com.factory.mes.integration;

import com.factory.mes.common.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/integration")
@RequiredArgsConstructor
@Tag(name = "9. Machine Integration (TCP / MQTT / WebSocket / ZPL)",
        description = "Cổng kết nối trực tiếp máy móc PLC, máy in tem ZPL, máy chấm công & WebSocket real-time")
public class IntegrationController {

    private final TcpEquipmentSocketServer tcpServer;
    private final MqttGatewayService mqttGatewayService;
    private final MesRealtimeBroadcaster broadcaster;
    private final ZplPrinterClient zplPrinterClient;

    @GetMapping("/status")
    public ApiResponse<IntegrationStatusResponse> getStatus() {
        return ApiResponse.ok(IntegrationStatusResponse.builder()
                .tcpServerRunning(tcpServer.isRunning())
                .tcpServerPort(tcpServer.getActualPort())
                .mqttConnected(mqttGatewayService.isConnected())
                .mqttBrokerUrl(mqttGatewayService.getBrokerUrl())
                .webSocketEndpoint("/ws/mes-events")
                .webSocketClients(broadcaster.getActiveClientCount())
                .recentEvents(broadcaster.getRecentEvents())
                .build());
    }

    @PostMapping("/tcp/send-test")
    public ApiResponse<String> sendTcpTest(@Valid @RequestBody TcpTestRequest req) {
        String response = tcpServer.sendLoopbackFrame(req.getFrame());
        return ApiResponse.ok("Phản hồi từ TCP Socket Server", response);
    }

    @PostMapping("/mqtt/simulate")
    public ApiResponse<MachineEventMessage> simulateMqtt(@Valid @RequestBody MqttSimulateRequest req) {
        MachineEventMessage res = mqttGatewayService.handleIncomingMessage(req.getTopic(), req.getPayload());
        return ApiResponse.ok("Đã xử lý gói tin MQTT qua Eclipse Paho Router", res);
    }

    @PostMapping("/zpl/generate")
    public ApiResponse<ZplLabelResponse> generateZpl(@Valid @RequestBody ZplRequest req) {
        String zpl = zplPrinterClient.buildLotLabelZpl(req.getLotNumber());
        boolean sent = false;
        if (req.isSendToPrinter() && req.getPrinterHost() != null && !req.getPrinterHost().isBlank()) {
            int port = req.getPrinterPort() != null ? req.getPrinterPort() : 9100;
            sent = zplPrinterClient.sendRawZpl(req.getPrinterHost().trim(), port, zpl, req.getLotNumber());
        }
        return ApiResponse.ok("Đã tạo mã tem nhãn ZPL", ZplLabelResponse.builder()
                .lotNumber(req.getLotNumber())
                .zplCommand(zpl)
                .sentToPrinter(sent)
                .build());
    }

    @Data @NoArgsConstructor @AllArgsConstructor @Builder
    public static class IntegrationStatusResponse {
        private boolean tcpServerRunning;
        private int tcpServerPort;
        private boolean mqttConnected;
        private String mqttBrokerUrl;
        private String webSocketEndpoint;
        private int webSocketClients;
        private List<MachineEventMessage> recentEvents;
    }

    @Data @NoArgsConstructor @AllArgsConstructor
    public static class TcpTestRequest {
        @NotBlank private String frame;
    }

    @Data @NoArgsConstructor @AllArgsConstructor
    public static class MqttSimulateRequest {
        @NotBlank private String topic;
        @NotBlank private String payload;
    }

    @Data @NoArgsConstructor @AllArgsConstructor
    public static class ZplRequest {
        @NotBlank private String lotNumber;
        private boolean sendToPrinter;
        private String printerHost;
        private Integer printerPort;
    }

    @Data @NoArgsConstructor @AllArgsConstructor @Builder
    public static class ZplLabelResponse {
        private String lotNumber;
        private String zplCommand;
        private boolean sentToPrinter;
    }
}
