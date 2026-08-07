-- ============================================================================
-- STORED PROCEDURES T-SQL CHO HỆ THỐNG MES (Microsoft SQL Server)
-- ============================================================================
USE MES_DB;
GO

-- Báo cáo Tổng hợp Sản lượng & Tỷ lệ Đạt (First Pass Yield) theo Dây chuyền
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
