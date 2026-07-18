package com.factory.mes.entity.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.time.LocalTime;

@Getter
@RequiredArgsConstructor
public enum ShiftType {
    OFFICE_HOURS("Ca Hành chính", LocalTime.of(8, 0), LocalTime.of(17, 0), 60),
    DAY_SHIFT("Ca Ngày SX", LocalTime.of(8, 0), LocalTime.of(20, 0), 60),
    NIGHT_SHIFT("Ca Đêm SX", LocalTime.of(20, 0), LocalTime.of(8, 0), 60);

    private final String label;
    private final LocalTime startTime;
    private final LocalTime endTime;
    private final int breakMinutes;
}
