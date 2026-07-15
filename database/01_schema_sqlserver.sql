-- ============================================================================
-- HỆ THỐNG MES (Manufacturing Execution System) - Microsoft SQL Server DDL
-- Chuẩn hóa 3NF | 14 bảng | Unicode NVARCHAR | DATETIME2 | Optimistic Locking
-- ============================================================================

IF NOT EXISTS (SELECT name FROM sys.databases WHERE name = N'MES_DB')
BEGIN
    CREATE DATABASE MES_DB COLLATE Vietnamese_CI_AS;
END
GO

USE MES_DB;
GO

-- 1. Bảng Sản phẩm / Vật tư / Bán thành phẩm / Thành phẩm
IF OBJECT_ID('dbo.products', 'U') IS NULL
CREATE TABLE dbo.products (
    id              BIGINT IDENTITY(1,1) PRIMARY KEY,
    code            NVARCHAR(64)    NOT NULL UNIQUE,
    name            NVARCHAR(200)   NOT NULL,
    product_type    NVARCHAR(30)    NOT NULL, -- RAW_MATERIAL, SEMI_FINISHED, FINISHED_GOOD
    uom             NVARCHAR(30)    NOT NULL, -- PCS, KG, M, SET...
    description     NVARCHAR(500)   NULL,
    active          BIT             NOT NULL DEFAULT 1,
    created_at      DATETIME2       NOT NULL DEFAULT SYSUTCDATETIME(),
    CONSTRAINT chk_products_type CHECK (product_type IN ('RAW_MATERIAL', 'SEMI_FINISHED', 'FINISHED_GOOD'))
);
GO

-- 2. Bảng Dây chuyền sản xuất
IF OBJECT_ID('dbo.production_lines', 'U') IS NULL
CREATE TABLE dbo.production_lines (
    id              BIGINT IDENTITY(1,1) PRIMARY KEY,
    code            NVARCHAR(64)    NOT NULL UNIQUE,
    name            NVARCHAR(200)   NOT NULL,
    department      NVARCHAR(120)   NULL,
    active          BIT             NOT NULL DEFAULT 1,
    created_at      DATETIME2       NOT NULL DEFAULT SYSUTCDATETIME()
);
GO

-- 3. Bảng Trạm máy / Thiết bị sản xuất
IF OBJECT_ID('dbo.work_centers', 'U') IS NULL
CREATE TABLE dbo.work_centers (
    id                          BIGINT IDENTITY(1,1) PRIMARY KEY,
    code                        NVARCHAR(64)    NOT NULL UNIQUE,
    name                        NVARCHAR(200)   NOT NULL,
    production_line_id          BIGINT          NOT NULL,
    status                      NVARCHAR(30)    NOT NULL DEFAULT 'IDLE', -- IDLE, RUNNING, DOWN, MAINTENANCE
    ideal_cycle_time_seconds    DECIMAL(10,2)   NOT NULL DEFAULT 30.00,
    active                      BIT             NOT NULL DEFAULT 1,
    version                     BIGINT          NOT NULL DEFAULT 0,
    CONSTRAINT fk_wc_line FOREIGN KEY (production_line_id) REFERENCES dbo.production_lines(id),
    CONSTRAINT chk_wc_status CHECK (status IN ('IDLE', 'RUNNING', 'DOWN', 'MAINTENANCE')),
    CONSTRAINT chk_wc_cycle_time CHECK (ideal_cycle_time_seconds > 0)
);
GO

-- 4. Bảng Định mức NVL Header (Bill of Materials)
IF OBJECT_ID('dbo.bom_headers', 'U') IS NULL
CREATE TABLE dbo.bom_headers (
    id              BIGINT IDENTITY(1,1) PRIMARY KEY,
    code            NVARCHAR(64)    NOT NULL UNIQUE,
    product_id      BIGINT          NOT NULL,
    revision        NVARCHAR(20)    NOT NULL DEFAULT 'v1.0',
    active          BIT             NOT NULL DEFAULT 1,
    notes           NVARCHAR(500)   NULL,
    created_at      DATETIME2       NOT NULL DEFAULT SYSUTCDATETIME(),
    CONSTRAINT fk_bom_product FOREIGN KEY (product_id) REFERENCES dbo.products(id)
);
GO

