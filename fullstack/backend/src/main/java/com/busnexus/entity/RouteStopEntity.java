package com.busnexus.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "route_stops", schema = "busnexus")
public class RouteStopEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "route_id", nullable = false)
    private RouteEntity route;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "stop_id", nullable = false)
    private StopEntity stop;
    @Column(name = "sequence_no", nullable = false)
    private int sequenceNo;

    public RouteEntity getRoute() { return route; }
    public StopEntity getStop() { return stop; }
}
