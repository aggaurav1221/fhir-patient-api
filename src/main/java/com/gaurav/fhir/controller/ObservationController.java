package com.gaurav.fhir.controller;

import ca.uhn.fhir.context.FhirContext;
import com.gaurav.fhir.model.ObservationDocument;
import com.gaurav.fhir.service.ObservationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hl7.fhir.r4.model.Observation;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * FHIR R4 Observation Resource Controller.
 *
 * FHIR search parameters:
 * - subject (patient reference), code (LOINC), category, status, date
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@Tag(name = "FHIR Observation", description = "Vital signs, lab results, and clinical findings")
public class ObservationController {

    private static final String FHIR_JSON = "application/fhir+json";

    private final ObservationService observationService;
    private final FhirContext        fhirContext;

    @PostMapping(value = "/fhir/r4/Patient/{patientId}/Observation",
                 consumes = {FHIR_JSON, "application/json"},
                 produces = FHIR_JSON)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('SCOPE_observation.write')")
    @Operation(summary = "Create an Observation for a Patient")
    public ResponseEntity<ObservationDocument> createObservation(
            @PathVariable String patientId,
            @RequestBody String fhirJson) {

        Observation fhirObs = fhirContext.newJsonParser()
                .parseResource(Observation.class, fhirJson);
        ObservationDocument created = observationService.createObservation(patientId, fhirObs);

        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping(value = "/fhir/r4/Patient/{patientId}/Observation", produces = FHIR_JSON)
    @PreAuthorize("hasAuthority('SCOPE_observation.read')")
    @Operation(summary = "Get all Observations for a Patient")
    public Page<ObservationDocument> getObservations(
            @PathVariable String patientId,
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String category,
            @RequestParam(name = "_count", defaultValue = "20") int count,
            @RequestParam(name = "_page",  defaultValue = "0")  int page) {

        if (code != null) return observationService.getObservationsByCode(patientId, code, page, count);
        if (category != null) return observationService.getObservationsByCategory(patientId, category, page, count);
        return observationService.getObservationsForPatient(patientId, page, count);
    }

    @GetMapping("/fhir/r4/Patient/{patientId}/Observation/critical")
    @PreAuthorize("hasAuthority('SCOPE_observation.read')")
    @Operation(summary = "Get all critical Observations for a Patient — for alerting dashboards")
    public List<ObservationDocument> getCriticalObservations(@PathVariable String patientId) {
        return observationService.getCriticalObservations(patientId);
    }

    @GetMapping(value = "/fhir/r4/Observation/{id}", produces = FHIR_JSON)
    @PreAuthorize("hasAuthority('SCOPE_observation.read')")
    @Operation(summary = "Read a single Observation by ID")
    public ObservationDocument getObservation(@PathVariable String id) {
        return observationService.getObservationById(id);
    }
}
