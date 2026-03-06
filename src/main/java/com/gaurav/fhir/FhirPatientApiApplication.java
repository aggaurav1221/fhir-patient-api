package com.gaurav.fhir;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.data.mongodb.config.EnableMongoAuditing;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * FHIR Patient Management API
 *
 * A production-grade FHIR R4 REST API demonstrating:
 * - HL7 FHIR R4 Patient, Observation, Encounter resource management
 * - HL7 v2 to FHIR R4 conversion pipeline via Apache Camel
 * - SMART on FHIR OAuth2 authorisation (Spring Security Resource Server)
 * - Apache Kafka event publishing on every FHIR resource mutation
 * - MongoDB as FHIR resource store with optimised indexing
 * - HAPI FHIR validation against US Core R4 profiles
 * - Resilience4j circuit breaker for downstream calls
 * - Prometheus metrics via Spring Boot Actuator
 *
 * @author Gaurav Aggarwal
 * @version 1.0.0
 */
@SpringBootApplication
@EnableKafka
@EnableAsync
@EnableCaching
@EnableMongoAuditing
@ConfigurationPropertiesScan
public class FhirPatientApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(FhirPatientApiApplication.class, args);
    }
}
