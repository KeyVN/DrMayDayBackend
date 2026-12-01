package com.example.drmayday.repository;

import com.example.drmayday.entity.WhealFeature;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WhealFeatureRepository extends JpaRepository<WhealFeature, Long> {

    boolean existsByName(String name);

    boolean existsByNameAndWhealFeatureIdNot(String name, Long whealFeatureId);

    List<WhealFeature> findAllByOrderByWhealFeatureIdAsc();
}
