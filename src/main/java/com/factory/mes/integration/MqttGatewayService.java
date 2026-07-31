package com.factory.mes.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.paho.client.mqttv3.*;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * MQTT Subscriber chuẩn công nghiệp sử dụng Eclipse Paho Client (mqttv3).
 * Lắng nghe các topic từ PLC / IoT Gateway (EMQX / Mosquitto):
 *   - factory/{wcCode}/telemetry/pulse   JSON: {"good": 1, "scrap": 0, "reason": ""}
 *   - factory/{wcCode}/alarm             JSON: {"reasonCode": "MOTOR_FAIL", "description": "..."}
 *   - factory/{wcCode}/clear             JSON: {}
 *   - factory/hr/attendance              JSON: {"action": "CHECKIN", "empCode": "EMP-001", "shift": "DAY_SHIFT"}
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MqttGatewayService implements SmartLifecycle, MqttCallback {

    private final MachineEventRouterService routerService;
    private final ObjectMapper objectMapper;

    @Value("${mes.mqtt.enabled:false}")
    private boolean enabled;

    @Value("${mes.mqtt.broker-url:tcp://localhost:1883}")
    private String brokerUrl;

    @Value("${mes.mqtt.client-id:mes-spring-backend}")
    private String clientId;

    private MqttClient mqttClient;
    private final AtomicBoolean running = new AtomicBoolean(false);

    @Override
    public void start() {
        if (!enabled || running.get()) {
            log.info("MQTT Broker client đang tắt (mes.mqtt.enabled=false). Vẫn hỗ trợ giả lập topic qua /api/v1/integration/mqtt/simulate.");
            return;
        }
        try {
            mqttClient = new MqttClient(brokerUrl, clientId + "-" + System.currentTimeMillis(), new MemoryPersistence());
            mqttClient.setCallback(this);
            MqttConnectOptions opts = new MqttConnectOptions();
            opts.setAutomaticReconnect(true);
            opts.setCleanSession(true);
            opts.setConnectionTimeout(5);
            mqttClient.connect(opts);

            mqttClient.subscribe("factory/+/telemetry/pulse", 1);
            mqttClient.subscribe("factory/+/alarm", 1);
            mqttClient.subscribe("factory/+/clear", 1);
            mqttClient.subscribe("factory/hr/attendance", 1);

            running.set(true);
            log.info("Đã kết nối MQTT Broker {} và subscribe các topic factory/#", brokerUrl);
        } catch (MqttException e) {
            log.error("Không thể kết nối MQTT Broker {}: {}", brokerUrl, e.getMessage());
        }
    }

    @Override
    public void connectionLost(Throwable cause) {
        log.warn("Mất kết nối MQTT Broker: {}", cause != null ? cause.getMessage() : "unknown");
    }

    @Override
    public void messageArrived(String topic, MqttMessage message) {
        String payload = new String(message.getPayload(), StandardCharsets.UTF_8);
        handleIncomingMessage(topic, payload);
    }

    @Override
    public void deliveryComplete(IMqttDeliveryToken token) {
        // Không dùng cho subscriber thuần
    }

    /**
     * Parser dùng chung cho cả Eclipse Paho callback thật lẫn API giả lập MQTT.
     */
    public MachineEventMessage handleIncomingMessage(String topic, String jsonPayload) {
        try {
            String[] seg = topic.trim().split("/");
            JsonNode root = (jsonPayload != null && !jsonPayload.isBlank())
                    ? objectMapper.readTree(jsonPayload)
                    : objectMapper.createObjectNode();

            if (topic.startsWith("factory/hr/attendance")) {
                String action = root.path("action").asText("CHECKIN").toUpperCase();
                String empCode = root.path("empCode").asText("");
                String shift = root.path("shift").asText("");
                String frame = "CHECKOUT".equals(action)
                        ? "CHECKOUT|" + empCode
                        : "CHECKIN|" + empCode + (shift.isBlank() ? "" : "|" + shift);
                return routerService.routeFrame("MQTT", frame);
            }

            if (seg.length >= 3 && "factory".equals(seg[0])) {
                String wcCode = seg[1];
                if (topic.endsWith("/telemetry/pulse")) {
                    String good = root.path("good").asText("1");
                    String scrap = root.path("scrap").asText("0");
                    String reason = root.path("reason").asText("");
                    String frame = "PULSE|" + wcCode + "|" + good + "|" + scrap
                            + (reason.isBlank() ? "" : "|" + reason);
                    return routerService.routeFrame("MQTT", frame);
                }
                if (topic.endsWith("/alarm")) {
                    String reasonCode = root.path("reasonCode").asText("PLC_ALARM");
                    String desc = root.path("description").asText("Cảnh báo qua MQTT");
                    return routerService.routeFrame("MQTT", "ALARM|" + wcCode + "|" + reasonCode + "|" + desc);
                }
                if (topic.endsWith("/clear")) {
                    return routerService.routeFrame("MQTT", "CLEAR|" + wcCode);
                }
            }
            return routerService.routeFrame("MQTT", jsonPayload);
        } catch (Exception e) {
            return routerService.routeFrame("MQTT", "INVALID|" + topic + "|" + e.getMessage());
        }
    }

    public boolean isConnected() {
        return mqttClient != null && mqttClient.isConnected();
    }

    public String getBrokerUrl() {
        return brokerUrl;
    }

    @Override
    public void stop() {
        running.set(false);
        if (mqttClient != null) {
            try {
                if (mqttClient.isConnected()) {
                    mqttClient.disconnect();
                }
                mqttClient.close();
            } catch (MqttException ignored) {
            }
        }
    }

    @Override
    public boolean isRunning() {
        return running.get();
    }
}
