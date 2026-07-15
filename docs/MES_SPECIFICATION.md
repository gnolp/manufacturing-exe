# ĐẶC TẢ HỆ THỐNG ĐIỀU HÀNH SẢN XUẤT (MES - Manufacturing Execution System)

> **Chuẩn tham chiếu**: ISA-95 (Enterprise-Control System Integration) & MESA-11  
> **Công nghệ triển khai**: Java 17, Spring Boot 3.3.5, Spring Data JPA, Microsoft SQL Server (T-SQL), OpenAPI/Swagger 3, HTML/JS Shop-floor UI  
> **Mục tiêu**: Giải thích MES từ gốc rễ cho người mới bắt đầu, mô tả chi tiết các luồng nghiệp vụ, kiến trúc CSDL SQL Server, đặc tả REST API và kế hoạch triển khai thực tế tại nhà máy.

---

## 1. Giải thích MES từ con số 0 (Dành cho người mới)

Hãy tưởng tượng một nhà máy sản xuất xe đạp điện hoặc vỏ thiết bị công nghiệp. Trong nhà máy có **3 tầng quản lý** theo chuẩn quốc tế **ISA-95**:

```mermaid
flowchart TD
    L4["Tầng 4: ERP (SAP / Odoo / Fast)\nKế hoạch kinh doanh: 'Tháng này sản xuất 1.000 bộ khung xe'\nQuản lý tài chính, mua hàng, bán hàng, kho tổng"]
    L3["Tầng 3: MES (Manufacturing Execution System)\nBộ não điều hành dưới nhà xưởng:\nChia Lệnh SX -> Điều phối trạm máy -> Trừ lô NVL ->\nKiểm tra QC -> Ghi nhận dừng máy & OEE -> Truy xuất nguồn gốc"]
    L2["Tầng 2 & 1: PLC / SCADA / IoT / Máy quét Barcode\nCảm biến đếm sản lượng, trạng thái chạy/dừng máy,\nthông số nhiệt độ, áp suất, đầu đọc mã vạch"]

    L4 -- "Đơn hàng / Kế hoạch SX" --> L3
    L3 -- "Kết quả thực tế, tiêu hao NVL, nhập kho TP" --> L4
    L3 -- "Lệnh chạy, công thức sản xuất (Recipe)" --> L2
    L2 -- "Tín hiệu sản lượng, lỗi máy thời gian thực" --> L3
```

### Tại sao ERP không đủ, cần có MES?
- **ERP trả lời câu hỏi**: *Cần sản xuất cái gì? Bao nhiêu? Khi nào giao?*
- **MES trả lời câu hỏi**: *Ngay lúc này dưới xưởng đang làm lệnh nào? Công đoạn nào bị kẹt? Máy nào đang hỏng và hỏng vì lỗi gì? Lô hàng khách hàng trả lại dùng nguyên vật liệu của nhà cung cấp nào? Hiệu suất thực tế của dây chuyền (OEE) đạt bao nhiêu %?*

### 10 Khái niệm Cốt lõi phải nhớ trong MES
| Thuật ngữ | Ý nghĩa dễ hiểu | Ví dụ thực tế |
| :--- | :--- | :--- |
| **Product (Item)** | Vật tư, bán thành phẩm hoặc thành phẩm | Nhôm tấm (`RM`), Khung thô (`SFG`), Bộ khung xe hoàn chỉnh (`FG`) |
| **BOM (Bill of Materials)** | Định mức nguyên vật liệu để làm ra **1** sản phẩm | 1 Bộ khung cần 2.5 kg Nhôm + 4 con ốc M6 (hao hụt 2%) |
| **Routing (Quy trình)** | Thứ tự các bước công đoạn bắt buộc | Bước 10: Cắt CNC -> Bước 20: Hàn -> Bước 30: Sơn tĩnh điện -> Bước 40: Lắp ráp & QC |
| **Line & Work Center** | Dây chuyền và Trạm máy cụ thể | Line L1 gồm Máy cắt CNC-01, Trạm hàn WELD-01, Buồng sơn PAINT-01 |
| **Material Lot (Lô)** | Mã lô quản lý nhập/xuất & truy xuất nguồn gốc | Lô nhôm `RM-ALU-202612-001` từ NCC Hòa Phát |
| **Work Order (WO)** | Lệnh sản xuất phát xuống xưởng | `WO-202612-001`: Sản xuất 100 Bộ khung xe trên Line L1 |
| **WIP (Work In Progress)** | Bán thành phẩm đang nằm dở dang giữa các công đoạn | Đã cắt xong 60 cái, đang chờ hàn 20 cái |
| **QC / NCR** | Kiểm tra chất lượng (`IQC`, `IPQC`, `FQC`) & Báo cáo lỗi không phù hợp (`NCR`) | Lô hàng bị cong vênh -> lập `NCR-20261230-001` và khóa lệnh (`ON_HOLD`) |
| **Downtime** | Thời gian máy dừng (có kế hoạch / sự cố đột xuất) | Máy CNC hỏng motor dừng 45 phút (`UNPLANNED`) |
| **OEE** | Hiệu suất thiết bị tổng thể = `Availability × Performance × Quality` | Chuẩn nhà máy đẳng cấp thế giới thường ≥ 85% |

