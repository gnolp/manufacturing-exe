package com.factory.mes.integration;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MachineEventMessage {
    private String eventId;
    /** TCP_SOCKET | MQTT | ZPL_PRINTER | HR_DEVICE */
    private String protocol;
    /** PULSE | ALARM | CLEAR | CHECKIN | CHECKOUT | ZPL_PRINT | SYSTEM */
    private String eventType;
    private String targetCode;
    private String rawPayload;
    /** ACK | ERR | SENT | PREVIEW */
    private String status;
    private String message;
    private LocalDateTime timestamp;
}
