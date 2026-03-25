package com.busnexus.repository;

import com.busnexus.entity.RouteEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RouteRepository extends JpaRepository<RouteEntity, Long> {
    List<RouteEntity> findByRouteNumberContainingIgnoreCase(String routeNumber);

    Optional<RouteEntity> findByRouteNumberIgnoreCase(String routeNumber);
}
