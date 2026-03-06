package com.gaurav.fhir.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Kafka event envelope for all FHIR resource mutations.
 *
 * Event types: PATIENT_CREATED, PATIENT_UPDATED, PATIENT_DELETED,
 *              OBSERVATION_CREATED, CRITICAL_OBSERVATION_ALERT
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FhirEvent {
    private String eventId;
    private String eventType;
    private String resourceType;
    private String resourceId;
    private String patientId;
    private String timestamp;
    private String sourceSystem;
    private String severity;      // null | CRITICAL
    private Object payload;       // PatientDocument or ObservationDocument
}
