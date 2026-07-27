package com.factory.mes.service;

import com.factory.mes.common.BusinessException;
import com.factory.mes.dto.HrAttendanceDtos.*;
import com.factory.mes.entity.AttendanceRecord;
import com.factory.mes.entity.Employee;
import com.factory.mes.entity.enums.AttendanceStatus;
import com.factory.mes.entity.enums.ShiftType;
import com.factory.mes.repository.AttendanceRecordRepository;
import com.factory.mes.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class HrAttendanceService {

    private static final BigDecimal STANDARD_DAILY_HOURS = BigDecimal.valueOf(8);

    private final EmployeeRepository employeeRepository;
    private final AttendanceRecordRepository attendanceRepository;

    @Transactional
    public EmployeeResponse createEmployee(CreateEmployeeRequest req) {
        if (employeeRepository.existsByEmployeeCode(req.getEmployeeCode().trim())) {
            throw BusinessException.conflict("Mã nhân viên đã tồn tại: " + req.getEmployeeCode());
        }
        Employee emp = Employee.builder()
                .employeeCode(req.getEmployeeCode().trim())
                .fullName(req.getFullName().trim())
                .department(req.getDepartment().trim())
                .position(req.getPosition().trim())
                .defaultShift(req.getDefaultShift())
                .hireDate(req.getHireDate() != null ? req.getHireDate() : LocalDate.now())
                .active(true)
                .build();
        return toEmployeeResponse(employeeRepository.save(emp));
    }

    @Transactional(readOnly = true)
    public List<EmployeeResponse> listEmployees() {
        return employeeRepository.findAll().stream().map(this::toEmployeeResponse).toList();
    }

    @Transactional
    public AttendanceRecordResponse checkIn(CheckInRequest req) {
        Employee emp = employeeRepository.findByEmployeeCode(req.getEmployeeCode().trim())
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy mã nhân viên: " + req.getEmployeeCode()));
        if (!Boolean.TRUE.equals(emp.getActive())) {
            throw new BusinessException("Nhân viên đã nghỉ việc, không thể chấm công: " + emp.getEmployeeCode());
        }

        LocalDateTime checkInTime = req.getCheckInTime() != null ? req.getCheckInTime() : LocalDateTime.now();
        LocalDate workDate = req.getWorkDate() != null ? req.getWorkDate() : checkInTime.toLocalDate();
        ShiftType shift = req.getShiftType() != null ? req.getShiftType() : emp.getDefaultShift();

        if (attendanceRepository.findByEmployeeIdAndWorkDate(emp.getId(), workDate).isPresent()) {
            throw BusinessException.conflict("Nhân viên " + emp.getEmployeeCode() + " đã chấm công ngày " + workDate);
        }

        LocalDateTime scheduledStart = LocalDateTime.of(workDate, shift.getStartTime());
        long diffMins = Duration.between(scheduledStart, checkInTime).toMinutes();
        int lateMins = (int) Math.max(0, diffMins);

        AttendanceRecord record = AttendanceRecord.builder()
                .employee(emp)
                .workDate(workDate)
                .shiftType(shift)
                .checkInTime(checkInTime)
                .lateMinutes(lateMins)
                .status(AttendanceStatus.WORKING)
                .notes(req.getNotes())
                .build();
        return toRecordResponse(attendanceRepository.save(record));
    }

    @Transactional
    public AttendanceRecordResponse checkOut(CheckOutRequest req) {
        Employee emp = employeeRepository.findByEmployeeCode(req.getEmployeeCode().trim())
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy mã nhân viên: " + req.getEmployeeCode()));
        LocalDateTime checkOutTime = req.getCheckOutTime() != null ? req.getCheckOutTime() : LocalDateTime.now();
        LocalDate workDate = req.getWorkDate() != null ? req.getWorkDate() : checkOutTime.toLocalDate();

        AttendanceRecord record = attendanceRepository.findByEmployeeIdAndWorkDate(emp.getId(), workDate)
                .orElseThrow(() -> BusinessException.notFound(
                        "Không tìm thấy dữ liệu Check-in của nhân viên " + emp.getEmployeeCode() + " ngày " + workDate));

        if (!checkOutTime.isAfter(record.getCheckInTime())) {
            throw new BusinessException("Giờ Check-out phải sau giờ Check-in.");
        }

        ShiftType shift = record.getShiftType();
        LocalDateTime scheduledEnd = shift == ShiftType.NIGHT_SHIFT
                ? LocalDateTime.of(workDate.plusDays(1), shift.getEndTime())
                : LocalDateTime.of(workDate, shift.getEndTime());

        int earlyLeaveMins = (int) Math.max(0, Duration.between(checkOutTime, scheduledEnd).toMinutes());

        long rawWorkedMinutes = Duration.between(record.getCheckInTime(), checkOutTime).toMinutes();
        // Chỉ trừ giờ nghỉ giữa ca nếu tổng thời gian có mặt > 5 giờ
        long netWorkedMinutes = rawWorkedMinutes > 300
                ? Math.max(0, rawWorkedMinutes - shift.getBreakMinutes())
                : Math.max(0, rawWorkedMinutes);

        BigDecimal totalHours = BigDecimal.valueOf(netWorkedMinutes)
                .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
        BigDecimal regularHours = totalHours.min(STANDARD_DAILY_HOURS);
        BigDecimal overtimeHours = totalHours.subtract(STANDARD_DAILY_HOURS).max(BigDecimal.ZERO);
        BigDecimal nightHours = shift == ShiftType.NIGHT_SHIFT ? totalHours : BigDecimal.ZERO;

        AttendanceStatus finalStatus = AttendanceStatus.PRESENT;
        if (record.getLateMinutes() > 0) {
            finalStatus = AttendanceStatus.LATE;
        } else if (earlyLeaveMins > 0) {
            finalStatus = AttendanceStatus.EARLY_LEAVE;
        }

        record.setCheckOutTime(checkOutTime);
        record.setEarlyLeaveMinutes(earlyLeaveMins);
        record.setRegularHours(regularHours);
        record.setOvertimeHours(overtimeHours);
        record.setNightShiftHours(nightHours);
        record.setStatus(finalStatus);
        if (req.getNotes() != null && !req.getNotes().isBlank()) {
            record.setNotes((record.getNotes() != null ? record.getNotes() + " | " : "") + req.getNotes());
        }
        return toRecordResponse(attendanceRepository.save(record));
    }

    @Transactional(readOnly = true)
    public List<AttendanceRecordResponse> listAttendance(LocalDate from, LocalDate to) {
        LocalDate effectiveTo = to != null ? to : LocalDate.now();
        LocalDate effectiveFrom = from != null ? from : effectiveTo.minusDays(30);
        return attendanceRepository.findByWorkDateBetweenOrderByWorkDateDescCheckInTimeDesc(effectiveFrom, effectiveTo)
                .stream().map(this::toRecordResponse).toList();
    }

    @Transactional(readOnly = true)
    public TimesheetReportResponse calculateTimesheet(LocalDate from, LocalDate to) {
        LocalDate effectiveTo = to != null ? to : LocalDate.now();
        LocalDate effectiveFrom = from != null ? from : effectiveTo.withDayOfMonth(1);

        List<AttendanceRecord> records = attendanceRepository
                .findByWorkDateBetweenOrderByWorkDateDescCheckInTimeDesc(effectiveFrom, effectiveTo);

        Map<Long, List<AttendanceRecord>> byEmp = new LinkedHashMap<>();
        for (AttendanceRecord r : records) {
            byEmp.computeIfAbsent(r.getEmployee().getId(), k -> new ArrayList<>()).add(r);
        }

        List<EmployeeTimesheetSummary> summaries = new ArrayList<>();
        for (Employee emp : employeeRepository.findAll()) {
            List<AttendanceRecord> empRecords = byEmp.getOrDefault(emp.getId(), List.of());
            int workingDays = (int) empRecords.stream().filter(r -> r.getCheckOutTime() != null).count();
            int lateDays = (int) empRecords.stream().filter(r -> r.getLateMinutes() > 0).count();
            int totalLateMins = empRecords.stream().mapToInt(AttendanceRecord::getLateMinutes).sum();
            BigDecimal reg = empRecords.stream().map(AttendanceRecord::getRegularHours).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal ot = empRecords.stream().map(AttendanceRecord::getOvertimeHours).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal night = empRecords.stream().map(AttendanceRecord::getNightShiftHours).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal workdaysEq = reg.divide(STANDARD_DAILY_HOURS, 2, RoundingMode.HALF_UP);

            summaries.add(EmployeeTimesheetSummary.builder()
                    .employeeCode(emp.getEmployeeCode())
                    .fullName(emp.getFullName())
                    .department(emp.getDepartment())
                    .position(emp.getPosition())
                    .workingDays(workingDays)
                    .lateDays(lateDays)
                    .totalLateMinutes(totalLateMins)
                    .totalRegularHours(reg.setScale(2, RoundingMode.HALF_UP))
                    .totalOvertimeHours(ot.setScale(2, RoundingMode.HALF_UP))
                    .totalNightShiftHours(night.setScale(2, RoundingMode.HALF_UP))
                    .standardWorkdayEquivalent(workdaysEq)
                    .build());
        }

        return TimesheetReportResponse.builder()
                .fromDate(effectiveFrom)
                .toDate(effectiveTo)
                .totalEmployeesCalculated(summaries.size())
                .summaries(summaries)
                .build();
    }

    private EmployeeResponse toEmployeeResponse(Employee e) {
        return EmployeeResponse.builder()
                .id(e.getId())
                .employeeCode(e.getEmployeeCode())
                .fullName(e.getFullName())
                .department(e.getDepartment())
                .position(e.getPosition())
                .defaultShift(e.getDefaultShift())
                .hireDate(e.getHireDate())
                .active(e.getActive())
                .build();
    }

    private AttendanceRecordResponse toRecordResponse(AttendanceRecord r) {
        return AttendanceRecordResponse.builder()
                .id(r.getId())
                .employeeId(r.getEmployee().getId())
                .employeeCode(r.getEmployee().getEmployeeCode())
                .fullName(r.getEmployee().getFullName())
                .department(r.getEmployee().getDepartment())
                .workDate(r.getWorkDate())
                .shiftType(r.getShiftType())
                .checkInTime(r.getCheckInTime())
                .checkOutTime(r.getCheckOutTime())
                .regularHours(r.getRegularHours())
                .overtimeHours(r.getOvertimeHours())
                .nightShiftHours(r.getNightShiftHours())
                .lateMinutes(r.getLateMinutes())
                .earlyLeaveMinutes(r.getEarlyLeaveMinutes())
                .status(r.getStatus())
                .notes(r.getNotes())
                .build();
    }
}
