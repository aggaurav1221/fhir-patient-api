package com.gaurav.fhir.repository;

import com.gaurav.fhir.model.ObservationDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * MongoDB repository for FHIR Observation resources.
 *
 * Implements FHIR R4 search: Observation?subject=Patient/123&code=8867-4&date=gt2024-01-01
 */
@Repository
public interface ObservationRepository extends MongoRepository<ObservationDocument, String> {

    Optional<ObservationDocument> findByObservationId(String observationId);

    // FHIR search: Observation?subject=Patient/[patientId]
    Page<ObservationDocument> findByPatientId(String patientId, Pageable pageable);

    // FHIR search: Observation?subject=Patient/[id]&code=[loincCode]
    @Query("{ 'patientId': ?0, 'code.code': ?1 }")
    Page<ObservationDocument> findByPatientIdAndCode(String patientId, String code, Pageable pageable);

    // FHIR search: Observation?subject=Patient/[id]&category=vital-signs
    Page<ObservationDocument> findByPatientIdAndCategory(String patientId, String category, Pageable pageable);

    // FHIR search: Observation?subject=Patient/[id]&status=final
    Page<ObservationDocument> findByPatientIdAndStatus(String patientId, String status, Pageable pageable);

    // Critical observations for alerting
    @Query("{ 'patientId': ?0, 'interpretation': { $in: ['critical-high', 'critical-low', 'critical'] } }")
    List<ObservationDocument> findCriticalByPatientId(String patientId);

    // Date range: Observation?date=ge2024-01-01&date=le2024-12-31
    @Query("{ 'patientId': ?0, 'effectiveDateTime': { $gte: ?1, $lte: ?2 } }")
    Page<ObservationDocument> findByPatientIdAndDateRange(String patientId,
                                                           String fromDate,
                                                           String toDate,
                                                           Pageable pageable);
}