-- 5. Bảng Chi tiết Định mức NVL
IF OBJECT_ID('dbo.bom_items', 'U') IS NULL
CREATE TABLE dbo.bom_items (
    id                      BIGINT IDENTITY(1,1) PRIMARY KEY,
    bom_header_id           BIGINT          NOT NULL,
    component_product_id    BIGINT          NOT NULL,
    quantity_per_unit       DECIMAL(18,4)   NOT NULL,
    scrap_rate_percent      DECIMAL(6,2)    NOT NULL DEFAULT 0.00,
    CONSTRAINT fk_bomi_header FOREIGN KEY (bom_header_id) REFERENCES dbo.bom_headers(id) ON DELETE CASCADE,
    CONSTRAINT fk_bomi_component FOREIGN KEY (component_product_id) REFERENCES dbo.products(id),
    CONSTRAINT chk_bomi_qty CHECK (quantity_per_unit > 0),
    CONSTRAINT chk_bomi_scrap CHECK (scrap_rate_percent >= 0 AND scrap_rate_percent < 100),
    CONSTRAINT uq_bomi_header_comp UNIQUE (bom_header_id, component_product_id)
);
GO

-- 6. Bảng Quy trình Công nghệ (Routing)
IF OBJECT_ID('dbo.routings', 'U') IS NULL
CREATE TABLE dbo.routings (
    id              BIGINT IDENTITY(1,1) PRIMARY KEY,
    code            NVARCHAR(64)    NOT NULL UNIQUE,
    product_id      BIGINT          NOT NULL,
    revision        NVARCHAR(20)    NOT NULL DEFAULT 'v1.0',
    active          BIT             NOT NULL DEFAULT 1,
    description     NVARCHAR(500)   NULL,
    created_at      DATETIME2       NOT NULL DEFAULT SYSUTCDATETIME(),
    CONSTRAINT fk_routing_product FOREIGN KEY (product_id) REFERENCES dbo.products(id)
);
GO

-- 7. Bảng Các bước Công đoạn chuẩn trong Quy trình
IF OBJECT_ID('dbo.routing_steps', 'U') IS NULL
CREATE TABLE dbo.routing_steps (
    id                      BIGINT IDENTITY(1,1) PRIMARY KEY,
    routing_id              BIGINT          NOT NULL,
    sequence_order          INT             NOT NULL,
    operation_name          NVARCHAR(200)   NOT NULL,
    work_center_id          BIGINT          NOT NULL,
    standard_minutes        DECIMAL(10,2)   NOT NULL DEFAULT 10.00,
    qc_required             BIT             NOT NULL DEFAULT 0,
    CONSTRAINT fk_rstep_routing FOREIGN KEY (routing_id) REFERENCES dbo.routings(id) ON DELETE CASCADE,
    CONSTRAINT fk_rstep_wc FOREIGN KEY (work_center_id) REFERENCES dbo.work_centers(id),
    CONSTRAINT chk_rstep_seq CHECK (sequence_order > 0),
    CONSTRAINT uq_rstep_routing_seq UNIQUE (routing_id, sequence_order)
);
GO

