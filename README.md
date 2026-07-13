# Hệ thống MES (Manufacturing Execution System) — Java Spring Boot + SQL Server

Dự án minh họa đầy đủ một hệ thống **Điều hành Sản xuất (MES)** chuẩn **ISA-95 / MESA-11**, xây dựng bằng **Java 17, Spring Boot 3.3.5, Spring Data JPA, Microsoft SQL Server (T-SQL)** kèm giao diện Web Dashboard & Trạm công nhân trực quan.

## 📚 Tài liệu phân tích & đặc tả
- Đọc toàn bộ giải thích từ con số 0, sơ đồ luồng hoạt động, ERD, API Spec và kế hoạch triển khai 6 giai đoạn tại: [docs/MES_SPECIFICATION.md](docs/MES_SPECIFICATION.md)

## 🗄️ Cấu trúc CSDL SQL Server
- `database/01_schema_sqlserver.sql`: DDL tạo `MES_DB` gồm **14 bảng chuẩn 3NF**, hỗ trợ Unicode tiếng Việt (`NVARCHAR`), `DATETIME2`, `DECIMAL(18,4)`, Optimistic Locking (`version`), và Indexes tối ưu truy vấn xưởng.
- `database/02_seed_data_sqlserver.sql`: Dữ liệu mẫu nhà máy sản xuất **Bộ khung xe điện E1** (NVL nhôm, bu-lông, sơn, BOM, Routing 4 công đoạn, tồn kho theo lô).

## 🚀 Cách chạy dự án

### Cách 1: Chạy với Microsoft SQL Server (Mặc định)
1. Mở **SQL Server Management Studio (SSMS)** và chạy lần lượt:
   - `database/01_schema_sqlserver.sql`
   - `database/02_seed_data_sqlserver.sql`
2. Thiết lập biến môi trường (nếu khác mặc định `localhost:1433`, `sa`, `YourStrong@Passw0rd`):
   ```powershell
   $env:DB_HOST="localhost"
   $env:DB_PORT="1433"
   $env:DB_NAME="MES_DB"
   $env:DB_USER="sa"
   $env:DB_PASSWORD="YourStrong@Passw0rd"
   $env:SPRING_PROFILES_ACTIVE="sqlserver"
   ```
3. Chạy ứng dụng:
   ```powershell
   $env:JAVA_HOME="C:\Program Files\Java\jdk-17"
   mvn spring-boot:run
   ```

### Cách 2: Chạy thử nhanh (Profile `demo` — không cần cài SQL Server)
```powershell
$env:JAVA_HOME="C:\Program Files\Java\jdk-17"
$env:SPRING_PROFILES_ACTIVE="demo"
mvn spring-boot:run
```

## 🌐 Đường dẫn truy cập sau khi khởi động
- **Web Dashboard & Trạm công nhân Shop-floor**: `http://localhost:8080/`
- **Swagger UI (Thử nghiệm toàn bộ REST API)**: `http://localhost:8080/swagger-ui.html`
- **Health check**: `http://localhost:8080/actuator/health`

## 🧪 Kiểm thử tự động
Chạy bộ End-to-End Integration Test kiểm chứng toàn bộ vòng đời sản xuất, ràng buộc bảo toàn WIP, QC/NCR Hold, tính OEE và Truy xuất nguồn gốc 2 chiều:
```powershell
$env:JAVA_HOME="C:\Program Files\Java\jdk-17"
mvn -o clean test
```
