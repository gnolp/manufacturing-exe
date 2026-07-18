package com.factory.mes.repository;

import com.factory.mes.entity.ProductionLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface ProductionLogRepository extends JpaRepository<ProductionLog, Long> {
    List<ProductionLog> findByWorkOrderOperationIdOrderByLoggedAtDesc(Long operationId);
    List<ProductionLog> findByWorkCenterIdAndLoggedAtBetween(Long workCenterId, LocalDateTime from, LocalDateTime to);
}
