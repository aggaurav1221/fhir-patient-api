package com.gaurav.fhir.mapper;

import com.gaurav.fhir.model.ObservationDocument;
import org.hl7.fhir.r4.model.*;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

import java.util.List;
import java.util.stream.Collectors;

@Mapper(componentModel = "spring")
public interface ObservationMapper {

    @Mapping(target = "id",             ignore = true)
    @Mapping(target = "observationId",  source = "id.idPart")
    @Mapping(target = "patientId",      ignore = true)
    @Mapping(target = "encounterId",    ignore = true)
    @Mapping(target = "status",         source = "status", qualifiedByName = "statusToString")
    @Mapping(target = "code",           source = "code",   qualifiedByName = "mapCode")
    @Mapping(target = "effectiveDateTime", source = "effectiveDateTimeType.valueAsString")
    @Mapping(target = "valueQuantity",  source = "valueQuantity", qualifiedByName = "mapQuantity")
    @Mapping(target = "valueString",    source = "valueStringType.value")
    @Mapping(target = "fhirResourceJson", ignore = true)
    @Mapping(target = "sourceSystem",   ignore = true)
    @Mapping(target = "component",      source = "component", qualifiedByName = "mapComponents")
    @Mapping(target = "interpretation", ignore = true)
    @Mapping(target = "referenceRange", ignore = true)
    @Mapping(target = "category",       ignore = true)
    @Mapping(target = "valueBoolean",   ignore = true)
    @Mapping(target = "valueCodeableConcept", ignore = true)
    @Mapping(target = "issued",         ignore = true)
    @Mapping(target = "createdAt",      ignore = true)
    @Mapping(target = "updatedAt",      ignore = true)
    ObservationDocument toDocument(Observation observation);

    @Named("statusToString")
    default String statusToString(Observation.ObservationStatus status) {
        return status != null ? status.toCode() : null;
    }

    @Named("mapCode")
    default ObservationDocument.CodeableConceptDoc mapCode(CodeableConcept cc) {
        if (cc == null || cc.getCoding().isEmpty()) return null;
        Coding coding = cc.getCodingFirstRep();
        return ObservationDocument.CodeableConceptDoc.builder()
                .system(coding.getSystem())
                .code(coding.getCode())
                .display(coding.getDisplay())
                .text(cc.getText())
                .build();
    }

    @Named("mapQuantity")
    default ObservationDocument.QuantityDoc mapQuantity(Quantity q) {
        if (q == null) return null;
        return ObservationDocument.QuantityDoc.builder()
                .value(q.getValue() != null ? q.getValue().doubleValue() : null)
                .unit(q.getUnit())
                .system(q.getSystem())
                .code(q.getCode())
                .build();
    }

    @Named("mapComponents")
    default List<ObservationDocument.ComponentDoc> mapComponents(
            List<Observation.ObservationComponentComponent> components) {
        if (components == null) return List.of();
        return components.stream().map(c -> {
            ObservationDocument.ComponentDoc doc = new ObservationDocument.ComponentDoc();
            if (c.getCode() != null && !c.getCode().getCoding().isEmpty()) {
                Coding coding = c.getCode().getCodingFirstRep();
                doc.setCode(ObservationDocument.CodeableConceptDoc.builder()
                        .system(coding.getSystem()).code(coding.getCode())
                        .display(coding.getDisplay()).build());
            }
            if (c.getValueQuantity() != null) {
                doc.setValueQuantity(mapQuantity(c.getValueQuantity()));
            }
            return doc;
        }).collect(Collectors.toList());
    }
}
