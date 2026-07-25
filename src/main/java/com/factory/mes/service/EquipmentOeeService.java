package com.factory.mes.service;

import com.factory.mes.common.BusinessException;
import com.factory.mes.dto.EquipmentDtos.*;
import com.factory.mes.entity.DowntimeEvent;
import com.factory.mes.entity.ProductionLog;
import com.factory.mes.entity.WorkCenter;
import com.factory.mes.entity.enums.DowntimeType;
import com.factory.mes.entity.enums.MachineStatus;
import com.factory.mes.repository.DowntimeEventRepository;
import com.factory.mes.repository.ProductionLogRepository;
import com.factory.mes.repository.WorkCenterRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class EquipmentOeeService {

    private final WorkCenterRepository workCenterRepository;
    private final DowntimeEventRepository downtimeRepository;
    private final ProductionLogRepository productionLogRepository;

    @Transactional
    public DowntimeResponse reportDowntime(ReportDowntimeRequest req) {
        WorkCenter wc = workCenterRepository.findById(req.getWorkCenterId())
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy trạm máy ID=" + req.getWorkCenterId()));
        if (downtimeRepository.findFirstByWorkCenterIdAndEndTimeIsNull(wc.getId()).isPresent()) {
            throw BusinessException.conflict("Trạm máy " + wc.getCode() + " đang có một sự cố dừng máy chưa đóng.");
        }

        wc.setStatus(req.getDowntimeType() == DowntimeType.UNPLANNED ? MachineStatus.DOWN : MachineStatus.MAINTENANCE);
        workCenterRepository.save(wc);

        DowntimeEvent event = DowntimeEvent.builder()
                .workCenter(wc)
                .downtimeType(req.getDowntimeType())
                .reasonCode(req.getReasonCode().trim())
                .description(req.getDescription())
                .startTime(req.getStartTime() != null ? req.getStartTime() : LocalDateTime.now())
                .reportedBy(req.getReportedBy().trim())
                .build();
        return toResponse(downtimeRepository.save(event));
    }

    @Transactional
    public DowntimeResponse resolveDowntime(Long downtimeId, ResolveDowntimeRequest req) {
        DowntimeEvent event = downtimeRepository.findById(downtimeId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy sự kiện dừng máy ID=" + downtimeId));
        if (event.getEndTime() != null) {
            throw new BusinessException("Sự kiện dừng máy này đã được đóng trước đó.");
        }

        LocalDateTime endTime = (req != null && req.getEndTime() != null) ? req.getEndTime() : LocalDateTime.now();
        if (endTime.isBefore(event.getStartTime())) {
            throw new BusinessException("Thời gian kết thúc phải sau thời gian bắt đầu dừng máy.");
        }

        long seconds = Duration.between(event.getStartTime(), endTime).getSeconds();
        BigDecimal minutes = BigDecimal.valueOf(seconds)
                .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
        event.setEndTime(endTime);
        event.setDurationMinutes(minutes);
        if (req != null && req.getDescription() != null && !req.getDescription().isBlank()) {
            event.setDescription(req.getDescription());
        }
        downtimeRepository.save(event);

        WorkCenter wc = event.getWorkCenter();
        wc.setStatus(MachineStatus.IDLE);
        workCenterRepository.save(wc);

        return toResponse(event);
    }

    @Transactional(readOnly = true)
    public List<DowntimeResponse> listDowntimes(Long workCenterId, boolean activeOnly) {
        List<DowntimeEvent> events;
        if (activeOnly) {
            events = downtimeRepository.findByEndTimeIsNullOrderByStartTimeDesc();
        } else if (workCenterId != null) {
            events = downtimeRepository.findByWorkCenterIdOrderByStartTimeDesc(workCenterId);
        } else {
            events = downtimeRepository.findAll().stream()
                    .sorted(Comparator.comparing(DowntimeEvent::getStartTime).reversed())
                    .toList();
        }
        return events.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public OeeReportResponse calculateWorkCenterOee(Long workCenterId, LocalDateTime fromTime, LocalDateTime toTime, BigDecimal plannedWindowMinutes) {
        WorkCenter wc = workCenterRepository.findById(workCenterId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy trạm máy ID=" + workCenterId));

        LocalDateTime effectiveTo = toTime != null ? toTime : LocalDateTime.now();
        LocalDateTime effectiveFrom = fromTime != null ? fromTime : effectiveTo.minusHours(8);
        BigDecimal windowMins = (plannedWindowMinutes != null && plannedWindowMinutes.compareTo(BigDecimal.ZERO) > 0)
                ? plannedWindowMinutes
                : BigDecimal.valueOf(Math.max(1, Duration.between(effectiveFrom, effectiveTo).toMinutes()));

        // Tính tổng thời gian dừng máy giao cắt với khoảng [effectiveFrom, effectiveTo]
        List<DowntimeEvent> events = downtimeRepository.findByWorkCenterIdAndStartTimeLessThanEqual(workCenterId, effectiveTo);
        long plannedDownSeconds = 0L;
        long unplannedDownSeconds = 0L;
        for (DowntimeEvent ev : events) {
            LocalDateTime evEnd = ev.getEndTime() != null ? ev.getEndTime() : effectiveTo;
            if (evEnd.isBefore(effectiveFrom)) {
                continue;
            }
            LocalDateTime overlapStart = ev.getStartTime().isBefore(effectiveFrom) ? effectiveFrom : ev.getStartTime();
            LocalDateTime overlapEnd = evEnd.isAfter(effectiveTo) ? effectiveTo : evEnd;
            long secs = Math.max(0, Duration.between(overlapStart, overlapEnd).getSeconds());
            if (ev.getDowntimeType() == DowntimeType.PLANNED) {
                plannedDownSeconds += secs;
            } else {
                unplannedDownSeconds += secs;
            }
        }

        BigDecimal plannedDownMins = BigDecimal.valueOf(plannedDownSeconds).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
        BigDecimal unplannedDownMins = BigDecimal.valueOf(unplannedDownSeconds).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);

        BigDecimal plannedProductionMins = windowMins.subtract(plannedDownMins).max(BigDecimal.ZERO);
        BigDecimal runTimeMins = plannedProductionMins.subtract(unplannedDownMins).max(BigDecimal.ZERO);
        BigDecimal runTimeSecs = runTimeMins.multiply(BigDecimal.valueOf(60));

        List<ProductionLog> logs = productionLogRepository.findByWorkCenterIdAndLoggedAtBetween(workCenterId, effectiveFrom, effectiveTo);
        BigDecimal goodQty = logs.stream().map(ProductionLog::getGoodQuantity).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal scrapQty = logs.stream().map(ProductionLog::getScrapQuantity).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalQty = goodQty.add(scrapQty);

        // A = Run Time / Planned Production Time
        BigDecimal availability = plannedProductionMins.compareTo(BigDecimal.ZERO) > 0
                ? runTimeMins.divide(plannedProductionMins, 6, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        // P = (Ideal Cycle Time * Total Count) / Run Time
        BigDecimal performance;
        if (runTimeSecs.compareTo(BigDecimal.ZERO) > 0 && totalQty.compareTo(BigDecimal.ZERO) > 0) {
            performance = wc.getIdealCycleTimeSeconds().multiply(totalQty)
                    .divide(runTimeSecs, 6, RoundingMode.HALF_UP);
            if (performance.compareTo(BigDecimal.ONE) > 0) {
                performance = BigDecimal.ONE; // Giới hạn 100% theo chuẩn hiển thị OEE
            }
        } else {
            performance = BigDecimal.ZERO;
        }

        // Q = Good Count / Total Count
        BigDecimal quality = totalQty.compareTo(BigDecimal.ZERO) > 0
                ? goodQty.divide(totalQty, 6, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        BigDecimal oee = availability.multiply(performance).multiply(quality);

        return OeeReportResponse.builder()
                .workCenterId(wc.getId())
                .workCenterCode(wc.getCode())
                .workCenterName(wc.getName())
                .fromTime(effectiveFrom)
                .toTime(effectiveTo)
                .plannedWindowMinutes(windowMins.setScale(2, RoundingMode.HALF_UP))
                .plannedDowntimeMinutes(plannedDownMins)
                .unplannedDowntimeMinutes(unplannedDownMins)
                .runTimeMinutes(runTimeMins.setScale(2, RoundingMode.HALF_UP))
                .idealCycleTimeSeconds(wc.getIdealCycleTimeSeconds())
                .goodQuantity(goodQty.setScale(2, RoundingMode.HALF_UP))
                .scrapQuantity(scrapQty.setScale(2, RoundingMode.HALF_UP))
                .totalQuantity(totalQty.setScale(2, RoundingMode.HALF_UP))
                .availabilityPercent(toPercent(availability))
                .performancePercent(toPercent(performance))
                .qualityPercent(toPercent(quality))
                .oeePercent(toPercent(oee))
                .build();
    }

    private BigDecimal toPercent(BigDecimal ratio) {
        return ratio.multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP);
    }

    private DowntimeResponse toResponse(DowntimeEvent e) {
        return DowntimeResponse.builder()
                .id(e.getId())
                .workCenterId(e.getWorkCenter().getId())
                .workCenterCode(e.getWorkCenter().getCode())
                .workCenterName(e.getWorkCenter().getName())
                .downtimeType(e.getDowntimeType())
                .reasonCode(e.getReasonCode())
                .description(e.getDescription())
                .startTime(e.getStartTime())
                .endTime(e.getEndTime())
                .durationMinutes(e.getDurationMinutes())
                .reportedBy(e.getReportedBy())
                .build();
    }
}
