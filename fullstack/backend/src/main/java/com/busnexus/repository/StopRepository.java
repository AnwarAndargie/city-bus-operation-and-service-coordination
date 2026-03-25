package com.busnexus.repository;

import com.busnexus.entity.StopEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface StopRepository extends JpaRepository<StopEntity, Long> {
    @Query("""
            select s from StopEntity s
            where lower(s.stopName) like lower(concat('%', :query, '%'))
               or lower(coalesce(s.stopNamePinyin, '')) like lower(concat('%', :query, '%'))
            """)
    List<StopEntity> searchByKeyword(String query);
}