-- 8. Bảng Lệnh sản xuất (Work Order)
IF OBJECT_ID('dbo.work_orders', 'U') IS NULL
CREATE TABLE dbo.work_orders (
    id                      BIGINT IDENTITY(1,1) PRIMARY KEY,
    code                    NVARCHAR(64)    NOT NULL UNIQUE,
    product_id              BIGINT          NOT NULL,
    bom_header_id           BIGINT          NOT NULL,
    routing_id              BIGINT          NOT NULL,
    production_line_id      BIGINT          NOT NULL,
    planned_quantity        DECIMAL(18,4)   NOT NULL,
    completed_quantity      DECIMAL(18,4)   NOT NULL DEFAULT 0.0000,
    scrap_quantity          DECIMAL(18,4)   NOT NULL DEFAULT 0.0000,
    status                  NVARCHAR(30)    NOT NULL DEFAULT 'PLANNED', -- PLANNED, RELEASED, IN_PROGRESS, ON_HOLD, COMPLETED, CANCELLED
    priority                INT             NOT NULL DEFAULT 3,         -- 1 (Cao nhất) .. 5 (Thấp nhất)
    planned_start_time      DATETIME2       NULL,
    planned_end_time        DATETIME2       NULL,
    actual_start_time       DATETIME2       NULL,
    actual_end_time         DATETIME2       NULL,
    notes                   NVARCHAR(500)   NULL,
    created_at              DATETIME2       NOT NULL DEFAULT SYSUTCDATETIME(),
    version                 BIGINT          NOT NULL DEFAULT 0,
    CONSTRAINT fk_wo_product FOREIGN KEY (product_id) REFERENCES dbo.products(id),
    CONSTRAINT fk_wo_bom FOREIGN KEY (bom_header_id) REFERENCES dbo.bom_headers(id),
    CONSTRAINT fk_wo_routing FOREIGN KEY (routing_id) REFERENCES dbo.routings(id),
    CONSTRAINT fk_wo_line FOREIGN KEY (production_line_id) REFERENCES dbo.production_lines(id),
    CONSTRAINT chk_wo_planned_qty CHECK (planned_quantity > 0),
    CONSTRAINT chk_wo_status CHECK (status IN ('PLANNED', 'RELEASED', 'IN_PROGRESS', 'ON_HOLD', 'COMPLETED', 'CANCELLED'))
);
GO

-- 9. Bảng Lô Vật tư / Thành phẩm (Lot Tracking)
IF OBJECT_ID('dbo.material_lots', 'U') IS NULL
CREATE TABLE dbo.material_lots (
    id                          BIGINT IDENTITY(1,1) PRIMARY KEY,
    lot_number                  NVARCHAR(80)    NOT NULL UNIQUE,
    product_id                  BIGINT          NOT NULL,
    initial_quantity            DECIMAL(18,4)   NOT NULL,
    remaining_quantity          DECIMAL(18,4)   NOT NULL,
    supplier_name               NVARCHAR(200)   NULL,
    status                      NVARCHAR(30)    NOT NULL DEFAULT 'AVAILABLE', -- AVAILABLE, QUARANTINE, CONSUMED, REJECTED
    produced_by_work_order_id   BIGINT          NULL,
    received_at                 DATETIME2       NOT NULL DEFAULT SYSUTCDATETIME(),
    expiry_date                 DATETIME2       NULL,
    version                     BIGINT          NOT NULL DEFAULT 0,
    CONSTRAINT fk_lot_product FOREIGN KEY (product_id) REFERENCES dbo.products(id),
    CONSTRAINT fk_lot_wo FOREIGN KEY (produced_by_work_order_id) REFERENCES dbo.work_orders(id),
    CONSTRAINT chk_lot_qty CHECK (initial_quantity >= 0 AND remaining_quantity >= 0),
    CONSTRAINT chk_lot_status CHECK (status IN ('AVAILABLE', 'QUARANTINE', 'CONSUMED', 'REJECTED'))
);
GO

