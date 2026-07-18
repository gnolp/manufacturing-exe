package com.factory.mes.repository;

import com.factory.mes.entity.WorkOrder;
import com.factory.mes.entity.enums.WorkOrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WorkOrderRepository extends JpaRepository<WorkOrder, Long> {
    Optional<WorkOrder> findByCode(String code);
    boolean existsByCode(String code);
    List<WorkOrder> findByStatus(WorkOrderStatus status);
    long countByStatus(WorkOrderStatus status);
}
