package com.factory.mes.config;

import com.factory.mes.entity.*;
import com.factory.mes.entity.enums.AttendanceStatus;
import com.factory.mes.entity.enums.LotStatus;
import com.factory.mes.entity.enums.MachineStatus;
import com.factory.mes.entity.enums.ProductType;
import com.factory.mes.entity.enums.ShiftType;
import com.factory.mes.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "mes.demo-data.enabled", havingValue = "true")
public class DemoDataInitializer implements CommandLineRunner {

    private final ProductRepository productRepository;
    private final ProductionLineRepository lineRepository;
    private final WorkCenterRepository workCenterRepository;
    private final BomHeaderRepository bomHeaderRepository;
    private final RoutingRepository routingRepository;
    private final MaterialLotRepository lotRepository;
    private final EmployeeRepository employeeRepository;
    private final AttendanceRecordRepository attendanceRepository;

    @Override
    @Transactional
    public void run(String... args) {
        if (productRepository.count() > 0) {
            return;
        }
        log.info("Khởi tạo dữ liệu mẫu nhà máy sản xuất Khung xe điện E1...");

        Product rmAlu = productRepository.save(Product.builder()
                .code("RM-ALU-6061").name("Ống nhôm hợp kim 6061").productType(ProductType.RAW_MATERIAL)
                .uom("KG").description("Nguyên liệu chính cho khung xe").build());
        Product rmBolt = productRepository.save(Product.builder()
                .code("RM-BOLT-M8").name("Bu-lông inox M8x30").productType(ProductType.RAW_MATERIAL)
                .uom("PCS").description("Phụ kiện lắp ráp khung").build());
        Product rmPaint = productRepository.save(Product.builder()
                .code("RM-PAINT-BK").name("Sơn tĩnh điện đen nhám").productType(ProductType.RAW_MATERIAL)
                .uom("KG").description("Sơn phủ bề mặt chống gỉ").build());
        Product fgFrame = productRepository.save(Product.builder()
                .code("FG-FRAME-E1").name("Bộ khung xe điện E1").productType(ProductType.FINISHED_GOOD)
                .uom("SET").description("Thành phẩm bộ khung xe điện mẫu E1").build());

        ProductionLine line1 = lineRepository.save(ProductionLine.builder()
                .code("LINE-01").name("Dây chuyền Cơ khí & Sơn Khung E1").department("Xưởng Cơ khí Chính xác").build());

        WorkCenter wcCnc = workCenterRepository.save(WorkCenter.builder()
                .code("WC-CNC-01").name("Máy cắt CNC #01").productionLine(line1)
                .status(MachineStatus.IDLE).idealCycleTimeSeconds(BigDecimal.valueOf(45)).build());
        WorkCenter wcWeld = workCenterRepository.save(WorkCenter.builder()
                .code("WC-WELD-01").name("Robot hàn MIG #01").productionLine(line1)
                .status(MachineStatus.IDLE).idealCycleTimeSeconds(BigDecimal.valueOf(60)).build());
        WorkCenter wcPaint = workCenterRepository.save(WorkCenter.builder()
                .code("WC-PAINT-01").name("Buồng sơn tĩnh điện #01").productionLine(line1)
                .status(MachineStatus.IDLE).idealCycleTimeSeconds(BigDecimal.valueOf(40)).build());
        WorkCenter wcAssy = workCenterRepository.save(WorkCenter.builder()
                .code("WC-ASSY-01").name("Trạm lắp ráp & FQC #01").productionLine(line1)
                .status(MachineStatus.IDLE).idealCycleTimeSeconds(BigDecimal.valueOf(30)).build());

        BomHeader bom = BomHeader.builder()
                .code("BOM-FRAME-E1").product(fgFrame).revision("v1.0").active(true)
                .notes("Định mức chuẩn sản xuất 1 bộ khung E1").build();
        bom.getItems().add(BomItem.builder().bomHeader(bom).componentProduct(rmAlu)
                .quantityPerUnit(new BigDecimal("3.5000")).scrapRatePercent(new BigDecimal("2.00")).build());
        bom.getItems().add(BomItem.builder().bomHeader(bom).componentProduct(rmBolt)
                .quantityPerUnit(new BigDecimal("8.0000")).scrapRatePercent(new BigDecimal("1.00")).build());
        bom.getItems().add(BomItem.builder().bomHeader(bom).componentProduct(rmPaint)
                .quantityPerUnit(new BigDecimal("0.4000")).scrapRatePercent(new BigDecimal("5.00")).build());
        bomHeaderRepository.save(bom);

        Routing routing = Routing.builder()
                .code("RT-FRAME-E1").product(fgFrame).revision("v1.0").active(true)
                .description("Cắt CNC -> Hàn MIG -> Sơn tĩnh điện -> Lắp ráp & FQC").build();
        routing.getSteps().add(RoutingStep.builder().routing(routing).sequenceOrder(10)
                .operationName("Cắt phôi nhôm CNC").workCenter(wcCnc)
                .standardMinutes(BigDecimal.valueOf(12)).qcRequired(false).build());
        routing.getSteps().add(RoutingStep.builder().routing(routing).sequenceOrder(20)
                .operationName("Hàn lắp ghép khung MIG").workCenter(wcWeld)
                .standardMinutes(BigDecimal.valueOf(18)).qcRequired(true).build());
        routing.getSteps().add(RoutingStep.builder().routing(routing).sequenceOrder(30)
                .operationName("Sơn tĩnh điện & sấy nhiệt").workCenter(wcPaint)
                .standardMinutes(BigDecimal.valueOf(15)).qcRequired(false).build());
        routing.getSteps().add(RoutingStep.builder().routing(routing).sequenceOrder(40)
                .operationName("Lắp bu-lông & Kiểm tra FQC").workCenter(wcAssy)
                .standardMinutes(BigDecimal.valueOf(10)).qcRequired(true).build());
        routingRepository.save(routing);

        lotRepository.save(MaterialLot.builder()
                .lotNumber("RM-ALU-202612-001").product(rmAlu)
                .initialQuantity(new BigDecimal("1000.0000")).remainingQuantity(new BigDecimal("1000.0000"))
                .supplierName("Nhôm Việt Mỹ").status(LotStatus.AVAILABLE).build());
        lotRepository.save(MaterialLot.builder()
                .lotNumber("RM-BOLT-202612-001").product(rmBolt)
                .initialQuantity(new BigDecimal("5000.0000")).remainingQuantity(new BigDecimal("5000.0000"))
                .supplierName("Cơ khí Phụ trợ Thăng Long").status(LotStatus.AVAILABLE).build());
        lotRepository.save(MaterialLot.builder()
                .lotNumber("RM-PAINT-202612-001").product(rmPaint)
                .initialQuantity(new BigDecimal("200.0000")).remainingQuantity(new BigDecimal("200.0000"))
                .supplierName("Sơn Công nghiệp Á Đông").status(LotStatus.AVAILABLE).build());

        Employee emp1 = employeeRepository.save(Employee.builder()
                .employeeCode("EMP-001").fullName("Trần Văn An").department("Xưởng Sản xuất")
                .position("Công nhân Vận hành CNC").defaultShift(ShiftType.DAY_SHIFT).build());
        Employee emp2 = employeeRepository.save(Employee.builder()
                .employeeCode("EMP-002").fullName("Lê Thị Bình").department("Phòng Quản lý Chất lượng (QC)")
                .position("Nhân viên IPQC/FQC").defaultShift(ShiftType.OFFICE_HOURS).build());
        Employee emp3 = employeeRepository.save(Employee.builder()
                .employeeCode("EMP-003").fullName("Nguyễn Hoàng Nam").department("Xưởng Sản xuất")
                .position("Trưởng ca Đêm").defaultShift(ShiftType.NIGHT_SHIFT).build());

        java.time.LocalDate today = java.time.LocalDate.now();
        attendanceRepository.save(AttendanceRecord.builder()
                .employee(emp1).workDate(today.minusDays(1)).shiftType(ShiftType.DAY_SHIFT)
                .checkInTime(today.minusDays(1).atTime(7, 55))
                .checkOutTime(today.minusDays(1).atTime(20, 0))
                .regularHours(new BigDecimal("8.00")).overtimeHours(new BigDecimal("3.08"))
                .nightShiftHours(BigDecimal.ZERO).lateMinutes(0).earlyLeaveMinutes(0)
                .status(AttendanceStatus.PRESENT).notes("Ca ngày 12h (3h OT)").build());
        attendanceRepository.save(AttendanceRecord.builder()
                .employee(emp2).workDate(today.minusDays(1)).shiftType(ShiftType.OFFICE_HOURS)
                .checkInTime(today.minusDays(1).atTime(8, 12))
                .checkOutTime(today.minusDays(1).atTime(17, 5))
                .regularHours(new BigDecimal("7.88")).overtimeHours(BigDecimal.ZERO)
                .nightShiftHours(BigDecimal.ZERO).lateMinutes(12).earlyLeaveMinutes(0)
                .status(AttendanceStatus.LATE).notes("Đi muộn 12 phút").build());

        log.info("Đã nạp xong dữ liệu mẫu MES & HR Attendance!");
    }
}
