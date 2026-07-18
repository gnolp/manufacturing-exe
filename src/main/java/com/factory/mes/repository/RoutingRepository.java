package com.factory.mes.repository;

import com.factory.mes.entity.Routing;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RoutingRepository extends JpaRepository<Routing, Long> {
    Optional<Routing> findByCode(String code);
    boolean existsByCode(String code);
    List<Routing> findByProductIdAndActiveTrue(Long productId);
}
