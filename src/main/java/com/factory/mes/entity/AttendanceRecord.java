package com.factory.mes.entity;

import com.factory.mes.entity.enums.AttendanceStatus;
import com.factory.mes.entity.enums.ShiftType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "attendance_records", uniqueConstraints = {
        @UniqueConstraint(name = "uq_att_emp_date", columnNames = {"employee_id", "work_date"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AttendanceRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @Column(name = "work_date", nullable = false)
    private LocalDate workDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "shift_type", nullable = false, length = 30)
    private ShiftType shiftType;

    @Column(name = "check_in_time", nullable = false)
    private LocalDateTime checkInTime;

    @Column(name = "check_out_time")
    private LocalDateTime checkOutTime;

    @Builder.Default
    @Column(name = "regular_hours", nullable = false, precision = 6, scale = 2)
    private BigDecimal regularHours = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "overtime_hours", nullable = false, precision = 6, scale = 2)
    private BigDecimal overtimeHours = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "night_shift_hours", nullable = false, precision = 6, scale = 2)
    private BigDecimal nightShiftHours = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "late_minutes", nullable = false)
    private Integer lateMinutes = 0;

    @Builder.Default
    @Column(name = "early_leave_minutes", nullable = false)
    private Integer earlyLeaveMinutes = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AttendanceStatus status;

    @Column(length = 300)
    private String notes;
}
