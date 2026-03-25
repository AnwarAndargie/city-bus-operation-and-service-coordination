package com.busnexus.repository;

import com.busnexus.entity.FieldDictionaryEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FieldDictionaryRepository extends JpaRepository<FieldDictionaryEntity, Long> {
    Optional<FieldDictionaryEntity> findByDictionaryTypeAndDictionaryKey(String dictionaryType, String dictionaryKey);
}
