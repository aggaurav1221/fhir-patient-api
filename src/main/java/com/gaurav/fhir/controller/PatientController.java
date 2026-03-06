package com.gaurav.fhir.controller;

import ca.uhn.fhir.context.FhirContext;
import ca.uhn.fhir.parser.IParser;
import com.gaurav.fhir.model.PatientDocument;
import com.gaurav.fhir.service.Hl7v2ToFhirConverter;
import com.gaurav.fhir.service.PatientService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hl7.fhir.r4.model.Bundle;
import org.hl7.fhir.r4.model.Patient;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * FHIR R4 Patient Resource Controller.
 *
 * Implements FHIR RESTful API specification:
 * - Content-Type: application/fhir+json (FHIR media type)
 * - FHIR search parameters: name, family, gender, birthdate, identifier, active
 * - FHIR Bundle responses for search results
 * - SMART on FHIR scope enforcement via Spring Security
 *
 * Base URL: /fhir/r4/Patient
 */
@Slf4j
@RestController
@RequestMapping("/fhir/r4/Patient")
@RequiredArgsConstructor
@Tag(name = "FHIR Patient", description = "FHIR R4 Patient resource CRUD and search operations")
@SecurityRequirement(name = "bearerAuth")
public class PatientController {

    private static final String FHIR_JSON = "application/fhir+json";

    private final PatientService       patientService;
    private final Hl7v2ToFhirConverter hl7Converter;
    private final FhirContext          fhirContext;

    // ── CREATE ── POST /fhir/r4/Patient ─────────────────────────────

    @PostMapping(consumes = {FHIR_JSON, MediaType.APPLICATION_JSON_VALUE},
                 produces = FHIR_JSON)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('SCOPE_patient.write')")
    @Operation(summary = "Create a new FHIR Patient resource",
               description = "Validates against FHIR R4 spec, stores in MongoDB, publishes Kafka event")
    public ResponseEntity<String> createPatient(@RequestBody String fhirJson) {
        log.info("POST /fhir/r4/Patient");

        Patient fhirPatient = parseFhirJson(fhirJson);
        PatientDocument created = patientService.createPatient(fhirPatient);

        Patient responsePatient = patientService.getFhirPatientById(created.getPatientId());
        String responseJson = serializeFhirJson(responsePatient);

        return ResponseEntity.status(HttpStatus.CREATED)
                .header(HttpHeaders.CONTENT_TYPE, FHIR_JSON)
                .header("Location", "/fhir/r4/Patient/" + created.getPatientId())
                .header("ETag", "W/\"" + created.getResourceVersion() + "\"")
                .body(responseJson);
    }

    // ── READ ── GET /fhir/r4/Patient/{id} ───────────────────────────

