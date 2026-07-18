package com.factory.mes.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "bom_items", uniqueConstraints = {
        @UniqueConstraint(name = "uq_bomi_header_comp", columnNames = {"bom_header_id", "component_product_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BomItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bom_header_id", nullable = false)
    private BomHeader bomHeader;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "component_product_id", nullable = false)
    private Product componentProduct;

    @Column(name = "quantity_per_unit", nullable = false, precision = 18, scale = 4)
    private BigDecimal quantityPerUnit;

    @Builder.Default
    @Column(name = "scrap_rate_percent", nullable = false, precision = 6, scale = 2)
    private BigDecimal scrapRatePercent = BigDecimal.ZERO;
}