---

## 2. Cách hoạt động của các Luồng Nghiệp vụ Cốt lõi

### Luồng 1: Thiết lập Dữ liệu gốc (Master Data Flow)
Trước khi chạy sản xuất bất cứ thứ gì, kỹ sư quy trình (IE/ME) phải khai báo:
1. Danh mục **Sản phẩm** (`RAW_MATERIAL`, `SEMI_FINISHED`, `FINISHED_GOOD`).
2. **Dây chuyền** (`ProductionLine`) và các **Trạm máy** (`WorkCenter`) kèm `idealCycleTimeSeconds` (thời gian lý tưởng để làm 1 sản phẩm).
3. **Định mức BOM** (`BomHeader` + `BomItem`): 1 Thành phẩm tiêu hao những NVL nào, số lượng bao nhiêu, tỷ lệ hao hụt `%`.
4. **Quy trình Routing** (`Routing` + `RoutingStep`): thứ tự các công đoạn (`10, 20, 30...`), chạy ở trạm máy nào, có bắt buộc kiểm tra QC không.

```mermaid
flowchart LR
    P["Sản phẩm\n(RM / SFG / FG)"] --> BOM["Định mức BOM\n(BomHeader + BomItem)"]
    P --> RT["Quy trình công nghệ\n(Routing + RoutingStep)"]
    L["Dây chuyền\n(ProductionLine)"] --> WC["Trạm máy\n(WorkCenter)"]
    WC --> RT
    BOM --> WO["Sẵn sàng tạo\nLệnh sản xuất (WO)"]
    RT --> WO
```

---

### Luồng 2: Vòng đời Lệnh sản xuất (Work Order Lifecycle)
```mermaid
stateDiagram-v2
    [*] --> PLANNED: Tạo lệnh (từ ERP hoặc Planner)
    PLANNED --> RELEASED: Phát hành (Kiểm tra tồn kho BOM\n& Sinh tự động các công đoạn)
    PLANNED --> CANCELLED: Hủy kế hoạch
    RELEASED --> IN_PROGRESS: Công nhân bắt đầu công đoạn đầu
    RELEASED --> CANCELLED: Hủy trước khi chạy
    IN_PROGRESS --> ON_HOLD: QC FAIL nghiêm trọng / Quản đốc tạm dừng
    ON_HOLD --> IN_PROGRESS: Đã xử lý NCR & Mở khóa (Resolve Hold)
    IN_PROGRESS --> COMPLETED: Hoàn tất công đoạn cuối\n(Tự động nhập kho Lô Thành phẩm FG)
    COMPLETED --> [*]
```

**Quy tắc nghiệp vụ quan trọng khi Phát hành (`RELEASE`)**:
- Hệ thống tự động tính nhu cầu NVL:
  `requiredQty = plannedQty × quantityPerUnit × (1 + scrapRatePercent / 100)`
- Kiểm tra tổng `remainingQuantity` của các `MaterialLot` ở trạng thái `AVAILABLE`. Nếu thiếu (và không bật `allowPartialMaterial`), từ chối phát hành và báo rõ mã vật tư thiếu bao nhiêu.
- Tự động sinh danh sách `WorkOrderOperation` theo đúng thứ tự `sequenceOrder` của Routing:
  - Công đoạn đầu tiên: `READY` (sẵn sàng chạy).
  - Các công đoạn sau: `PENDING` (chờ công đoạn trước hoàn tất).

---