-- 10. Bảng Tiến độ từng Công đoạn của Lệnh sản xuất
IF OBJECT_ID('dbo.work_order_operations', 'U') IS NULL
CREATE TABLE dbo.work_order_operations (
    id                  BIGINT IDENTITY(1,1) PRIMARY KEY,
    work_order_id       BIGINT          NOT NULL,
    sequence_order      INT             NOT NULL,
    operation_name      NVARCHAR(200)   NOT NULL,
    work_center_id      BIGINT          NOT NULL,
    status              NVARCHAR(30)    NOT NULL DEFAULT 'PENDING', -- PENDING, READY, IN_PROGRESS, COMPLETED, HOLD
    target_quantity     DECIMAL(18,4)   NOT NULL,
    completed_quantity  DECIMAL(18,4)   NOT NULL DEFAULT 0.0000,
    scrap_quantity      DECIMAL(18,4)   NOT NULL DEFAULT 0.0000,
    qc_required         BIT             NOT NULL DEFAULT 0,
    operator_name       NVARCHAR(120)   NULL,
    started_at          DATETIME2       NULL,
    completed_at        DATETIME2       NULL,
    version             BIGINT          NOT NULL DEFAULT 0,
    CONSTRAINT fk_woo_wo FOREIGN KEY (work_order_id) REFERENCES dbo.work_orders(id) ON DELETE CASCADE,
    CONSTRAINT fk_woo_wc FOREIGN KEY (work_center_id) REFERENCES dbo.work_centers(id),
    CONSTRAINT chk_woo_status CHECK (status IN ('PENDING', 'READY', 'IN_PROGRESS', 'COMPLETED', 'HOLD')),
    CONSTRAINT uq_woo_wo_seq UNIQUE (work_order_id, sequence_order)
);
GO

-- 11. Bảng Nhật ký ghi nhận sản lượng tại trạm máy
IF OBJECT_ID('dbo.production_logs', 'U') IS NULL
CREATE TABLE dbo.production_logs (
    id                          BIGINT IDENTITY(1,1) PRIMARY KEY,
    work_order_operation_id     BIGINT          NOT NULL,
    work_center_id              BIGINT          NOT NULL,
    operator_name               NVARCHAR(120)   NOT NULL,
    good_quantity               DECIMAL(18,4)   NOT NULL,
    scrap_quantity              DECIMAL(18,4)   NOT NULL DEFAULT 0.0000,
    scrap_reason                NVARCHAR(300)   NULL,
    logged_at                   DATETIME2       NOT NULL DEFAULT SYSUTCDATETIME(),
    CONSTRAINT fk_plog_woo FOREIGN KEY (work_order_operation_id) REFERENCES dbo.work_order_operations(id) ON DELETE CASCADE,
    CONSTRAINT fk_plog_wc FOREIGN KEY (work_center_id) REFERENCES dbo.work_centers(id),
    CONSTRAINT chk_plog_qty CHECK (good_quantity >= 0 AND scrap_quantity >= 0)
);
GO

-- 12. Bảng Nhật ký tiêu hao NVL (Genealogy / Phả hệ sản phẩm)
IF OBJECT_ID('dbo.material_consumptions', 'U') IS NULL
CREATE TABLE dbo.material_consumptions (
    id                          BIGINT IDENTITY(1,1) PRIMARY KEY,
    work_order_id               BIGINT          NOT NULL,
    work_order_operation_id     BIGINT          NOT NULL,
    material_lot_id             BIGINT          NOT NULL,
    quantity_consumed           DECIMAL(18,4)   NOT NULL,
    consumed_by                 NVARCHAR(120)   NOT NULL,
    consumed_at                 DATETIME2       NOT NULL DEFAULT SYSUTCDATETIME(),
    CONSTRAINT fk_mc_wo FOREIGN KEY (work_order_id) REFERENCES dbo.work_orders(id),
    CONSTRAINT fk_mc_woo FOREIGN KEY (work_order_operation_id) REFERENCES dbo.work_order_operations(id),
    CONSTRAINT fk_mc_lot FOREIGN KEY (material_lot_id) REFERENCES dbo.material_lots(id),
    CONSTRAINT chk_mc_qty CHECK (quantity_consumed > 0)
);
GO

