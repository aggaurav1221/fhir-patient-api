package com.gaurav.fhir.service;

import ca.uhn.fhir.context.FhirContext;
import ca.uhn.fhir.validation.FhirValidator;
import ca.uhn.fhir.validation.ValidationResult;
import com.gaurav.fhir.event.FhirEventPublisher;
import com.gaurav.fhir.exception.FhirResourceNotFoundException;
import com.gaurav.fhir.exception.FhirValidationException;
import com.gaurav.fhir.mapper.PatientMapper;
import com.gaurav.fhir.model.PatientDocument;
import com.gaurav.fhir.repository.PatientRepository;
import org.hl7.fhir.r4.model.Enumerations;
import org.hl7.fhir.r4.model.HumanName;
import org.hl7.fhir.r4.model.Patient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.*;

/**
 * Unit tests for PatientService.
 * Uses Mockito — no Spring context, no MongoDB, no Kafka.
 * Tests business logic in complete isolation.
 *
 * Pattern: AAA (Arrange → Act → Assert) with BDD-style given/when/then.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("PatientService Tests")
class PatientServiceTest {

    @Mock private PatientRepository   patientRepository;
    @Mock private FhirContext         fhirContext;
    @Mock private FhirValidator       fhirValidator;
    @Mock private PatientMapper       patientMapper;
    @Mock private FhirEventPublisher  eventPublisher;

    @InjectMocks
    private PatientService patientService;

    private Patient validFhirPatient;
    private PatientDocument sampleDocument;

    @BeforeEach
    void setUp() {
        // Build a minimal valid FHIR R4 Patient
        validFhirPatient = new Patient();
        validFhirPatient.setActive(true);
        validFhirPatient.setGender(Enumerations.AdministrativeGender.MALE);
        validFhirPatient.setBirthDateElement(new org.hl7.fhir.r4.model.DateType("1993-08-12"));
        validFhirPatient.addName()
                .setUse(HumanName.NameUse.OFFICIAL)
                .setFamily("Aggarwal")
                .addGiven("Gaurav");

        sampleDocument = PatientDocument.builder()
                .id("mongo-id-001")
                .patientId("patient-uuid-001")
                .active(true)
                .gender("male")
                .birthDate("1993-08-12")
                .fhirResourceJson("{\"resourceType\":\"Patient\"}")
                .resourceVersion(1L)
                .build();
    }

    // ── CREATE Tests ─────────────────────────────────────────────────

    @Nested
    @DisplayName("createPatient()")
    class CreatePatientTests {

        @Test
        @DisplayName("Should create patient successfully when FHIR resource is valid")
        void createPatient_ValidResource_ReturnsCreatedDocument() {
            // Arrange
            ValidationResult validResult = mock(ValidationResult.class);
            given(validResult.isSuccessful()).willReturn(true);
            given(fhirValidator.validateWithResult(any(Patient.class))).willReturn(validResult);
            given(fhirContext.newJsonParser()).willReturn(mock(ca.uhn.fhir.parser.IParser.class,
                    invocation -> "{}"));
            given(patientMapper.toDocument(any(Patient.class))).willReturn(sampleDocument);
            given(patientRepository.save(any(PatientDocument.class))).willReturn(sampleDocument);

            // Act
            PatientDocument result = patientService.createPatient(validFhirPatient);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.getPatientId()).isEqualTo("patient-uuid-001");
            then(patientRepository).should(times(1)).save(any(PatientDocument.class));
            then(eventPublisher).should(times(1)).publishPatientCreated(any(PatientDocument.class));
        }

        @Test
        @DisplayName("Should throw FhirValidationException when FHIR resource is invalid")
        void createPatient_InvalidResource_ThrowsValidationException() {
            // Arrange
            var mockMessage = mock(ca.uhn.fhir.validation.SingleValidationMessage.class);
            given(mockMessage.getSeverity()).willReturn(ca.uhn.fhir.validation.ResultSeverityEnum.ERROR);
            given(mockMessage.getMessage()).willReturn("Patient.name is required");

            ValidationResult invalidResult = mock(ValidationResult.class);
            given(invalidResult.isSuccessful()).willReturn(false);
            given(invalidResult.getMessages()).willReturn(java.util.List.of(mockMessage));
            given(fhirValidator.validateWithResult(any(Patient.class))).willReturn(invalidResult);

            // Act & Assert
            assertThatThrownBy(() -> patientService.createPatient(validFhirPatient))
                    .isInstanceOf(FhirValidationException.class)
                    .hasMessageContaining("FHIR R4 validation");

            then(patientRepository).should(never()).save(any());
            then(eventPublisher).should(never()).publishPatientCreated(any());
        }
    }

    // ── READ Tests ───────────────────────────────────────────────────

    @Nested
    @DisplayName("getPatientById()")
    class GetPatientTests {

        @Test
        @DisplayName("Should return patient document when patient exists")
        void getPatientById_ExistingPatient_ReturnsDocument() {
            // Arrange
            given(patientRepository.findByPatientId("patient-uuid-001"))
                    .willReturn(Optional.of(sampleDocument));

            // Act
            PatientDocument result = patientService.getPatientById("patient-uuid-001");

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.getPatientId()).isEqualTo("patient-uuid-001");
            assertThat(result.getGender()).isEqualTo("male");
        }

        @Test
        @DisplayName("Should throw FhirResourceNotFoundException when patient does not exist")
        void getPatientById_NonExistentPatient_ThrowsNotFoundException() {
            // Arrange
            given(patientRepository.findByPatientId("non-existent-id"))
                    .willReturn(Optional.empty());

            // Act & Assert
            assertThatThrownBy(() -> patientService.getPatientById("non-existent-id"))
                    .isInstanceOf(FhirResourceNotFoundException.class)
                    .hasMessageContaining("Patient")
                    .hasMessageContaining("non-existent-id");
        }
    }

    // ── DELETE Tests ─────────────────────────────────────────────────

    @Nested
    @DisplayName("deletePatient()")
    class DeletePatientTests {

        @Test
        @DisplayName("Should soft-delete patient by setting active=false")
        void deletePatient_ExistingPatient_SetsActiveToFalse() {
            // Arrange
            given(patientRepository.findByPatientId("patient-uuid-001"))
                    .willReturn(Optional.of(sampleDocument));
            given(patientRepository.save(any(PatientDocument.class))).willReturn(sampleDocument);

            // Act
            patientService.deletePatient("patient-uuid-001");

            // Assert — verify saved document has active=false
            then(patientRepository).should().save(argThat(doc -> !doc.isActive()));
            then(eventPublisher).should().publishPatientDeleted("patient-uuid-001");
        }
    }
}
