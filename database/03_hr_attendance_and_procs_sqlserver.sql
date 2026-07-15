-- ============================================================================
-- PHÂN HỆ NHÂN SỰ & CHẤM CÔNG CA KÍP (HR & Time Attendance System)
-- Kèm Stored Procedures T-SQL chốt bảng công tháng & tổng hợp sản lượng MES
-- ============================================================================
USE MES_DB;
GO

-- 15. Bảng Nhân viên nhà máy
IF OBJECT_ID('dbo.employees', 'U') IS NULL
CREATE TABLE dbo.employees (
    id              BIGINT IDENTITY(1,1) PRIMARY KEY,
    employee_code   NVARCHAR(50)    NOT NULL UNIQUE,
    full_name       NVARCHAR(150)   NOT NULL,
    department      NVARCHAR(120)   NOT NULL,
    position        NVARCHAR(100)   NOT NULL,
    default_shift   NVARCHAR(30)    NOT NULL DEFAULT 'DAY_SHIFT', -- OFFICE_HOURS, DAY_SHIFT, NIGHT_SHIFT
    hire_date       DATE            NULL,
    active          BIT             NOT NULL DEFAULT 1,
    created_at      DATETIME2       NOT NULL DEFAULT SYSUTCDATETIME(),
    CONSTRAINT chk_emp_shift CHECK (default_shift IN ('OFFICE_HOURS', 'DAY_SHIFT', 'NIGHT_SHIFT'))
);
GO

-- 16. Bảng Dữ liệu Chấm công & Tính Tăng ca (OT)
IF OBJECT_ID('dbo.attendance_records', 'U') IS NULL
CREATE TABLE dbo.attendance_records (
    id                  BIGINT IDENTITY(1,1) PRIMARY KEY,
    employee_id         BIGINT          NOT NULL,
    work_date           DATE            NOT NULL,
    shift_type          NVARCHAR(30)    NOT NULL,
    check_in_time       DATETIME2       NOT NULL,
    check_out_time      DATETIME2       NULL,
    regular_hours       DECIMAL(6,2)    NOT NULL DEFAULT 0.00,
    overtime_hours      DECIMAL(6,2)    NOT NULL DEFAULT 0.00,
    night_shift_hours   DECIMAL(6,2)    NOT NULL DEFAULT 0.00,
    late_minutes        INT             NOT NULL DEFAULT 0,
    early_leave_minutes INT             NOT NULL DEFAULT 0,
    status              NVARCHAR(30)    NOT NULL, -- WORKING, PRESENT, LATE, EARLY_LEAVE, ABSENT
    notes               NVARCHAR(300)   NULL,
    CONSTRAINT fk_att_emp FOREIGN KEY (employee_id) REFERENCES dbo.employees(id),
    CONSTRAINT uq_att_emp_date UNIQUE (employee_id, work_date)
);
GO

CREATE INDEX idx_att_work_date ON dbo.attendance_records(work_date, status);
GO

-- ============================================================================
-- STORED PROCEDURE 1: Chốt Bảng Công & Tăng Ca Tháng (HR System Report)
-- ============================================================================
CREATE OR ALTER PROCEDURE dbo.sp_CalculateMonthlyTimesheet
    @FromDate DATE,
    @ToDate   DATE
AS
BEGIN
    SET NOCOUNT ON;

    SELECT
        e.employee_code                                         AS EmployeeCode,
        e.full_name                                             AS FullName,
        e.department                                            AS Department,
        e.position                                              AS Position,
        COUNT(CASE WHEN a.check_out_time IS NOT NULL THEN 1 END) AS WorkingDays,
        COUNT(CASE WHEN a.late_minutes > 0 THEN 1 END)          AS LateDays,
        ISNULL(SUM(a.late_minutes), 0)                          AS TotalLateMinutes,
        ISNULL(SUM(a.regular_hours), 0)                         AS TotalRegularHours,
        ISNULL(SUM(a.overtime_hours), 0)                        AS TotalOvertimeHours,
        ISNULL(SUM(a.night_shift_hours), 0)                     AS TotalNightShiftHours,
        CAST(ISNULL(SUM(a.regular_hours), 0) / 8.0 AS DECIMAL(8,2)) AS StandardWorkdayEquivalent
    FROM dbo.employees e
    LEFT JOIN dbo.attendance_records a
        ON a.employee_id = e.id
       AND a.work_date BETWEEN @FromDate AND @ToDate
    WHERE e.active = 1
    GROUP BY e.employee_code, e.full_name, e.department, e.position
    ORDER BY e.department, e.employee_code;
END
GO

-- ============================================================================
-- STORED PROCEDURE 2: Báo cáo Tổng hợp Sản lượng & Tỷ lệ Lỗi theo Dây chuyền
-- ============================================================================
CREATE OR ALTER PROCEDURE dbo.sp_GetLineProductionYield
    @FromTime DATETIME2,
    @ToTime   DATETIME2
AS
BEGIN
    SET NOCOUNT ON;

    SELECT
        pl.code                                                 AS LineCode,
        pl.name                                                 AS LineName,
        wc.code                                                 AS WorkCenterCode,
        SUM(lg.good_quantity)                                   AS TotalGoodQty,
        SUM(lg.scrap_quantity)                                  AS TotalScrapQty,
        SUM(lg.good_quantity + lg.scrap_quantity)               AS TotalProcessedQty,
        CASE
            WHEN SUM(lg.good_quantity + lg.scrap_quantity) > 0
            THEN CAST(SUM(lg.good_quantity) * 100.0 / SUM(lg.good_quantity + lg.scrap_quantity) AS DECIMAL(6,2))
            ELSE 0.00
        END                                                     AS FirstPassYieldPercent
    FROM dbo.production_logs lg
    INNER JOIN dbo.work_centers wc ON wc.id = lg.work_center_id
    INNER JOIN dbo.production_lines pl ON pl.id = wc.production_line_id
    WHERE lg.logged_at BETWEEN @FromTime AND @ToTime
    GROUP BY pl.code, pl.name, wc.code
    ORDER BY pl.code, wc.code;
END
GO
