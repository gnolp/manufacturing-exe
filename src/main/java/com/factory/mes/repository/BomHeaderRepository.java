package com.factory.mes.repository;

import com.factory.mes.entity.BomHeader;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BomHeaderRepository extends JpaRepository<BomHeader, Long> {
    Optional<BomHeader> findByCode(String code);
    boolean existsByCode(String code);
    List<BomHeader> findByProductIdAndActiveTrue(Long productId);
}
