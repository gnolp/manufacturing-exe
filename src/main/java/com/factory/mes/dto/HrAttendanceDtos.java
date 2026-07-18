package com.factory.mes.dto;

import com.factory.mes.entity.enums.AttendanceStatus;
import com.factory.mes.entity.enums.ShiftType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class HrAttendanceDtos {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CreateEmployeeRequest {
        @NotBlank private String employeeCode;
        @NotBlank private String fullName;
        @NotBlank private String department;
        @NotBlank private String position;
        @NotNull private ShiftType defaultShift;
        private LocalDate hireDate;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class EmployeeResponse {
        private Long id;
        private String employeeCode;
        private String fullName;
        private String department;
        private String position;
        private ShiftType defaultShift;
        private LocalDate hireDate;
        private Boolean active;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CheckInRequest {
        @NotBlank private String employeeCode;
        private LocalDate workDate;
        private ShiftType shiftType;
        private LocalDateTime checkInTime;
        private String notes;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CheckOutRequest {
        @NotBlank private String employeeCode;
        private LocalDate workDate;
        private LocalDateTime checkOutTime;
        private String notes;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class AttendanceRecordResponse {
        private Long id;
        private Long employeeId;
        private String employeeCode;
        private String fullName;
        private String department;
        private LocalDate workDate;
        private ShiftType shiftType;
        private LocalDateTime checkInTime;
        private LocalDateTime checkOutTime;
        private BigDecimal regularHours;
        private BigDecimal overtimeHours;
        private BigDecimal nightShiftHours;
        private Integer lateMinutes;
        private Integer earlyLeaveMinutes;
        private AttendanceStatus status;
        private String notes;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class EmployeeTimesheetSummary {
        private String employeeCode;
        private String fullName;
        private String department;
        private String position;
        private int workingDays;
        private int lateDays;
        private int totalLateMinutes;
        private BigDecimal totalRegularHours;
        private BigDecimal totalOvertimeHours;
        private BigDecimal totalNightShiftHours;
        private BigDecimal standardWorkdayEquivalent; // Quy đổi công chuẩn (regularHours / 8)
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TimesheetReportResponse {
        private LocalDate fromDate;
        private LocalDate toDate;
        private int totalEmployeesCalculated;
        private List<EmployeeTimesheetSummary> summaries;
    }
}
