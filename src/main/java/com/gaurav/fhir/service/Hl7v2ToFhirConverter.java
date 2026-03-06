package com.gaurav.fhir.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hl7.fhir.r4.model.*;
import org.springframework.stereotype.Service;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Arrays;

/**
 * HL7 v2.x → FHIR R4 Conversion Service.
 *
 * Converts HL7 v2 ADT (Admit/Discharge/Transfer) messages to FHIR R4 Patient resources.
 *
 * HL7 v2 pipe-delimited format example:
 *   MSH|^~\&|SENDER|FACILITY|RECEIVER|DEST|20240115120000||ADT^A01|MSG001|P|2.5
 *   PID|1||MRN12345^^^HOSPITAL^MR||Aggarwal^Gaurav^||19930812|M|||123 Main St^^Delhi^^110001^IN
 *
 * This is a core competency from the Deloitte FHIR project — converting legacy
 * hospital HL7v2 feeds to modern FHIR R4 resources.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class Hl7v2ToFhirConverter {

    private static final String DATE_FORMAT_HL7  = "yyyyMMdd";
    private static final String DATE_FORMAT_FHIR = "yyyy-MM-dd";

    /**
     * Convert a raw HL7 v2 ADT message string to a FHIR R4 Patient resource.
     *
     * @param hl7Message Raw HL7 v2 pipe-delimited message
     * @return FHIR R4 Patient resource
     */
    public Patient convertAdtToPatient(String hl7Message) {
        log.info("Converting HL7v2 ADT message to FHIR R4 Patient");

        String[] segments = hl7Message.split("\r|\n");
        String pidSegment = findSegment(segments, "PID");

        if (pidSegment == null) {
            throw new IllegalArgumentException("HL7 message missing PID segment");
        }

        String[] pid = pidSegment.split("\\|", -1);
        Patient patient = new Patient();

        // PID-3: Patient Identifier List → FHIR identifier
        if (pid.length > 3 && !pid[3].isBlank()) {
            mapIdentifiers(patient, pid[3]);
        }

        // PID-5: Patient Name → FHIR HumanName
        if (pid.length > 5 && !pid[5].isBlank()) {
            mapName(patient, pid[5]);
        }

        // PID-7: Date of Birth → FHIR birthDate
        if (pid.length > 7 && !pid[7].isBlank()) {
            mapBirthDate(patient, pid[7]);
        }

        // PID-8: Administrative Sex → FHIR gender
        if (pid.length > 8 && !pid[8].isBlank()) {
            mapGender(patient, pid[8]);
        }

        // PID-11: Patient Address → FHIR address
        if (pid.length > 11 && !pid[11].isBlank()) {
            mapAddress(patient, pid[11]);
        }

        // PID-13: Phone Number (Home) → FHIR telecom
        if (pid.length > 13 && !pid[13].isBlank()) {
            mapTelecom(patient, pid[13], ContactPoint.ContactPointUse.HOME);
        }

        patient.setActive(true);

        log.info("HL7v2 → FHIR conversion complete. Patient name: {}",
                patient.getNameFirstRep().getNameAsSingleString());
        return patient;
    }

    // ── Mapping helpers ──────────────────────────────────────────────

    private void mapIdentifiers(Patient patient, String pidField) {
        // PID-3 format: MRN12345^^^HOSPITAL^MR
        String[] parts = pidField.split("\\^", -1);
        if (parts.length > 0) {
            Identifier identifier = new Identifier();
            identifier.setValue(parts[0]);
            if (parts.length > 3) {
                identifier.setSystem("http://hospital.org/patients/" + parts[3].toLowerCase());
            }
            if (parts.length > 4) {
                identifier.getType().addCoding()
                        .setSystem("http://terminology.hl7.org/CodeSystem/v2-0203")
                        .setCode(parts[4]);
            }
            patient.addIdentifier(identifier);
        }
    }

    private void mapName(Patient patient, String pidField) {
        // PID-5 format: FamilyName^GivenName^MiddleName
        String[] parts = pidField.split("\\^", -1);
        HumanName name = new HumanName();
        name.setUse(HumanName.NameUse.OFFICIAL);

        if (parts.length > 0 && !parts[0].isBlank()) name.setFamily(parts[0]);
        if (parts.length > 1 && !parts[1].isBlank()) name.addGiven(parts[1]);
        if (parts.length > 2 && !parts[2].isBlank()) name.addGiven(parts[2]);

        patient.addName(name);
    }

    private void mapBirthDate(Patient patient, String hl7Date) {
        try {
            // HL7 date: YYYYMMDD → FHIR date: YYYY-MM-DD
            String dateStr = hl7Date.substring(0, 8);
            var hl7Fmt  = new SimpleDateFormat(DATE_FORMAT_HL7);
            var fhirFmt = new SimpleDateFormat(DATE_FORMAT_FHIR);
            patient.setBirthDateElement(new DateType(fhirFmt.format(hl7Fmt.parse(dateStr))));
        } catch (ParseException | StringIndexOutOfBoundsException e) {
            log.warn("Could not parse HL7 birthdate: {}", hl7Date);
        }
    }

    private void mapGender(Patient patient, String hl7Gender) {
        // HL7 sex: M/F/U/O → FHIR: male/female/unknown/other
        Enumerations.AdministrativeGender gender = switch (hl7Gender.toUpperCase()) {
            case "M" -> Enumerations.AdministrativeGender.MALE;
            case "F" -> Enumerations.AdministrativeGender.FEMALE;
            case "O" -> Enumerations.AdministrativeGender.OTHER;
            default  -> Enumerations.AdministrativeGender.UNKNOWN;
        };
        patient.setGender(gender);
    }

    private void mapAddress(Patient patient, String pidField) {
        // PID-11 format: Street^Other^City^State^PostalCode^Country
        String[] parts = pidField.split("\\^", -1);
        Address address = new Address();
        address.setUse(Address.AddressUse.HOME);

        if (parts.length > 0 && !parts[0].isBlank()) address.addLine(parts[0]);
        if (parts.length > 1 && !parts[1].isBlank()) address.addLine(parts[1]);
        if (parts.length > 2 && !parts[2].isBlank()) address.setCity(parts[2]);
        if (parts.length > 3 && !parts[3].isBlank()) address.setState(parts[3]);
        if (parts.length > 4 && !parts[4].isBlank()) address.setPostalCode(parts[4]);
        if (parts.length > 5 && !parts[5].isBlank()) address.setCountry(parts[5]);

        patient.addAddress(address);
    }

    private void mapTelecom(Patient patient, String value, ContactPoint.ContactPointUse use) {
        if (value.isBlank()) return;
        ContactPoint cp = new ContactPoint();
        cp.setSystem(ContactPoint.ContactPointSystem.PHONE);
        cp.setValue(value);
        cp.setUse(use);
        patient.addTelecom(cp);
    }

    private String findSegment(String[] segments, String segmentId) {
        return Arrays.stream(segments)
                .filter(s -> s.startsWith(segmentId + "|"))
                .findFirst()
                .orElse(null);
    }
}
