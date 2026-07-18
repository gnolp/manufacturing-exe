package com.factory.mes.repository;

import com.factory.mes.entity.DowntimeEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface DowntimeEventRepository extends JpaRepository<DowntimeEvent, Long> {
    List<DowntimeEvent> findByWorkCenterIdOrderByStartTimeDesc(Long workCenterId);
    List<DowntimeEvent> findByEndTimeIsNullOrderByStartTimeDesc();
    Optional<DowntimeEvent> findFirstByWorkCenterIdAndEndTimeIsNull(Long workCenterId);
    List<DowntimeEvent> findByWorkCenterIdAndStartTimeLessThanEqual(Long workCenterId, LocalDateTime to);
}
