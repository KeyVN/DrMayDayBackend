package com.example.drmayday.features.lesion.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.SecurityUtils;
import com.example.drmayday.entity.Person;
import com.example.drmayday.entity.SkinLesionEpisode;
import com.example.drmayday.entity.UserAccount;
import com.example.drmayday.repository.UserAccountRepository;
import org.springframework.stereotype.Component;

/**
 * Resolves the calling patient and checks lesion episode ownership. Meant to be shared by the
 * lesion location and lesion photo APIs.
 */
@Component
class LesionOwnerCheck {

    private final UserAccountRepository userAccountRepository;

    LesionOwnerCheck(UserAccountRepository userAccountRepository) {
        this.userAccountRepository = userAccountRepository;
    }

    // The token carries the account id, which differs from the person id. Never fall back to it.
    Long requireCurrentPersonId() {
        UserAccount account = userAccountRepository.findById(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA));
        Person person = account.getPerson();
        if (person == null || person.getPersonId() == null) {
            throw new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA);
        }
        return person.getPersonId();
    }

    void assertCurrentPatientOwns(SkinLesionEpisode episode) {
        assertCurrentPatientIs(episode.getPatientId());
    }

    // Repeated calls in one transaction hit the persistence context, not the database again
    void assertCurrentPatientIs(Long patientId) {
        if (!requireCurrentPersonId().equals(patientId)) {
            throw new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA);
        }
    }

    boolean isDoctorOrAdmin() {
        return SecurityUtils.hasRole("DOCTOR") || SecurityUtils.hasRole("ADMIN");
    }
}
