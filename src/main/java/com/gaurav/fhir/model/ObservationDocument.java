package com.gaurav.fhir.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

/**
 * MongoDB document for FHIR R4 Observation resource.
 * Covers: vital signs, lab results, clinical findings.
 *
 * Compound index on patientId + code + effectiveDate covers
 * the most common clinical query pattern.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "observations")
@CompoundIndexes({
    @CompoundIndex(name = "idx_patient_code_date",
                   def = "{'patientId': 1, 'code.code': 1, 'effectiveDateTime': -1}"),
    @CompoundIndex(name = "idx_patient_status",
                   def = "{'patientId': 1, 'status': 1}")
})
public class ObservationDocument {

    @Id
    private String id;

    @Indexed(unique = true)
    private String observationId;

    @Indexed
    private String patientId;        // Reference to PatientDocument.patientId

    private String encounterId;      // Optional encounter reference

    private String status;           // registered | preliminary | final | amended
    private String category;         // vital-signs | laboratory | exam | survey

    private CodeableConceptDoc code; // LOINC code for the observation type
    private QuantityDoc valueQuantity;
    private String valueString;
    private CodeableConceptDoc valueCodeableConcept;
    private Boolean valueBoolean;

    private String effectiveDateTime; // When observation was made
    private String issued;            // When result was available

    private List<ComponentDoc> component; // For composite obs (Blood Pressure)
    private ReferenceRangeDoc referenceRange;
    private String interpretation;   // normal | high | low | critical

    private String fhirResourceJson;
    private String sourceSystem;

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;

    // ── Embedded documents ──────────────────────────────────────

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class CodeableConceptDoc {
        private String system;       // http://loinc.org | http://snomed.info/sct
        private String code;
        private String display;
        private String text;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class QuantityDoc {
        private Double value;
        private String unit;
        private String system;       // http://unitsofmeasure.org
        private String code;         // UCUM code: mmHg, kg, /min
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ComponentDoc {
        private CodeableConceptDoc code;
        private QuantityDoc valueQuantity;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ReferenceRangeDoc {
        private QuantityDoc low;
        private QuantityDoc high;
        private String text;
    }
}
