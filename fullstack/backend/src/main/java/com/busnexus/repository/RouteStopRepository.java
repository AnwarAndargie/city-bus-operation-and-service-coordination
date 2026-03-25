package com.busnexus.repository;

import com.busnexus.entity.RouteStopEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RouteStopRepository extends JpaRepository<RouteStopEntity, Long> {
    List<RouteStopEntity> findByStop_Id(Long stopId);

    List<RouteStopEntity> findByRoute_Id(Long routeId);
}
