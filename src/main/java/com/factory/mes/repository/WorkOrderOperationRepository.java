package com.factory.mes.repository;

import com.factory.mes.entity.WorkOrderOperation;
import com.factory.mes.entity.enums.OperationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WorkOrderOperationRepository extends JpaRepository<WorkOrderOperation, Long> {
    List<WorkOrderOperation> findByWorkOrderIdOrderBySequenceOrderAsc(Long workOrderId);
    Optional<WorkOrderOperation> findFirstByWorkOrderIdAndSequenceOrderLessThanOrderBySequenceOrderDesc(Long workOrderId, Integer sequenceOrder);
    Optional<WorkOrderOperation> findFirstByWorkOrderIdAndSequenceOrderGreaterThanOrderBySequenceOrderAsc(Long workOrderId, Integer sequenceOrder);
    Optional<WorkOrderOperation> findFirstByWorkCenterIdAndStatusOrderByStartedAtDesc(Long workCenterId, OperationStatus status);
}
