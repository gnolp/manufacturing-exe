package com.factory.mes.repository;

import com.factory.mes.entity.Product;
import com.factory.mes.entity.enums.ProductType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {
    Optional<Product> findByCode(String code);
    boolean existsByCode(String code);
    List<Product> findByProductType(ProductType productType);
}
