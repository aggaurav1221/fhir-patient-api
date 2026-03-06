package com.gaurav.fhir.mapper;

import com.gaurav.fhir.model.PatientDocument;
import org.hl7.fhir.r4.model.*;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

import java.util.List;
import java.util.stream.Collectors;

/**
 * MapStruct mapper: FHIR R4 Patient → PatientDocument (MongoDB).
 * MapStruct generates implementation at compile time — zero runtime overhead.
 */
@Mapper(componentModel = "spring")
public interface PatientMapper {

    @Mapping(target = "id",              ignore = true)
    @Mapping(target = "patientId",       source = "id.idPart")
    @Mapping(target = "active",          source = "active")
    @Mapping(target = "gender",          source = "gender", qualifiedByName = "genderToString")
    @Mapping(target = "birthDate",       source = "birthDateElement.valueAsString")
    @Mapping(target = "name",            source = "name",       qualifiedByName = "mapNames")
    @Mapping(target = "telecom",         source = "telecom",    qualifiedByName = "mapTelecoms")
    @Mapping(target = "address",         source = "address",    qualifiedByName = "mapAddresses")
    @Mapping(target = "identifier",      source = "identifier", qualifiedByName = "mapIdentifiers")
    @Mapping(target = "fhirResourceJson", ignore = true)
    @Mapping(target = "sourceSystem",    ignore = true)
    @Mapping(target = "resourceVersion", ignore = true)
    @Mapping(target = "createdAt",       ignore = true)
    @Mapping(target = "updatedAt",       ignore = true)
    @Mapping(target = "nhsId",           ignore = true)
    @Mapping(target = "contact",         ignore = true)
    @Mapping(target = "communication",   ignore = true)
    @Mapping(target = "deceasedDateTime",ignore = true)
    PatientDocument toDocument(Patient patient);

    @Named("genderToString")
    default String genderToString(Enumerations.AdministrativeGender gender) {
        return gender != null ? gender.toCode() : "unknown";
    }

    @Named("mapNames")
    default List<PatientDocument.HumanNameDoc> mapNames(List<HumanName> names) {
        if (names == null) return List.of();
        return names.stream().map(n -> PatientDocument.HumanNameDoc.builder()
                .use(n.getUse() != null ? n.getUse().toCode() : null)
                .family(n.getFamily())
                .given(n.getGiven().stream().map(PrimitiveType::getValue).collect(Collectors.toList()))
                .text(n.getText())
                .build()
        ).collect(Collectors.toList());
    }

    @Named("mapTelecoms")
    default List<PatientDocument.TelecomDoc> mapTelecoms(List<ContactPoint> telecoms) {
        if (telecoms == null) return List.of();
        return telecoms.stream().map(t -> PatientDocument.TelecomDoc.builder()
                .system(t.getSystem() != null ? t.getSystem().toCode() : null)
                .value(t.getValue())
                .use(t.getUse() != null ? t.getUse().toCode() : null)
                .build()
        ).collect(Collectors.toList());
    }

    @Named("mapAddresses")
    default List<PatientDocument.AddressDoc> mapAddresses(List<Address> addresses) {
        if (addresses == null) return List.of();
        return addresses.stream().map(a -> PatientDocument.AddressDoc.builder()
                .use(a.getUse() != null ? a.getUse().toCode() : null)
                .line(a.getLine().stream().map(PrimitiveType::getValue).collect(Collectors.toList()))
                .city(a.getCity())
                .state(a.getState())
                .postalCode(a.getPostalCode())
                .country(a.getCountry())
                .build()
        ).collect(Collectors.toList());
    }

    @Named("mapIdentifiers")
    default List<PatientDocument.IdentifierDoc> mapIdentifiers(List<Identifier> identifiers) {
        if (identifiers == null) return List.of();
        return identifiers.stream().map(i -> PatientDocument.IdentifierDoc.builder()
                .system(i.getSystem())
                .value(i.getValue())
                .build()
        ).collect(Collectors.toList());
    }
}
