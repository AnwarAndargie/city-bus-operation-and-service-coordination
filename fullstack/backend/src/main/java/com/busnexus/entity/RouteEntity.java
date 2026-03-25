package com.busnexus.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "routes", schema = "busnexus")
public class RouteEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "route_number", nullable = false, unique = true)
    private String routeNumber;
    @Column(name = "route_name", nullable = false)
    private String routeName;
    @Column(nullable = false)
    private boolean enabled;

    public Long getId() { return id; }
    public String getRouteNumber() { return routeNumber; }
}
