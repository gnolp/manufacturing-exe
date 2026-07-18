package com.factory.mes.entity;

import com.factory.mes.entity.enums.DowntimeType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "downtime_events")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DowntimeEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "work_center_id", nullable = false)
    private WorkCenter workCenter;

    @Enumerated(EnumType.STRING)
    @Column(name = "downtime_type", nullable = false, length = 20)
    private DowntimeType downtimeType;

    @Column(name = "reason_code", nullable = false, length = 64)
    private String reasonCode;

    @Column(length = 500)
    private String description;

    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;

    @Column(name = "end_time")
    private LocalDateTime endTime;

    @Column(name = "duration_minutes", precision = 10, scale = 2)
    private BigDecimal durationMinutes;

    @Column(name = "reported_by", nullable = false, length = 120)
    private String reportedBy;
}
