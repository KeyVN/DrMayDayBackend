package com.example.drmayday.repository;

import com.example.drmayday.entity.DailyUasLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DailyUasLogRepository extends JpaRepository<DailyUasLog, Long> {

    Optional<DailyUasLog> findByPatientIdAndScoreDate(Long patientId, LocalDate scoreDate);

    boolean existsByPatientIdAndScoreDate(Long patientId, LocalDate scoreDate);

    List<DailyUasLog> findByTrackingCycleIdOrderByScoreDateAsc(Long trackingCycleId);

    long countByTrackingCycleIdAndDayStatus(Long trackingCycleId, String dayStatus);

    @Query("SELECT d.trackingCycleId, COUNT(d) FROM DailyUasLog d "
            + "WHERE d.trackingCycleId IN :cycleIds AND d.dayStatus = :dayStatus "
            + "GROUP BY d.trackingCycleId")
    List<Object[]> countByTrackingCycleIdsAndDayStatus(@Param("cycleIds") Collection<Long> cycleIds,
                                                       @Param("dayStatus") String dayStatus);

    default List<DailyUasLog> findByPatientIdFiltered(Long patientId,
                                                      LocalDate fromDate,
                                                      LocalDate toDate,
                                                      Long cycleId) {
        return findByPatientIdFilteredTyped(
                patientId,
                fromDate != null,
                fromDate != null ? fromDate : LocalDate.of(1, 1, 1),
                toDate != null,
                toDate != null ? toDate : LocalDate.of(9999, 12, 31),
                cycleId);
    }

    @Query("SELECT d FROM DailyUasLog d WHERE d.patientId = :patientId "
            + "AND (:applyFromDate = false OR d.scoreDate >= :fromDate) "
            + "AND (:applyToDate = false OR d.scoreDate <= :toDate) "
            + "AND (:cycleId IS NULL OR d.trackingCycleId = :cycleId) "
            + "ORDER BY d.scoreDate DESC, d.dailyUasLogId DESC")
    List<DailyUasLog> findByPatientIdFilteredTyped(@Param("patientId") Long patientId,
                                                   @Param("applyFromDate") boolean applyFromDate,
                                                   @Param("fromDate") LocalDate fromDate,
                                                   @Param("applyToDate") boolean applyToDate,
                                                   @Param("toDate") LocalDate toDate,
                                                   @Param("cycleId") Long cycleId);

    default List<DailyUasLog> findSlideHistoryFiltered(Long patientId,
                                                       Long medicalRecordId,
                                                       LocalDate fromDate,
                                                       LocalDate toDate) {
        return findSlideHistoryFilteredTyped(
                patientId,
                medicalRecordId,
                fromDate != null,
                fromDate != null ? fromDate : LocalDate.of(1, 1, 1),
                toDate != null,
                toDate != null ? toDate : LocalDate.of(9999, 12, 31));
    }

    @Query("SELECT d FROM DailyUasLog d WHERE d.patientId = :patientId "
            + "AND (:medicalRecordId IS NULL OR d.chronicMedicalRecordId = :medicalRecordId) "
            + "AND (:applyFromDate = false OR d.scoreDate >= :fromDate) "
            + "AND (:applyToDate = false OR d.scoreDate <= :toDate) "
            + "ORDER BY d.scoreDate ASC, d.dailyUasLogId ASC")
    List<DailyUasLog> findSlideHistoryFilteredTyped(@Param("patientId") Long patientId,
                                                    @Param("medicalRecordId") Long medicalRecordId,
                                                    @Param("applyFromDate") boolean applyFromDate,
                                                    @Param("fromDate") LocalDate fromDate,
                                                    @Param("applyToDate") boolean applyToDate,
                                                    @Param("toDate") LocalDate toDate);
}
