package com.gaurav.fhir.repository;

import com.gaurav.fhir.model.PatientDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * MongoDB repository for FHIR Patient resources.
 *
 * Implements FHIR R4 search parameters:
 * - _id, identifier, name, birthdate, gender, active, address
 */
@Repository
public interface PatientRepository extends MongoRepository<PatientDocument, String> {

    Optional<PatientDocument> findByPatientId(String patientId);

    Optional<PatientDocument> findByNhsId(String nhsId);

    boolean existsByPatientId(String patientId);

    // FHIR search: Patient?family=Smith
    @Query("{ 'name.family': { $regex: ?0, $options: 'i' } }")
    Page<PatientDocument> findByFamilyName(String family, Pageable pageable);

    // FHIR search: Patient?name=John
    @Query("{ $or: [ " +
           "  { 'name.family': { $regex: ?0, $options: 'i' } }, " +
           "  { 'name.given': { $regex: ?0, $options: 'i' } } " +
           "] }")
    Page<PatientDocument> findByName(String name, Pageable pageable);

    // FHIR search: Patient?gender=male&birthdate=1990-01-01
    Page<PatientDocument> findByGenderAndBirthDate(String gender, String birthDate, Pageable pageable);

    // FHIR search: Patient?active=true
    Page<PatientDocument> findByActive(boolean active, Pageable pageable);

    // FHIR search: Patient?identifier=http://system|value
    @Query("{ 'identifier': { $elemMatch: { 'system': ?0, 'value': ?1 } } }")
    Optional<PatientDocument> findByIdentifierSystemAndValue(String system, String value);

    // FHIR search: Patient?address-city=Delhi
    @Query("{ 'address.city': { $regex: ?0, $options: 'i' } }")
    Page<PatientDocument> findByAddressCity(String city, Pageable pageable);
}
