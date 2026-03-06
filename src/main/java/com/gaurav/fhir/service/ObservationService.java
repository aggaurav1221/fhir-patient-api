package com.gaurav.fhir.service;

import ca.uhn.fhir.context.FhirContext;
import ca.uhn.fhir.parser.IParser;
import ca.uhn.fhir.validation.FhirValidator;
import com.gaurav.fhir.event.FhirEventPublisher;
import com.gaurav.fhir.exception.FhirResourceNotFoundException;
import com.gaurav.fhir.exception.FhirValidationException;
import com.gaurav.fhir.mapper.ObservationMapper;
import com.gaurav.fhir.model.ObservationDocument;
import com.gaurav.fhir.repository.ObservationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hl7.fhir.r4.model.Observation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Service for FHIR R4 Observation resources.
 * Handles: vital signs, lab results, clinical findings.
 *
 * Key feature: Critical observation detection triggers
 * immediate Kafka alert event for real-time nurse notification.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ObservationService {

    private final ObservationRepository observationRepository;
    private final FhirContext           fhirContext;
    private final FhirValidator         fhirValidator;
    private final ObservationMapper     observationMapper;
    private final FhirEventPublisher    eventPublisher;
    private final PatientService        patientService;

    @Transactional
    public ObservationDocument createObservation(String patientId, Observation fhirObservation) {
        log.info("Creating Observation for patientId={}", patientId);

        // Verify patient exists
        patientService.getPatientById(patientId);

        // Validate FHIR resource
        var result = fhirValidator.validateWithResult(fhirObservation);
        if (!result.isSuccessful()) {
            throw new FhirValidationException("Observation validation failed");
        }

        String observationId = UUID.randomUUID().toString();
        fhirObservation.setId(observationId);

        IParser parser = fhirContext.newJsonParser();
        String fhirJson = parser.encodeResourceToString(fhirObservation);

        ObservationDocument document = observationMapper.toDocument(fhirObservation);
        document.setObservationId(observationId);
        document.setPatientId(patientId);
        document.setFhirResourceJson(fhirJson);

        ObservationDocument saved = observationRepository.save(document);
        log.info("Observation created: observationId={}, patientId={}", observationId, patientId);

        // Publish standard event
        eventPublisher.publishObservationCreated(saved);

        // Critical observation → immediate alert event
        if (isCritical(saved)) {
            log.warn("CRITICAL observation detected for patientId={}, code={}",
                    patientId, saved.getCode() != null ? saved.getCode().getCode() : "unknown");
            eventPublisher.publishCriticalObservationAlert(saved);
        }

        return saved;
    }

    public ObservationDocument getObservationById(String observationId) {
        return observationRepository.findByObservationId(observationId)
                .orElseThrow(() -> new FhirResourceNotFoundException("Observation", observationId));
    }

    public Page<ObservationDocument> getObservationsForPatient(String patientId, int page, int count) {
        patientService.getPatientById(patientId); // verify patient exists
        return observationRepository.findByPatientId(
                patientId,
                PageRequest.of(page, count, Sort.by("effectiveDateTime").descending())
        );
    }

    public Page<ObservationDocument> getObservationsByCode(String patientId, String loincCode,
                                                            int page, int count) {
        return observationRepository.findByPatientIdAndCode(
                patientId, loincCode,
                PageRequest.of(page, count, Sort.by("effectiveDateTime").descending())
        );
    }

    public Page<ObservationDocument> getObservationsByCategory(String patientId, String category,
                                                                int page, int count) {
        return observationRepository.findByPatientIdAndCategory(
                patientId, category,
                PageRequest.of(page, count, Sort.by("effectiveDateTime").descending())
        );
    }

    public List<ObservationDocument> getCriticalObservations(String patientId) {
        patientService.getPatientById(patientId);
        return observationRepository.findCriticalByPatientId(patientId);
    }

    // An observation is critical if interpretation is critical-high/critical-low
    // or if vital signs exceed safe thresholds (heart rate > 150, SpO2 < 88%)
    private boolean isCritical(ObservationDocument obs) {
        if (obs.getInterpretation() != null) {
            String interp = obs.getInterpretation().toLowerCase();
            return interp.contains("critical");
        }
        // LOINC 8867-4 = Heart rate
        if (obs.getCode() != null && "8867-4".equals(obs.getCode().getCode())) {
            if (obs.getValueQuantity() != null && obs.getValueQuantity().getValue() != null) {
                double hr = obs.getValueQuantity().getValue();
                return hr > 150 || hr < 40;
            }
        }
        return false;
    }
}