### Luồng 3: Thực thi tại Trạm sản xuất (Shop-floor Execution & WIP Tracking)
```mermaid
sequenceDiagram
    actor OP as Công nhân (Trạm máy)
    participant MES as MES Backend API
    participant DB as SQL Server

    OP->>MES: 1. START công đoạn (WO + Operation + Operator)
    MES->>DB: Kiểm tra WO không ON_HOLD, Máy không DOWN/MAINTENANCE
    MES->>DB: Máy -> RUNNING, Operation -> IN_PROGRESS, WO -> IN_PROGRESS
    MES-->>OP: Cho phép sản xuất

    OP->>MES: 2. Quét mã Lô NVL để xuất/tiêu hao (Consume Material)
    MES->>DB: Kiểm tra lô AVAILABLE & đủ số lượng
    MES->>DB: Trừ remainingQuantity, ghi MaterialConsumption (Genealogy)
    MES-->>OP: Xác nhận đã trừ kho lô NVL

    OP->>MES: 3. Báo cáo sản lượng (Good Qty / Scrap Qty)
    MES->>DB: Kiểm tra WIP: (Good+Scrap) công đoạn k <= Good công đoạn k-1
    MES->>DB: Lưu ProductionLog, cộng dồn completedQty / scrapQty
    MES-->>OP: Cập nhật tiến độ

    OP->>MES: 4. COMPLETE công đoạn
    MES->>DB: Máy -> IDLE, Operation -> COMPLETED
    alt Còn công đoạn kế tiếp
        MES->>DB: Mở khóa công đoạn k+1 từ PENDING -> READY
    else Là công đoạn cuối cùng
        MES->>DB: WO -> COMPLETED, tự sinh MaterialLot thành phẩm (FG-<woCode>)
    end
    MES-->>OP: Hoàn tất công đoạn
```

**Nguyên lý bảo toàn WIP giữa các trạm**:  
Nếu công đoạn 10 (Cắt CNC) mới làm ra **40** bán thành phẩm đạt (`Good Qty`), công đoạn 20 (Hàn) tuyệt đối **không thể** báo cáo tổng (`Good + Scrap`) là **45** cái! Hệ thống chặn cứng lỗi nhập liệu này ở tầng Service.

---

### Luồng 4: Kiểm soát Chất lượng (IQC / IPQC / FQC) & Xử lý lỗi NCR
1. **IQC (Incoming QC)**: Kiểm tra lô NVL khi nhập kho. Nếu `FAIL` -> khóa lô sang `QUARANTINE` (cách ly), không cho xuất vào sản xuất.
2. **IPQC (In-Process QC)**: Kiểm tra giữa các công đoạn đang chạy. Nếu `FAIL` và `holdOnFail = true`:
   - Tự động sinh mã phiếu **NCR** dạng `NCR-YYYYMMDD-XXXX`.
   - Tự động đặt `WorkOrder` sang `ON_HOLD` để ngăn công nhân chạy tiếp hàng lỗi.
3. **FQC (Final QC)**: Kiểm tra thành phẩm cuối chuyền trước khi giao khách.
4. **Resolve Hold**: Sau khi QA/Quản đốc họp xử lý (làm lại / loại bỏ / chấp nhận có điều kiện), gọi API mở khóa để đưa WO trở lại `IN_PROGRESS` hoặc lô về `AVAILABLE`/`REJECTED`.

---

### Luồng 5: Giám sát Máy móc, Dừng máy (Downtime) & Tính toán OEE
Công thức chuẩn quốc tế:
- `Planned Production Time` = Tổng thời gian ca (`plannedWindowMinutes × 60`) − `Planned Downtime`
- `Run Time` = `max(0, Planned Production Time − Unplanned Downtime)`
- `Availability (A)` = `Run Time / Planned Production Time`
- `Performance (P)` = `(Ideal Cycle Time × Total Count) / Run Time` (giới hạn hiển thị ≤ 100% hoặc cảnh báo nếu vượt định mức lý thuyết)
- `Quality (Q)` = `Good Count / Total Count`
- **`OEE = Availability × Performance × Quality`**

*(Trong đó `Total Count = Good Count + Scrap Count`)*

---