    @GetMapping(value = "/{id}", produces = FHIR_JSON)
    @PreAuthorize("hasAuthority('SCOPE_patient.read')")
    @Operation(summary = "Read a FHIR Patient by logical ID")
    public ResponseEntity<String> getPatient(
            @PathVariable @Parameter(description = "FHIR Patient logical ID") String id) {

        log.info("GET /fhir/r4/Patient/{}", id);
        PatientDocument doc = patientService.getPatientById(id);
        Patient fhirPatient = patientService.getFhirPatientById(id);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, FHIR_JSON)
                .header("ETag", "W/\"" + doc.getResourceVersion() + "\"")
                .body(serializeFhirJson(fhirPatient));
    }

    // ── UPDATE ── PUT /fhir/r4/Patient/{id} ─────────────────────────

    @PutMapping(value = "/{id}",
                consumes = {FHIR_JSON, MediaType.APPLICATION_JSON_VALUE},
                produces = FHIR_JSON)
    @PreAuthorize("hasAuthority('SCOPE_patient.write')")
    @Operation(summary = "Update a FHIR Patient resource (full replacement)")
    public ResponseEntity<String> updatePatient(@PathVariable String id,
                                                @RequestBody String fhirJson) {
        log.info("PUT /fhir/r4/Patient/{}", id);

        Patient fhirPatient = parseFhirJson(fhirJson);
        PatientDocument updated = patientService.updatePatient(id, fhirPatient);
        Patient responsePatient = patientService.getFhirPatientById(id);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, FHIR_JSON)
                .header("ETag", "W/\"" + updated.getResourceVersion() + "\"")
                .body(serializeFhirJson(responsePatient));
    }

    // ── DELETE ── DELETE /fhir/r4/Patient/{id} ──────────────────────

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('SCOPE_patient.write')")
    @Operation(summary = "Delete a FHIR Patient resource (soft delete — sets active=false)")
    public ResponseEntity<Void> deletePatient(@PathVariable String id) {
        log.info("DELETE /fhir/r4/Patient/{}", id);
        patientService.deletePatient(id);
        return ResponseEntity.noContent().build();
    }

    // ── SEARCH ── GET /fhir/r4/Patient?name=...&_count=20 ───────────

    @GetMapping(produces = FHIR_JSON)
    @PreAuthorize("hasAuthority('SCOPE_patient.read')")
    @Operation(summary = "Search FHIR Patients",
               description = "Supports: name, family, gender, birthdate, identifier, active, _count, _page")
    public ResponseEntity<String> searchPatients(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String family,
            @RequestParam(required = false) String gender,
            @RequestParam(required = false) String birthdate,
            @RequestParam(required = false) String identifier,
            @RequestParam(required = false) Boolean active,
            @RequestParam(name = "_count", defaultValue = "20") int count,
            @RequestParam(name = "_page",  defaultValue = "0")  int page) {

        log.info("GET /fhir/r4/Patient?name={}&family={}&gender={}&_count={}", name, family, gender, count);

        Page<PatientDocument> results;

        if (identifier != null && identifier.contains("|")) {
            // identifier=http://system|value
            String[] parts = identifier.split("\\|", 2);
            PatientDocument doc = patientService.searchByIdentifier(parts[0], parts[1]);
            Bundle bundle = buildSearchBundle(List.of(doc), 1, page, count);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_TYPE, FHIR_JSON)
                    .body(serializeFhirJson(bundle));
        } else if (name != null) {
            results = patientService.searchByName(name, page, count);
        } else if (family != null) {
            results = patientService.searchByFamilyName(family, page, count);
        } else if (gender != null && birthdate != null) {
            results = patientService.searchByGenderAndBirthDate(gender, birthdate, page, count);
        } else {
            results = patientService.searchByName("", page, count); // return all
        }

        Bundle bundle = buildSearchBundle(results.getContent(),
                (int) results.getTotalElements(), page, count);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, FHIR_JSON)
                .body(serializeFhirJson(bundle));
    }

    // ── HL7v2 Ingestion ── POST /fhir/r4/Patient/$convert-hl7v2 ────

    @PostMapping(value = "/$convert-hl7v2",
                 consumes = MediaType.TEXT_PLAIN_VALUE,
                 produces = FHIR_JSON)
    @PreAuthorize("hasAuthority('SCOPE_patient.write')")
    @Operation(summary = "Convert HL7 v2 ADT message to FHIR Patient and persist",
               description = "Accepts raw HL7v2 pipe-delimited message, converts to FHIR R4, stores in MongoDB")
    public ResponseEntity<String> ingestHl7v2Patient(@RequestBody String hl7Message) {
        log.info("POST /fhir/r4/Patient/$convert-hl7v2 — HL7v2 ingestion");

        Patient fhirPatient = hl7Converter.convertAdtToPatient(hl7Message);
        PatientDocument created = patientService.createPatient(fhirPatient);
        Patient responsePatient = patientService.getFhirPatientById(created.getPatientId());

        return ResponseEntity.status(HttpStatus.CREATED)
                .header(HttpHeaders.CONTENT_TYPE, FHIR_JSON)
                .header("Location", "/fhir/r4/Patient/" + created.getPatientId())
                .body(serializeFhirJson(responsePatient));
    }

    // ── Private helpers ───────────────────────────────────────────────

    private Patient parseFhirJson(String json) {
        IParser parser = fhirContext.newJsonParser();
        return parser.parseResource(Patient.class, json);
    }

    private String serializeFhirJson(org.hl7.fhir.instance.model.api.IBaseResource resource) {
        return fhirContext.newJsonParser().setPrettyPrint(true).encodeResourceToString(resource);
    }

    private Bundle buildSearchBundle(List<PatientDocument> docs, int total, int page, int count) {
        Bundle bundle = new Bundle();
        bundle.setType(Bundle.BundleType.SEARCHSET);
        bundle.setTotal(total);

        for (PatientDocument doc : docs) {
            Bundle.BundleEntryComponent entry = bundle.addEntry();
            entry.setFullUrl("/fhir/r4/Patient/" + doc.getPatientId());
            Patient p = patientService.getFhirPatientById(doc.getPatientId());
            entry.setResource(p);
            entry.getSearch().setMode(Bundle.SearchEntryMode.MATCH);
        }

        return bundle;
    }
}
