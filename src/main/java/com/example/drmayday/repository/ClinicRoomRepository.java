package com.example.drmayday.repository;
import com.example.drmayday.entity.ClinicRoom;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ClinicRoomRepository extends JpaRepository<ClinicRoom, Long> {

    List<ClinicRoom> findAllByBranchIdOrderByClinicRoomIdAsc(Long branchId);

    List<ClinicRoom> findAllByBranchIdAndDepartmentIdOrderByClinicRoomIdAsc(Long branchId, Long departmentId);

    @Query("SELECT c FROM ClinicRoom c WHERE c.departmentId = :departmentId ORDER BY c.clinicRoomId ASC")
    List<ClinicRoom> findByDepartmentId(@Param("departmentId") Long departmentId);

    boolean existsByBranchId(Long branchId);

    boolean existsByDepartmentId(Long departmentId);

    boolean existsByBranchIdAndName(Long branchId, String name);

    boolean existsByBranchIdAndNameAndClinicRoomIdNot(Long branchId, String name, Long clinicRoomId);

    // The phienkham table does not have an entity yet; it will be added in Part 4.
    @Query(value = "select exists(select 1 from phienkham where ma_phong_kham = :roomId)", nativeQuery = true)
    boolean hasPhienKham(@Param("roomId") Long roomId);

    @Query(value = "select * from phongkham where ma_phong_kham = :roomId for update", nativeQuery = true)
    Optional<ClinicRoom> findByIdForUpdate(@Param("roomId") Long roomId);
}