### Luồng 6: Truy xuất Nguồn gốc 2 chiều (Lot Genealogy & Traceability)
```mermaid
flowchart LR
    subgraph Backward ["Truy xuất Ngược (Từ Lỗi Khách hàng)"]
        FG1["Lô Thành phẩm\nFG-WO-202612-001"] --> WO1["Work Order\nWO-202612-001"]
        WO1 --> OPS["Công đoạn, Máy,\nCông nhân, Thời gian"]
        WO1 --> QC1["Lịch sử QC / NCR"]
        WO1 --> RM1["Lô NVL đầu vào\n(Nhà cung cấp nào?)"]
    end

    subgraph Forward ["Truy xuất Xuôi (Từ Lô NVL Lỗi)"]
        RM2["Lô NVL nghi lỗi\nRM-ALU-202612-001"] --> MC["Bản ghi tiêu hao\nMaterialConsumption"]
        MC --> WO2["Danh sách WO\nbị ảnh hưởng"]
        WO2 --> FG2["Danh sách Lô Thành phẩm\ncần khoanh vùng thu hồi"]
    end
```

---

## 3. Đặc tả Cơ sở dữ liệu Microsoft SQL Server (14 bảng chuẩn 3NF)

- **File DDL chuẩn T-SQL**: `database/01_schema_sqlserver.sql`
- **File Dữ liệu mẫu**: `database/02_seed_data_sqlserver.sql`
- **Quy ước kỹ thuật**:
  - Hỗ trợ Unicode tiếng Việt đầy đủ (`NVARCHAR`).
  - Kiểu thời gian chuẩn xác cao (`DATETIME2`).
  - Số lượng / tỷ lệ dùng `DECIMAL(18, 4)` tránh sai số dấu phẩy động.
  - Khóa chính `BIGINT IDENTITY(1,1)`.
  - Optimistic Locking bằng cột `version BIGINT NOT NULL DEFAULT 0` trên các bảng nghiệp vụ nhạy cảm (`material_lots`, `work_orders`, `work_order_operations`, `work_centers`).

```mermaid
erDiagram
    products ||--o{ bom_headers : "is parent of"
    bom_headers ||--o{ bom_items : "contains"
    products ||--o{ bom_items : "component"
    products ||--o{ routings : "uses"
    routings ||--o{ routing_steps : "has"
    production_lines ||--o{ work_centers : "contains"
    work_centers ||--o{ routing_steps : "executes"
    products ||--o{ work_orders : "produces"
    bom_headers ||--o{ work_orders : "bom"
    routings ||--o{ work_orders : "routing"
    production_lines ||--o{ work_orders : "line"
    work_orders ||--o{ work_order_operations : "breaks into"
    work_centers ||--o{ work_order_operations : "assigned to"
    work_order_operations ||--o{ production_logs : "logs"
    products ||--o{ material_lots : "lot of"
    work_orders ||--o{ material_lots : "produces FG lot"
    work_orders ||--o{ material_consumptions : "consumes"
    work_order_operations ||--o{ material_consumptions : "at op"
    material_lots ||--o{ material_consumptions : "from lot"
    work_orders ||--o{ quality_inspections : "inspected"
    material_lots ||--o{ quality_inspections : "lot checked"
    work_centers ||--o{ downtime_events : "stops"
```

---

## 4. Đặc tả RESTful API (API Specification)

Tất cả API trả về chuẩn phong bì JSON thống nhất:
```json
{
  "success": true,
  "message": "Thành công",
  "data": { ... },
  "timestamp": "2026-12-30T23:55:00"
}
```

### 4.1. Master Data (`/api/v1/master`)
- `GET /products`, `POST /products` — Danh sách & tạo Sản phẩm/NVL.
- `GET /lines`, `POST /lines` — Dây chuyền sản xuất.
- `GET /work-centers`, `POST /work-centers` — Trạm máy & `idealCycleTimeSeconds`.
- `GET /boms`, `POST /boms` — Định mức nguyên vật liệu (BOM Header + Items).
- `GET /routings`, `POST /routings` — Quy trình công nghệ (Routing + Steps).

### 4.2. Inventory Lot (`/api/v1/inventory/lots`)
- `GET /` (filter theo `productId`, `status`) — Tra cứu tồn kho theo Lô.
- `POST /receive` — Nhập lô nguyên vật liệu mới (ghi nhà cung cấp, số lượng).
- `GET /availability?bomId={id}&plannedQty={qty}` — Kiểm tra đủ/thiếu NVL theo định mức BOM.

### 4.3. Work Order (`/api/v1/work-orders`)
- `GET /` (filter `status`), `GET /{id}` (kèm chi tiết các Operations) — Quản lý Lệnh SX.
- `POST /` — Tạo mới Lệnh SX (`PLANNED`).
- `POST /{id}/release?allowPartialMaterial=false` — Phát hành xuống xưởng (`RELEASED`), kiểm tra BOM và sinh Operations.
- `POST /{id}/hold` / `POST /{id}/resume` — Tạm dừng hoặc tiếp tục Lệnh SX.
- `POST /{id}/cancel` — Hủy lệnh (`PLANNED`/`RELEASED`).

