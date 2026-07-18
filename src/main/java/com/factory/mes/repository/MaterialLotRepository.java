package com.factory.mes.repository;

import com.factory.mes.entity.MaterialLot;
import com.factory.mes.entity.enums.LotStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface MaterialLotRepository extends JpaRepository<MaterialLot, Long> {
    Optional<MaterialLot> findByLotNumber(String lotNumber);
    boolean existsByLotNumber(String lotNumber);
    List<MaterialLot> findByProductId(Long productId);
    List<MaterialLot> findByStatus(LotStatus status);
    List<MaterialLot> findByProductIdAndStatus(Long productId, LotStatus status);
    List<MaterialLot> findByProducedByWorkOrderId(Long workOrderId);

    @Query("SELECT COALESCE(SUM(l.remainingQuantity), 0) FROM MaterialLot l WHERE l.product.id = :productId AND l.status = :status")
    BigDecimal sumRemainingByProductIdAndStatus(@Param("productId") Long productId, @Param("status") LotStatus status);
}
