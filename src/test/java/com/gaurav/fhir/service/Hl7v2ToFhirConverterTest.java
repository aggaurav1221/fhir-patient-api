package com.gaurav.fhir.service;

import org.hl7.fhir.r4.model.Enumerations;
import org.hl7.fhir.r4.model.Patient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

/**
 * Unit tests for HL7 v2 → FHIR R4 conversion.
 * Tests the pipe-delimited parsing logic in complete isolation.
 */
@DisplayName("HL7v2 to FHIR Converter Tests")
class Hl7v2ToFhirConverterTest {

    private Hl7v2ToFhirConverter converter;

    // Sample HL7 v2.5 ADT^A01 message (Patient Admission)
    private static final String SAMPLE_HL7_MESSAGE =
            "MSH|^~\\&|HIS|HOSPITAL|FHIR_GW|DEST|20240115120000||ADT^A01|MSG001|P|2.5\r" +
            "PID|1||MRN12345^^^HOSPITAL^MR||Aggarwal^Gaurav^Kumar||19930812|M|||" +
            "123 Main St^Apt 4B^Delhi^DL^110001^IN|||9991945407";

    @BeforeEach
    void setUp() {
        converter = new Hl7v2ToFhirConverter();
    }

    @Test
    @DisplayName("Should convert HL7v2 ADT message to valid FHIR R4 Patient")
    void convertAdtToPatient_ValidMessage_ReturnsPatient() {
        Patient patient = converter.convertAdtToPatient(SAMPLE_HL7_MESSAGE);

        assertThat(patient).isNotNull();
        assertThat(patient.isActive()).isTrue();
    }

    @Test
    @DisplayName("Should correctly map PID-5 family and given name")
    void convertAdtToPatient_ValidMessage_MapsNameCorrectly() {
        Patient patient = converter.convertAdtToPatient(SAMPLE_HL7_MESSAGE);

        assertThat(patient.getName()).hasSize(1);
        assertThat(patient.getNameFirstRep().getFamily()).isEqualTo("Aggarwal");
        assertThat(patient.getNameFirstRep().getGivenAsSingleString()).contains("Gaurav");
    }

    @Test
    @DisplayName("Should correctly map PID-7 date of birth from HL7 YYYYMMDD to FHIR YYYY-MM-DD")
    void convertAdtToPatient_ValidMessage_MapsBirthDateCorrectly() {
        Patient patient = converter.convertAdtToPatient(SAMPLE_HL7_MESSAGE);

        assertThat(patient.getBirthDateElement().getValueAsString()).isEqualTo("1993-08-12");
    }

    @Test
    @DisplayName("Should correctly map PID-8 gender M → male")
    void convertAdtToPatient_MaleGender_ReturnsMale() {
        Patient patient = converter.convertAdtToPatient(SAMPLE_HL7_MESSAGE);

        assertThat(patient.getGender()).isEqualTo(Enumerations.AdministrativeGender.MALE);
    }

    @Test
    @DisplayName("Should correctly map PID-11 address fields")
    void convertAdtToPatient_ValidMessage_MapsAddressCorrectly() {
        Patient patient = converter.convertAdtToPatient(SAMPLE_HL7_MESSAGE);

        assertThat(patient.getAddress()).isNotEmpty();
        assertThat(patient.getAddressFirstRep().getCity()).isEqualTo("Delhi");
        assertThat(patient.getAddressFirstRep().getPostalCode()).isEqualTo("110001");
        assertThat(patient.getAddressFirstRep().getCountry()).isEqualTo("IN");
    }

    @Test
    @DisplayName("Should throw exception when PID segment is missing")
    void convertAdtToPatient_MissingPid_ThrowsException() {
        String messageWithoutPid =
                "MSH|^~\\&|HIS|HOSPITAL|FHIR_GW|DEST|20240115120000||ADT^A01|MSG001|P|2.5\r";

        assertThatThrownBy(() -> converter.convertAdtToPatient(messageWithoutPid))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("PID segment");
    }

    @Test
    @DisplayName("Should map female gender F → female")
    void convertAdtToPatient_FemaleGender_ReturnsFemale() {
        String femaleMsg = SAMPLE_HL7_MESSAGE.replace("|M|", "|F|");
        Patient patient = converter.convertAdtToPatient(femaleMsg);

        assertThat(patient.getGender()).isEqualTo(Enumerations.AdministrativeGender.FEMALE);
    }
}
