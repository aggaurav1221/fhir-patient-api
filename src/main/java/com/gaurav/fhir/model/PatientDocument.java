package com.gaurav.fhir.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

/**
 * MongoDB document representing a FHIR R4 Patient resource.
 *
 * Indexed on: patientId (unique), nhsId, active+gender+birthDate (compound)
 * for the most common FHIR search parameter combinations.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "patients")
@CompoundIndexes({
    @CompoundIndex(name = "idx_active_gender_dob",
                   def = "{'active': 1, 'gender': 1, 'birthDate': 1}"),
    @CompoundIndex(name = "idx_family_given",
                   def = "{'name.family': 1, 'name.given': 1}")
})
public class PatientDocument {

    @Id
    private String id;

    /** FHIR logical ID — unique per system */
    @Indexed(unique = true)
    private String patientId;

    /** National Health ID (India ABDM / US MRN) */
    @Indexed
    private String nhsId;

    private boolean active;
    private String gender;           // male | female | other | unknown
    private String birthDate;        // FHIR date format: YYYY-MM-DD
    private String deceasedDateTime;

    private List<HumanNameDoc>    name;
    private List<TelecomDoc>      telecom;
    private List<AddressDoc>      address;
    private List<IdentifierDoc>   identifier;
    private List<ContactDoc>      contact;
    private CommunicationDoc      communication;

    /** Raw FHIR R4 JSON — enables full FHIR API compliance */
    private String fhirResourceJson;

    /** Source system that created this patient record */
    private String sourceSystem;     // EHR | HL7V2 | MANUAL | ABDM

    /** FHIR resource version for optimistic locking */
    @Version
    private Long resourceVersion;

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;

    // ── Embedded documents ───────────────────────────────────────

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class HumanNameDoc {
        private String use;          // official | nickname | maiden
        private String family;
        private List<String> given;
        private String text;         // full display name
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class TelecomDoc {
        private String system;       // phone | email | fax
        private String value;
        private String use;          // home | work | mobile
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class AddressDoc {
        private String use;          // home | work | billing
        private String type;         // postal | physical | both
        private List<String> line;
        private String city;
        private String state;
        private String postalCode;
        private String country;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class IdentifierDoc {
        private String system;       // http://hl7.org/fhir/sid/us-npi etc.
        private String value;
        private String type;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ContactDoc {
        private String relationship;
        private HumanNameDoc name;
        private TelecomDoc telecom;
        private String gender;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class CommunicationDoc {
        private String language;     // BCP 47: en | hi | ta
        private boolean preferred;
    }
}