-- 13. Bảng Kiểm tra Chất lượng QC & NCR
IF OBJECT_ID('dbo.quality_inspections', 'U') IS NULL
CREATE TABLE dbo.quality_inspections (
    id                          BIGINT IDENTITY(1,1) PRIMARY KEY,
    inspection_code             NVARCHAR(64)    NOT NULL UNIQUE,
    inspection_type             NVARCHAR(20)    NOT NULL, -- IQC, IPQC, FQC
    work_order_id               BIGINT          NULL,
    work_order_operation_id     BIGINT          NULL,
    material_lot_id             BIGINT          NULL,
    result                      NVARCHAR(20)    NOT NULL, -- PASS, FAIL, CONDITIONAL
    sample_size                 DECIMAL(18,4)   NOT NULL DEFAULT 1.0000,
    defect_quantity             DECIMAL(18,4)   NOT NULL DEFAULT 0.0000,
    defect_reason               NVARCHAR(500)   NULL,
    ncr_code                    NVARCHAR(64)    NULL,
    hold_applied                BIT             NOT NULL DEFAULT 0,
    hold_resolved               BIT             NOT NULL DEFAULT 0,
    resolution_notes            NVARCHAR(500)   NULL,
    inspector_name              NVARCHAR(120)   NOT NULL,
    inspected_at                DATETIME2       NOT NULL DEFAULT SYSUTCDATETIME(),
    CONSTRAINT fk_qi_wo FOREIGN KEY (work_order_id) REFERENCES dbo.work_orders(id),
    CONSTRAINT fk_qi_woo FOREIGN KEY (work_order_operation_id) REFERENCES dbo.work_order_operations(id),
    CONSTRAINT fk_qi_lot FOREIGN KEY (material_lot_id) REFERENCES dbo.material_lots(id),
    CONSTRAINT chk_qi_type CHECK (inspection_type IN ('IQC', 'IPQC', 'FQC')),
    CONSTRAINT chk_qi_result CHECK (result IN ('PASS', 'FAIL', 'CONDITIONAL'))
);
GO

-- 14. Bảng Sự kiện Dừng máy (Downtime phục vụ tính OEE)
IF OBJECT_ID('dbo.downtime_events', 'U') IS NULL
CREATE TABLE dbo.downtime_events (
    id                  BIGINT IDENTITY(1,1) PRIMARY KEY,
    work_center_id      BIGINT          NOT NULL,
    downtime_type       NVARCHAR(20)    NOT NULL, -- PLANNED, UNPLANNED
    reason_code         NVARCHAR(64)    NOT NULL,
    description         NVARCHAR(500)   NULL,
    start_time          DATETIME2       NOT NULL,
    end_time            DATETIME2       NULL,
    duration_minutes    DECIMAL(10,2)   NULL,
    reported_by         NVARCHAR(120)   NOT NULL,
    CONSTRAINT fk_dt_wc FOREIGN KEY (work_center_id) REFERENCES dbo.work_centers(id),
    CONSTRAINT chk_dt_type CHECK (downtime_type IN ('PLANNED', 'UNPLANNED'))
);
GO

-- Indexes tối ưu truy vấn xưởng & báo cáo thời gian thực
CREATE INDEX idx_lots_product_status ON dbo.material_lots(product_id, status);
CREATE INDEX idx_wo_status_line ON dbo.work_orders(status, production_line_id);
CREATE INDEX idx_woo_wc_status ON dbo.work_order_operations(work_center_id, status);
CREATE INDEX idx_plog_wc_time ON dbo.production_logs(work_center_id, logged_at);
CREATE INDEX idx_mc_lot ON dbo.material_consumptions(material_lot_id);
CREATE INDEX idx_mc_wo ON dbo.material_consumptions(work_order_id);
CREATE INDEX idx_qi_wo_result ON dbo.quality_inspections(work_order_id, result);
CREATE INDEX idx_dt_wc_time ON dbo.downtime_events(work_center_id, start_time, end_time);
GO
