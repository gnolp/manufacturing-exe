package com.factory.mes.integration;

import com.factory.mes.common.BusinessException;
import com.factory.mes.dto.EquipmentDtos.ReportDowntimeRequest;
import com.factory.mes.dto.EquipmentDtos.ResolveDowntimeRequest;
import com.factory.mes.dto.HrAttendanceDtos.CheckInRequest;
import com.factory.mes.dto.HrAttendanceDtos.CheckOutRequest;
import com.factory.mes.dto.WorkOrderDtos.ReportProductionRequest;
import com.factory.mes.entity.DowntimeEvent;
import com.factory.mes.entity.WorkCenter;
import com.factory.mes.entity.WorkOrderOperation;
import com.factory.mes.entity.enums.DowntimeType;
import com.factory.mes.entity.enums.OperationStatus;
import com.factory.mes.entity.enums.ShiftType;
import com.factory.mes.repository.DowntimeEventRepository;
import com.factory.mes.repository.WorkCenterRepository;
import com.factory.mes.repository.WorkOrderOperationRepository;
import com.factory.mes.service.EquipmentOeeService;
import com.factory.mes.service.HrAttendanceService;
import com.factory.mes.service.ShopFloorExecutionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Bộ định tuyến sự kiện chung cho tất cả giao thức phần cứng (TCP Socket, MQTT).
 * Giao thức khung (Frame Protocol) chuẩn:
 *   PULSE|<wcCode>|<goodQty>|<scrapQty>[|<reason>]
 *   ALARM|<wcCode>|<reasonCode>[|<description>]
 *   CLEAR|<wcCode>
 *   CHECKIN|<empCode>[|<shiftType>]
 *   CHECKOUT|<empCode>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MachineEventRouterService {

    private final WorkCenterRepository workCenterRepository;
    private final WorkOrderOperationRepository operationRepository;
    private final DowntimeEventRepository downtimeRepository;
    private final ShopFloorExecutionService shopFloorService;
    private final EquipmentOeeService equipmentOeeService;
    private final HrAttendanceService hrAttendanceService;
    private final MesRealtimeBroadcaster broadcaster;

    public MachineEventMessage routeFrame(String protocol, String rawFrame) {
        String frame = rawFrame != null ? rawFrame.trim() : "";
        if (frame.isEmpty()) {
            return publish(protocol, "UNKNOWN", "", frame, "ERR", "Khung dữ liệu rỗng");
        }
        String[] parts = frame.split("\\|");
        String cmd = parts[0].trim().toUpperCase();
        String target = parts.length > 1 ? parts[1].trim() : "";

        try {
            return switch (cmd) {
                case "PULSE" -> handlePulse(protocol, frame, parts, target);
                case "ALARM" -> handleAlarm(protocol, frame, parts, target);
                case "CLEAR" -> handleClear(protocol, frame, target);
                case "CHECKIN" -> handleCheckIn(protocol, frame, parts, target);
                case "CHECKOUT" -> handleCheckOut(protocol, frame, target);
                default -> publish(protocol, cmd, target, frame, "ERR", "Lệnh không hợp lệ: " + cmd);
            };
        } catch (BusinessException ex) {
            return publish(protocol, cmd, target, frame, "ERR", ex.getMessage());
        } catch (Exception ex) {
            log.error("Lỗi xử lý gói tin [{}] '{}': {}", protocol, frame, ex.getMessage());
            return publish(protocol, cmd, target, frame, "ERR", "Lỗi xử lý: " + ex.getMessage());
        }
    }

    private MachineEventMessage handlePulse(String protocol, String frame, String[] parts, String wcCode) {
        if (parts.length < 4) {
            return publish(protocol, "PULSE", wcCode, frame, "ERR",
                    "Sai cú pháp. Đúng: PULSE|<wcCode>|<goodQty>|<scrapQty>[|<reason>]");
        }
        BigDecimal goodQty = new BigDecimal(parts[2].trim());
        BigDecimal scrapQty = new BigDecimal(parts[3].trim());
        String reason = parts.length >= 5 ? parts[4].trim() : null;

        WorkCenter wc = workCenterRepository.findByCode(wcCode)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy trạm máy: " + wcCode));
        WorkOrderOperation activeOp = operationRepository
                .findFirstByWorkCenterIdAndStatusOrderByStartedAtDesc(wc.getId(), OperationStatus.IN_PROGRESS)
                .orElseThrow(() -> new BusinessException("Trạm máy " + wcCode + " hiện chưa có công đoạn nào đang IN_PROGRESS."));

        shopFloorService.reportProduction(activeOp.getId(), ReportProductionRequest.builder()
                .goodQuantity(goodQty)
                .scrapQuantity(scrapQty)
                .scrapReason(reason)
                .operatorName("PLC-" + wcCode)
                .build());

        return publish(protocol, "PULSE", wcCode, frame, "ACK",
                String.format("Đã cộng tự động +%s đạt / +%s phế vào %s (Bước %d)",
                        goodQty, scrapQty, activeOp.getWorkOrder().getCode(), activeOp.getSequenceOrder()));
    }

    private MachineEventMessage handleAlarm(String protocol, String frame, String[] parts, String wcCode) {
        if (parts.length < 3) {
            return publish(protocol, "ALARM", wcCode, frame, "ERR",
                    "Sai cú pháp. Đúng: ALARM|<wcCode>|<reasonCode>[|<description>]");
        }
        String reasonCode = parts[2].trim();
        String desc = parts.length >= 4 ? parts[3].trim() : "Cảnh báo tự động từ PLC";

        WorkCenter wc = workCenterRepository.findByCode(wcCode)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy trạm máy: " + wcCode));
        equipmentOeeService.reportDowntime(ReportDowntimeRequest.builder()
                .workCenterId(wc.getId())
                .downtimeType(DowntimeType.UNPLANNED)
                .reasonCode(reasonCode)
                .description(desc)
                .reportedBy("PLC-" + wcCode)
                .build());

        return publish(protocol, "ALARM", wcCode, frame, "ACK",
                "Máy " + wcCode + " đã tự động chuyển sang DOWN (" + reasonCode + ")");
    }

    private MachineEventMessage handleClear(String protocol, String frame, String wcCode) {
        WorkCenter wc = workCenterRepository.findByCode(wcCode)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy trạm máy: " + wcCode));
        DowntimeEvent open = downtimeRepository.findFirstByWorkCenterIdAndEndTimeIsNull(wc.getId())
                .orElseThrow(() -> new BusinessException("Trạm máy " + wcCode + " không có sự cố nào đang mở."));

        var resolved = equipmentOeeService.resolveDowntime(open.getId(), ResolveDowntimeRequest.builder()
                .description("Khôi phục tự động từ tín hiệu PLC CLEAR")
                .build());
        return publish(protocol, "CLEAR", wcCode, frame, "ACK",
                "Máy " + wcCode + " đã khôi phục về IDLE (dừng " + resolved.getDurationMinutes() + " phút)");
    }

    private MachineEventMessage handleCheckIn(String protocol, String frame, String[] parts, String empCode) {
        ShiftType shift = parts.length >= 3 ? ShiftType.valueOf(parts[2].trim().toUpperCase()) : null;
        var res = hrAttendanceService.checkIn(CheckInRequest.builder()
                .employeeCode(empCode)
                .shiftType(shift)
                .notes("Tự động từ máy chấm công (" + protocol + ")")
                .build());
        return publish(protocol, "CHECKIN", empCode, frame, "ACK",
                "Đã Check-in " + empCode + " (" + res.getShiftType() + ", muộn " + res.getLateMinutes() + "p)");
    }

    private MachineEventMessage handleCheckOut(String protocol, String frame, String empCode) {
        var res = hrAttendanceService.checkOut(CheckOutRequest.builder()
                .employeeCode(empCode)
                .notes("Tự động từ máy chấm công (" + protocol + ")")
                .build());
        return publish(protocol, "CHECKOUT", empCode, frame, "ACK",
                "Đã Check-out " + empCode + " (" + res.getRegularHours() + "h chuẩn, " + res.getOvertimeHours() + "h OT)");
    }

    private MachineEventMessage publish(String protocol, String eventType, String targetCode,
                                        String rawPayload, String status, String message) {
        MachineEventMessage msg = MachineEventMessage.builder()
                .eventId(UUID.randomUUID().toString().substring(0, 8))
                .protocol(protocol)
                .eventType(eventType)
                .targetCode(targetCode)
                .rawPayload(rawPayload)
                .status(status)
                .message(message)
                .timestamp(LocalDateTime.now())
                .build();
        broadcaster.broadcast(msg);
        return msg;
    }
}
