package com.example.drmayday.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;
import java.time.*;

@Entity
@Table(name = "donthuoc")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Prescription {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ma_don_thuoc", nullable = false) private Long prescriptionId;
    @Column(name = "ma_ho_so", nullable = false) private Long medicalRecordId;
    @Column(name = "ma_phien_kham", nullable = false) private Long medicalVisitId;
    @Column(name = "ngay_ke_don", nullable = false) private LocalDate prescriptionDate;
    @Column(name = "trang_thai_don", length = 50) private String prescriptionStatus;
    @Column(name = "ghi_chu_dieu_tri") private String treatmentNotes;
    @Column(name = "ngung_thuoc_lan_sau") private Boolean stopMedicationAtNextVisit;
    @Column(name = "thuoc_can_ngung_truoc_tai_kham") private String medicationsToStopBeforeFollowUp;
    // Filled by the column default and the trg_donthuoc_cap_nhat trigger.
    @Generated(event = EventType.INSERT)
    @Column(name = "thoi_diem_tao", nullable = false, insertable = false, updatable = false) private OffsetDateTime createdAt;
    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    @Column(name = "thoi_diem_cap_nhat", nullable = false, insertable = false, updatable = false) private OffsetDateTime updatedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ma_ho_so", referencedColumnName = "ma_ho_so", insertable = false, updatable = false)
    private MedicalRecord medicalRecord;
}
