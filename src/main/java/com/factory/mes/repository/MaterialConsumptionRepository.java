package com.factory.mes.repository;

import com.factory.mes.entity.MaterialConsumption;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MaterialConsumptionRepository extends JpaRepository<MaterialConsumption, Long> {
    List<MaterialConsumption> findByWorkOrderIdOrderByConsumedAtAsc(Long workOrderId);
    List<MaterialConsumption> findByMaterialLotIdOrderByConsumedAtAsc(Long materialLotId);
}
