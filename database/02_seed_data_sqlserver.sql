-- ============================================================================
-- DỮ LIỆU MẪU NHÀ MÁY SẢN XUẤT BỘ KHUNG XE ĐIỆN (Microsoft SQL Server)
-- ============================================================================
USE MES_DB;
GO

-- 1. Sản phẩm & Nguyên vật liệu
INSERT INTO dbo.products (code, name, product_type, uom, description, active) VALUES
(N'RM-ALU-6061', N'Ống nhôm hợp kim 6061', 'RAW_MATERIAL', N'KG', N'Nguyên liệu chính cho khung xe', 1),
(N'RM-BOLT-M8',  N'Bu-lông inox M8x30',    'RAW_MATERIAL', N'PCS', N'Phụ kiện lắp ráp khung', 1),
(N'RM-PAINT-BK', N'Sơn tĩnh điện đen nhám', 'RAW_MATERIAL', N'KG', N'Sơn phủ bề mặt chống gỉ', 1),
(N'FG-FRAME-E1', N'Bộ khung xe điện E1',  'FINISHED_GOOD', N'SET', N'Thành phẩm bộ khung xe điện mẫu E1', 1);
GO

-- 2. Dây chuyền sản xuất
INSERT INTO dbo.production_lines (code, name, department, active) VALUES
(N'LINE-01', N'Dây chuyền Cơ khí & Sơn Khung E1', N'Xưởng Cơ khí Chính xác', 1);
GO

-- 3. Trạm máy / Thiết bị
DECLARE @lineId BIGINT = (SELECT id FROM dbo.production_lines WHERE code = N'LINE-01');
INSERT INTO dbo.work_centers (code, name, production_line_id, status, ideal_cycle_time_seconds, active) VALUES
(N'WC-CNC-01',   N'Máy cắt CNC #01',          @lineId, 'IDLE', 45.00, 1),
(N'WC-WELD-01',  N'Robot hàn MIG #01',        @lineId, 'IDLE', 60.00, 1),
(N'WC-PAINT-01', N'Buồng sơn tĩnh điện #01',  @lineId, 'IDLE', 40.00, 1),
(N'WC-ASSY-01',  N'Trạm lắp ráp & FQC #01',   @lineId, 'IDLE', 30.00, 1);
GO

-- 4. Định mức BOM cho 1 Bộ khung xe điện E1
DECLARE @fgId BIGINT = (SELECT id FROM dbo.products WHERE code = N'FG-FRAME-E1');
INSERT INTO dbo.bom_headers (code, product_id, revision, active, notes)
VALUES (N'BOM-FRAME-E1', @fgId, N'v1.0', 1, N'Định mức chuẩn sản xuất 1 bộ khung E1');

DECLARE @bomId BIGINT = SCOPE_IDENTITY();
INSERT INTO dbo.bom_items (bom_header_id, component_product_id, quantity_per_unit, scrap_rate_percent) VALUES
(@bomId, (SELECT id FROM dbo.products WHERE code = N'RM-ALU-6061'), 3.5000, 2.00),
(@bomId, (SELECT id FROM dbo.products WHERE code = N'RM-BOLT-M8'),  8.0000, 1.00),
(@bomId, (SELECT id FROM dbo.products WHERE code = N'RM-PAINT-BK'), 0.4000, 5.00);
GO

-- 5. Quy trình công nghệ (Routing)
DECLARE @fgId2 BIGINT = (SELECT id FROM dbo.products WHERE code = N'FG-FRAME-E1');
INSERT INTO dbo.routings (code, product_id, revision, active, description)
VALUES (N'RT-FRAME-E1', @fgId2, N'v1.0', 1, N'Cắt CNC -> Hàn MIG -> Sơn tĩnh điện -> Lắp ráp & FQC');

DECLARE @rtId BIGINT = SCOPE_IDENTITY();
INSERT INTO dbo.routing_steps (routing_id, sequence_order, operation_name, work_center_id, standard_minutes, qc_required) VALUES
(@rtId, 10, N'Cắt phôi nhôm CNC',           (SELECT id FROM dbo.work_centers WHERE code = N'WC-CNC-01'),   12.00, 0),
(@rtId, 20, N'Hàn lắp ghép khung MIG',      (SELECT id FROM dbo.work_centers WHERE code = N'WC-WELD-01'),  18.00, 1),
(@rtId, 30, N'Sơn tĩnh điện & sấy nhiệt',   (SELECT id FROM dbo.work_centers WHERE code = N'WC-PAINT-01'), 15.00, 0),
(@rtId, 40, N'Lắp bu-lông & Kiểm tra FQC',  (SELECT id FROM dbo.work_centers WHERE code = N'WC-ASSY-01'),  10.00, 1);
GO

-- 6. Nhập tồn kho Lô Nguyên vật liệu ban đầu
INSERT INTO dbo.material_lots (lot_number, product_id, initial_quantity, remaining_quantity, supplier_name, status) VALUES
(N'RM-ALU-202612-001',   (SELECT id FROM dbo.products WHERE code = N'RM-ALU-6061'), 1000.0000, 1000.0000, N'Nhôm Việt Mỹ', 'AVAILABLE'),
(N'RM-BOLT-202612-001',  (SELECT id FROM dbo.products WHERE code = N'RM-BOLT-M8'),  5000.0000, 5000.0000, N'Cơ khí Phụ trợ Thăng Long', 'AVAILABLE'),
(N'RM-PAINT-202612-001', (SELECT id FROM dbo.products WHERE code = N'RM-PAINT-BK'),  200.0000,  200.0000, N'Sơn Công nghiệp Á Đông', 'AVAILABLE');
GO
