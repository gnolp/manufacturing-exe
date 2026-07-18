package com.factory.mes.repository;

import com.factory.mes.entity.QualityInspection;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QualityInspectionRepository extends JpaRepository<QualityInspection, Long> {
    List<QualityInspection> findByWorkOrderIdOrderByInspectedAtDesc(Long workOrderId);
    List<QualityInspection> findByMaterialLotIdOrderByInspectedAtDesc(Long materialLotId);
    long countByHoldAppliedTrueAndHoldResolvedFalse();
    long countByNcrCodeIsNotNull();
}
