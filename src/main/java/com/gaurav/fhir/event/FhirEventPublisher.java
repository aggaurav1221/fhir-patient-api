package com.gaurav.fhir.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gaurav.fhir.model.ObservationDocument;
import com.gaurav.fhir.model.PatientDocument;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Publishes FHIR resource mutation events to Apache Kafka.
 *
 * Topics:
 * - fhir.patient.events     → Patient created/updated/deleted events
 * - fhir.observation.events → Observation created events
 * - fhir.alerts.critical    → Critical observation alerts (immediate priority)
 *
 * All events are published asynchronously to avoid impacting API response time.
 * Dead Letter Topic (DLT) configured for failed events: topic.name.DLT
 *
 * Event consumers:
 * - Analytics service (builds patient dashboards)
 * - Notification service (sends alerts to care teams)
 * - Audit service (HIPAA compliance audit trail)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FhirEventPublisher {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Value("${kafka.topics.patient-events:fhir.patient.events}")
    private String patientEventsTopic;

    @Value("${kafka.topics.observation-events:fhir.observation.events}")
    private String observationEventsTopic;

    @Value("${kafka.topics.critical-alerts:fhir.alerts.critical}")
    private String criticalAlertsTopic;

    // ── Patient Events ────────────────────────────────────────────

    @Async
    public void publishPatientCreated(PatientDocument patient) {
        FhirEvent event = FhirEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .eventType("PATIENT_CREATED")
                .resourceType("Patient")
                .resourceId(patient.getPatientId())
                .timestamp(Instant.now().toString())
                .sourceSystem(patient.getSourceSystem())
                .payload(patient)
                .build();
        publishEvent(patientEventsTopic, patient.getPatientId(), event);
    }

    @Async
    public void publishPatientUpdated(PatientDocument patient) {
        FhirEvent event = FhirEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .eventType("PATIENT_UPDATED")
                .resourceType("Patient")
                .resourceId(patient.getPatientId())
                .timestamp(Instant.now().toString())
                .sourceSystem(patient.getSourceSystem())
                .payload(patient)
                .build();
        publishEvent(patientEventsTopic, patient.getPatientId(), event);
    }

    @Async
    public void publishPatientDeleted(String patientId) {
        FhirEvent event = FhirEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .eventType("PATIENT_DELETED")
                .resourceType("Patient")
                .resourceId(patientId)
                .timestamp(Instant.now().toString())
                .build();
        publishEvent(patientEventsTopic, patientId, event);
    }

    // ── Observation Events ────────────────────────────────────────

    @Async
    public void publishObservationCreated(ObservationDocument observation) {
        FhirEvent event = FhirEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .eventType("OBSERVATION_CREATED")
                .resourceType("Observation")
                .resourceId(observation.getObservationId())
                .patientId(observation.getPatientId())
                .timestamp(Instant.now().toString())
                .payload(observation)
                .build();
        // Key by patientId — ensures all events for same patient go to same partition (ordering)
        publishEvent(observationEventsTopic, observation.getPatientId(), event);
    }

    /**
     * Critical observation alert — published synchronously for guaranteed delivery.
     * Used for real-time nurse/clinician alerts. Highest priority.
     */
    public void publishCriticalObservationAlert(ObservationDocument observation) {
        FhirEvent event = FhirEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .eventType("CRITICAL_OBSERVATION_ALERT")
                .resourceType("Observation")
                .resourceId(observation.getObservationId())
                .patientId(observation.getPatientId())
                .timestamp(Instant.now().toString())
                .severity("CRITICAL")
                .payload(observation)
                .build();

        // Synchronous send — await confirmation for critical alerts
        try {
            String payload = objectMapper.writeValueAsString(event);
            CompletableFuture<SendResult<String, String>> future =
                    kafkaTemplate.send(criticalAlertsTopic, observation.getPatientId(), payload);
            future.whenComplete((result, ex) -> {
                if (ex != null) {
                    log.error("CRITICAL: Failed to publish critical alert for patientId={}: {}",
                            observation.getPatientId(), ex.getMessage());
                } else {
                    log.warn("Critical alert published: patientId={}, partition={}, offset={}",
                            observation.getPatientId(),
                            result.getRecordMetadata().partition(),
                            result.getRecordMetadata().offset());
                }
            });
            future.join(); // Block for critical alerts — must not be lost
        } catch (Exception e) {
            log.error("Failed to serialize/publish critical alert", e);
        }
    }

    // ── Private helper ────────────────────────────────────────────

    private void publishEvent(String topic, String key, FhirEvent event) {
        try {
            String payload = objectMapper.writeValueAsString(event);
            kafkaTemplate.send(topic, key, payload)
                    .whenComplete((result, ex) -> {
                        if (ex != null) {
                            log.error("Failed to publish {} to topic {}: {}",
                                    event.getEventType(), topic, ex.getMessage());
                        } else {
                            log.debug("Published {} → topic={}, partition={}, offset={}",
                                    event.getEventType(), topic,
                                    result.getRecordMetadata().partition(),
                                    result.getRecordMetadata().offset());
                        }
                    });
        } catch (Exception e) {
            log.error("Failed to serialize FHIR event: {}", event.getEventType(), e);
        }
    }
}
