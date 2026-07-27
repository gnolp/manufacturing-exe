package com.factory.mes.controller;

import com.factory.mes.common.ApiResponse;
import com.factory.mes.dto.HrAttendanceDtos.*;
import com.factory.mes.service.HrAttendanceService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/hr")
@RequiredArgsConstructor
@Tag(name = "8. HR & Time Attendance", description = "Hệ thống Nhân sự, Phân ca & Chấm công tính OT nhà máy")
public class HrAttendanceController {

    private final HrAttendanceService hrAttendanceService;

    @GetMapping("/employees")
    public ApiResponse<List<EmployeeResponse>> listEmployees() {
        return ApiResponse.ok(hrAttendanceService.listEmployees());
    }

    @PostMapping("/employees")
    public ResponseEntity<ApiResponse<EmployeeResponse>> createEmployee(@Valid @RequestBody CreateEmployeeRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Tạo hồ sơ nhân sự thành công", hrAttendanceService.createEmployee(req)));
    }

    @PostMapping("/attendance/check-in")
    public ResponseEntity<ApiResponse<AttendanceRecordResponse>> checkIn(@Valid @RequestBody CheckInRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Chấm công vào ca (Check-in) thành công", hrAttendanceService.checkIn(req)));
    }

    @PostMapping("/attendance/check-out")
    public ApiResponse<AttendanceRecordResponse> checkOut(@Valid @RequestBody CheckOutRequest req) {
        return ApiResponse.ok("Chấm công tan ca (Check-out) & tính OT thành công", hrAttendanceService.checkOut(req));
    }

    @GetMapping("/attendance/records")
    public ApiResponse<List<AttendanceRecordResponse>> listRecords(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ApiResponse.ok(hrAttendanceService.listAttendance(from, to));
    }

    @GetMapping("/attendance/timesheet")
    public ApiResponse<TimesheetReportResponse> getTimesheet(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ApiResponse.ok(hrAttendanceService.calculateTimesheet(from, to));
    }
}
