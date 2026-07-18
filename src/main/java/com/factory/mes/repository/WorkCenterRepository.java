package com.factory.mes.repository;

import com.factory.mes.entity.WorkCenter;
import com.factory.mes.entity.enums.MachineStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WorkCenterRepository extends JpaRepository<WorkCenter, Long> {
    Optional<WorkCenter> findByCode(String code);
    boolean existsByCode(String code);
    List<WorkCenter> findByProductionLineId(Long lineId);
    long countByStatus(MachineStatus status);
}
