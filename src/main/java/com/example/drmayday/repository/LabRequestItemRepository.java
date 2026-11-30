package com.example.drmayday.repository;

import com.example.drmayday.entity.LabRequestItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface LabRequestItemRepository extends JpaRepository<LabRequestItem, Long> {

    List<LabRequestItem> findByLabRequestIdInOrderByLabRequestItemIdAsc(Collection<Long> labRequestIds);
}