### 4.4. Shop-floor Execution (`/api/v1/shop-floor`)
- `POST /operations/{operationId}/start` — Bắt đầu công đoạn.
- `POST /operations/{operationId}/consume-material` — Xuất/tiêu hao lô NVL vào công đoạn.
- `POST /operations/{operationId}/report-production` — Ghi nhận sản lượng đạt/phế phẩm.
- `POST /operations/{operationId}/complete` — Hoàn tất công đoạn (tự mở công đoạn kế tiếp hoặc tự hoàn tất WO & sinh Lô Thành phẩm `FG-...`).

### 4.5. Quality & NCR (`/api/v1/quality`)
- `GET /inspections` — Danh sách phiếu QC & NCR.
- `POST /inspections` — Ghi nhận kiểm tra `IQC`/`IPQC`/`FQC` (tự sinh NCR & HOLD nếu `FAIL` và `holdOnFail = true`).
- `POST /inspections/{id}/resolve-hold` — Đóng NCR và mở khóa WO / Lô hàng.

### 4.6. Equipment, Downtime & OEE (`/api/v1/equipment`)
- `GET /downtimes` — Danh sách sự cố dừng máy (filter `workCenterId`, `activeOnly`).
- `POST /downtimes/report` — Báo dừng máy (chuyển máy sang `DOWN` hoặc `MAINTENANCE`).
- `POST /downtimes/{id}/resolve` — Khôi phục máy về `IDLE`, tự tính `durationMinutes`.
- `GET /oee/{workCenterId}?from=...&to=...&plannedWindowMinutes=480` — Tính toán OEE chi tiết (A, P, Q, OEE).

### 4.7. Traceability & Dashboard (`/api/v1/traceability`, `/api/v1/dashboard`)
- `GET /api/v1/traceability/backward/{lotNumber}` — Truy xuất ngược từ Lô Thành phẩm.
- `GET /api/v1/traceability/forward/{lotNumber}` — Truy xuất xuôi từ Lô Nguyên vật liệu.
- `GET /api/v1/dashboard/overview` — KPI tổng quan nhà xưởng (WO theo trạng thái, máy đang chạy/dừng, sản lượng đạt/phế phẩm, NCR mở, OEE trung bình).

---

## 5. Kế hoạch Triển khai Thực tế tại Nhà máy (6 Giai đoạn - 12 Tuần)

| Giai đoạn | Thời lượng | Hạng mục công việc | Đầu ra bàn giao |
| :--- | :--- | :--- | :--- |
| **GĐ 1: Khảo sát & Chuẩn hóa Master Data** | Tuần 1–2 | Khảo sát quy trình xưởng, chuẩn hóa mã Sản phẩm/NVL, BOM, Routing, danh sách máy & mã lỗi dừng máy | Bộ từ điển dữ liệu gốc chuẩn |
| **GĐ 2: Core MES & CSDL SQL Server** | Tuần 3–4 | Triển khai schema SQL Server, API Master Data, Quản lý Lô NVL, Work Order Lifecycle | Core Backend + DB `MES_DB` |
| **GĐ 3: Shop-floor Terminal & QC** | Tuần 5–6 | Giao diện trạm công nhân (quét mã, Start/Consume/Report/Complete), QC/NCR & khóa tự động | Shop-floor Web UI + Phân hệ QC |
| **GĐ 4: Thiết bị, Downtime, OEE & Traceability** | Tuần 7–8 | Báo dừng máy, tính OEE theo ca, báo cáo truy xuất nguồn gốc ngược/xuôi, Dashboard quản đốc | Dashboard OEE & Genealogy |
| **GĐ 5: Tích hợp Phần cứng & ERP** | Tuần 9–10 | Kết nối đầu đọc Barcode/QR, máy in tem nhãn lô, kết nối PLC qua OPC-UA/MQTT, đồng bộ WO với ERP | Cổng tích hợp tự động |
| **GĐ 6: Pilot, Đào tạo & Go-Live** | Tuần 11–12 | Chạy thử 1 chuyền mẫu song song 2 tuần, đối chiếu số liệu, đào tạo công nhân/QC/quản đốc, nhân rộng toàn xưởng | Hệ thống vận hành chính thức |
