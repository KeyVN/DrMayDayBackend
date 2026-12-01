package com.example.drmayday.features.lesion.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.entity.Person;
import com.example.drmayday.entity.SkinLesionEpisode;
import com.example.drmayday.entity.UserAccount;
import com.example.drmayday.repository.UserAccountRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

// covers: AC-8
@ExtendWith(MockitoExtension.class)
class LesionOwnerCheckTest {

    // The account id and the person id differ on purpose: mixing them up must fail a test
    private static final long ACCOUNT_ID = 50L;
    private static final long PERSON_ID = 7L;

    @Mock private UserAccountRepository userAccountRepository;
    @InjectMocks private LesionOwnerCheck ownerCheck;

    @BeforeEach
    void setUp() {
        logIn("benh_nhan");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void logIn(String role) {
        UserPrincipal principal = UserPrincipal.create(ACCOUNT_ID, "0912345678", role);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private void givenAccount(Person person) {
        when(userAccountRepository.findById(ACCOUNT_ID)).thenReturn(Optional.of(
                UserAccount.builder().accountId(ACCOUNT_ID).person(person).build()));
    }

    private void givenCaller() {
        givenAccount(Person.builder().personId(PERSON_ID).build());
    }

    private static void assertForbidden(Runnable call) {
        assertEquals(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA,
                assertThrows(AppException.class, call::run).getErrorCode());
    }

    @Nested
    @DisplayName("requireCurrentPersonId")
    class RequireCurrentPersonId {

        @Test
        @DisplayName("[Happy Path] Trả ma_nguoi của tài khoản, không phải id tài khoản")
        void returnsPersonId() {
            givenCaller();

            assertEquals(PERSON_ID, ownerCheck.requireCurrentPersonId());
        }

        @Test
        @DisplayName("[Exception Path] Không có tài khoản thì 3106")
        void rejectsMissingAccount() {
            when(userAccountRepository.findById(ACCOUNT_ID)).thenReturn(Optional.empty());

            assertForbidden(ownerCheck::requireCurrentPersonId);
        }

        @Test
        @DisplayName("[Exception Path] Tài khoản không có Person hoặc Person không có id thì 3106")
        void rejectsMissingPerson() {
            givenAccount(null);
            assertForbidden(ownerCheck::requireCurrentPersonId);

            givenAccount(Person.builder().build());
            assertForbidden(ownerCheck::requireCurrentPersonId);
        }
    }

    @Nested
    @DisplayName("assertCurrentPatientIs")
    class AssertCurrentPatientIs {

        @Test
        @DisplayName("[Happy Path] Đúng bệnh nhân thì qua")
        void acceptsOwner() {
            givenCaller();

            assertDoesNotThrow(() -> ownerCheck.assertCurrentPatientIs(PERSON_ID));
        }

        @Test
        @DisplayName("[Exception Path] Bệnh nhân khác, id tài khoản hay null đều 3106")
        void rejectsOthers() {
            givenCaller();

            assertForbidden(() -> ownerCheck.assertCurrentPatientIs(PERSON_ID + 1));
            assertForbidden(() -> ownerCheck.assertCurrentPatientIs(ACCOUNT_ID));
            assertForbidden(() -> ownerCheck.assertCurrentPatientIs(null));
        }
    }

    @Nested
    @DisplayName("assertCurrentPatientOwns")
    class AssertCurrentPatientOwns {

        @Test
        @DisplayName("[Happy Path] Chủ đợt thì qua")
        void acceptsOwner() {
            givenCaller();

            assertDoesNotThrow(() -> ownerCheck.assertCurrentPatientOwns(
                    SkinLesionEpisode.builder().patientId(PERSON_ID).build()));
        }

        @Test
        @DisplayName("[Exception Path] Đợt của người khác thì 3106")
        void rejectsOtherPatient() {
            givenCaller();

            assertForbidden(() -> ownerCheck.assertCurrentPatientOwns(
                    SkinLesionEpisode.builder().patientId(PERSON_ID + 1).build()));
        }
    }

    @Nested
    @DisplayName("isDoctorOrAdmin")
    class IsDoctorOrAdmin {

        @ParameterizedTest(name = "{0} -> {1}")
        @CsvSource({"bac_si, true", "admin, true", "benh_nhan, false", "dieu_duong, false"})
        @DisplayName("[Alternate Path] Chỉ bác sĩ và admin, theo tên vai trò trong database")
        void recognizesRoles(String role, boolean expected) {
            logIn(role);

            assertEquals(expected, ownerCheck.isDoctorOrAdmin());
        }
    }
}
