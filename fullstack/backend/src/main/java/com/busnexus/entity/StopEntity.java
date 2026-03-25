package com.busnexus.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "stops", schema = "busnexus")
public class StopEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "stop_name", nullable = false)
    private String stopName;
    @Column(name = "stop_name_pinyin")
    private String stopNamePinyin;
    private String address;
    @Column(name = "residential_area_name")
    private String residentialAreaName;
    @Column(name = "apartment_type")
    private String apartmentType;
    @Column(name = "area_m2")
    private BigDecimal areaM2;
    @Column(name = "price_yuan_month")
    private BigDecimal priceYuanMonth;
    @Column(name = "popularity_score", nullable = false)
    private BigDecimal popularityScore;
    @Column(nullable = false)
    private boolean enabled;

    public Long getId() { return id; }
    public String getStopName() { return stopName; }
    public String getStopNamePinyin() { return stopNamePinyin; }
    public BigDecimal getPopularityScore() { return popularityScore == null ? BigDecimal.ZERO : popularityScore; }
}
