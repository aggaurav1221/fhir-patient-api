package com.gaurav.fhir.exception;

public class FhirResourceNotFoundException extends RuntimeException {
    public FhirResourceNotFoundException(String resourceType, String id) {
        super(resourceType + " resource not found: " + id);
    }
}
