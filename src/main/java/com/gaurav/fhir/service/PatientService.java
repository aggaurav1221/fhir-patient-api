package com.gaurav.fhir.service;

import ca.uhn.fhir.context.FhirContext;
import ca.uhn.fhir.parser.IParser;
import ca.uhn.fhir.validation.FhirValidator;
import ca.uhn.fhir.validation.ValidationResult;
import com.gaurav.fhir.event.FhirEventPublisher;
import com.gaurav.fhir.exception.FhirResourceNotFoundException;
import com.gaurav.fhir.exception.FhirValidationException;
import com.gaurav.fhir.mapper.PatientMapper;
import com.gaurav.fhir.model.PatientDocument;
import com.gaurav.fhir.repository.PatientRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hl7.fhir.r4.model.Patient;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Core service for FHIR R4 Patient resource management.
 *
 * Responsibilities:
 * 1. FHIR R4 validation using HAPI FHIR validator
 * 2. Persist Patient resources to MongoDB
 * 3. Publish FhirPatientEvent to Kafka on every mutation
 * 4. Cache patient lookups (Caffeine / Redis)
 * 5. Implement FHIR search parameters
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PatientService {

    private final PatientRepository       patientRepository;
    private final FhirContext             fhirContext;
    private final FhirValidator           fhirValidator;
    private final PatientMapper           patientMapper;
    private final FhirEventPublisher      eventPublisher;

    // ── CREATE ──────────────────────────────────────────────────────

    /**
     * Create a new FHIR Patient resource.
     * Validates against FHIR R4 spec, persists to MongoDB, publishes Kafka event.
     */
    @Transactional
    public PatientDocument createPatient(Patient fhirPatient) {
        log.info("Creating new FHIR Patient resource");

        // 1. Validate against FHIR R4 spec
        validateFhirResource(fhirPatient);

        // 2. Assign server-managed logical ID
        String patientId = UUID.randomUUID().toString();
        fhirPatient.setId(patientId);

        // 3. Serialize FHIR resource to JSON for storage
        String fhirJson = serializeToJson(fhirPatient);

        // 4. Map to MongoDB document
        PatientDocument document = patientMapper.toDocument(fhirPatient);
        document.setPatientId(patientId);
        document.setFhirResourceJson(fhirJson);
        document.setSourceSystem("API");

        // 5. Persist
        PatientDocument saved = patientRepository.save(document);
        log.info("Patient created successfully: patientId={}", patientId);

        // 6. Publish Kafka event (async — does not affect response time)
        eventPublisher.publishPatientCreated(saved);

        return saved;
    }

    // ── READ ────────────────────────────────────────────────────────

    /**
     * Retrieve FHIR Patient by logical ID.
     * Cached with Caffeine (5 min TTL) for hot patients.
     */
    @Cacheable(value = "patients", key = "#patientId")
    public PatientDocument getPatientById(String patientId) {
        log.debug("Fetching patient: patientId={}", patientId);
        return patientRepository.findByPatientId(patientId)
                .orElseThrow(() -> new FhirResourceNotFoundException(
                        "Patient", patientId));
    }

    /**
     * Parse stored JSON back to FHIR R4 Patient resource.
     * Used for full FHIR API compliance (application/fhir+json responses).
     */
    @Cacheable(value = "fhir-patients", key = "#patientId")
    public Patient getFhirPatientById(String patientId) {
        PatientDocument doc = getPatientById(patientId);
        return deserializeFromJson(doc.getFhirResourceJson());
    }

    // ── SEARCH ──────────────────────────────────────────────────────

    /**
     * FHIR search: GET /Patient?name=John&_count=20&_page=0
     */
    public Page<PatientDocument> searchByName(String name, int page, int count) {
        Pageable pageable = PageRequest.of(page, count, Sort.by("name.family").ascending());
        return patientRepository.findByName(name, pageable);
    }

    /**
     * FHIR search: GET /Patient?family=Aggarwal
     */
    public Page<PatientDocument> searchByFamilyName(String family, int page, int count) {
        Pageable pageable = PageRequest.of(page, count);
        return patientRepository.findByFamilyName(family, pageable);
    }

    /**
     * FHIR search: GET /Patient?gender=male&birthdate=1993-08-12
     */
    public Page<PatientDocument> searchByGenderAndBirthDate(String gender,
                                                             String birthDate,
                                                             int page, int count) {
        Pageable pageable = PageRequest.of(page, count);
        return patientRepository.findByGenderAndBirthDate(gender, birthDate, pageable);
    }

    /**
     * FHIR search: GET /Patient?identifier=http://abdm.gov.in/patients|ABHA123
     */
    public PatientDocument searchByIdentifier(String system, String value) {
        return patientRepository.findByIdentifierSystemAndValue(system, value)
                .orElseThrow(() -> new FhirResourceNotFoundException(
                        "Patient", "identifier=" + system + "|" + value));
    }

    // ── UPDATE ──────────────────────────────────────────────────────

    /**
     * FHIR update: PUT /Patient/{id}
     * Full resource replacement. Increments version, evicts cache.
     */
    @Transactional
    @CacheEvict(value = {"patients", "fhir-patients"}, key = "#patientId")
    public PatientDocument updatePatient(String patientId, Patient fhirPatient) {
        log.info("Updating FHIR Patient: patientId={}", patientId);

        PatientDocument existing = getPatientById(patientId);

        // Validate updated resource
        validateFhirResource(fhirPatient);
        fhirPatient.setId(patientId);

        String fhirJson = serializeToJson(fhirPatient);
        PatientDocument updated = patientMapper.toDocument(fhirPatient);
        updated.setId(existing.getId());
        updated.setPatientId(patientId);
        updated.setFhirResourceJson(fhirJson);
        updated.setSourceSystem(existing.getSourceSystem());
        updated.setCreatedAt(existing.getCreatedAt());

        PatientDocument saved = patientRepository.save(updated);
        log.info("Patient updated: patientId={}, version={}", patientId, saved.getResourceVersion());

        eventPublisher.publishPatientUpdated(saved);
        return saved;
    }

    // ── DELETE ──────────────────────────────────────────────────────

    /**
     * FHIR delete: DELETE /Patient/{id}
     * Soft-delete by setting active=false (FHIR best practice for patient records).
     */
    @Transactional
    @CacheEvict(value = {"patients", "fhir-patients"}, key = "#patientId")
    public void deletePatient(String patientId) {
        log.info("Soft-deleting FHIR Patient: patientId={}", patientId);

        PatientDocument patient = getPatientById(patientId);
        patient.setActive(false);
        patientRepository.save(patient);

        eventPublisher.publishPatientDeleted(patientId);
        log.info("Patient deactivated: patientId={}", patientId);
    }

    // ── Private Helpers ──────────────────────────────────────────────

    private void validateFhirResource(Patient patient) {
        ValidationResult result = fhirValidator.validateWithResult(patient);
        if (!result.isSuccessful()) {
            String issues = result.getMessages().stream()
                    .filter(m -> m.getSeverity().ordinal() >=
                                 ca.uhn.fhir.validation.ResultSeverityEnum.ERROR.ordinal())
                    .map(m -> "[" + m.getSeverity() + "] " + m.getMessage())
                    .reduce("", (a, b) -> a + "\n" + b);
            log.warn("FHIR validation failed: {}", issues);
            throw new FhirValidationException("Patient resource failed FHIR R4 validation: " + issues);
        }
    }

    private String serializeToJson(Patient patient) {
        IParser parser = fhirContext.newJsonParser().setPrettyPrint(false);
        return parser.encodeResourceToString(patient);
    }

    private Patient deserializeFromJson(String json) {
        IParser parser = fhirContext.newJsonParser();
        return parser.parseResource(Patient.class, json);
    }
}
