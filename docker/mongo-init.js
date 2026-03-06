// ─────────────────────────────────────────────────────────────────────────────
// MongoDB Initialization Script — FHIR Patient Management API
// Creates collections, indexes, and sample data for local development
// ─────────────────────────────────────────────────────────────────────────────

db = db.getSiblingDB('fhirdb');

// ── Patients Collection ───────────────────────────────────────────────────────
db.createCollection('patients');

db.patients.createIndex({ patientId: 1 },           { unique: true, name: 'idx_patientId_unique' });
db.patients.createIndex({ nhsId: 1 },               { sparse: true,  name: 'idx_nhsId' });
db.patients.createIndex({ 'name.family': 1, 'name.given': 1 }, { name: 'idx_name' });
db.patients.createIndex({ active: 1, gender: 1, birthDate: 1 }, { name: 'idx_active_gender_dob' });
db.patients.createIndex({ 'identifier.system': 1, 'identifier.value': 1 }, { name: 'idx_identifier' });
db.patients.createIndex({ createdAt: 1 },           { name: 'idx_createdAt' });

// ── Observations Collection ───────────────────────────────────────────────────
db.createCollection('observations');

db.observations.createIndex({ observationId: 1 }, { unique: true, name: 'idx_observationId_unique' });
db.observations.createIndex(
    { patientId: 1, 'code.code': 1, effectiveDateTime: -1 },
    { name: 'idx_patient_code_date' }
);
db.observations.createIndex({ patientId: 1, status: 1 },   { name: 'idx_patient_status' });
db.observations.createIndex({ patientId: 1, category: 1 }, { name: 'idx_patient_category' });
db.observations.createIndex({ interpretation: 1 },
    { sparse: true, name: 'idx_interpretation' }
);

// ── Sample Patient for Development ───────────────────────────────────────────
db.patients.insertOne({
    patientId:    'sample-patient-gaurav-001',
    nhsId:        'ABHA-1234-5678-9012',
    active:       true,
    gender:       'male',
    birthDate:    '1993-08-12',
    name: [{
        use:    'official',
        family: 'Aggarwal',
        given:  ['Gaurav'],
        text:   'Gaurav Aggarwal'
    }],
    telecom: [{
        system: 'phone',
        value:  '+91-9991945407',
        use:    'mobile'
    }, {
        system: 'email',
        value:  'gaurav.aggarwal0012@gmail.com',
        use:    'home'
    }],
    address: [{
        use:        'home',
        line:       ['858/6 Kabir Nagar'],
        city:       'Ambala City',
        state:      'Haryana',
        postalCode: '134003',
        country:    'IN'
    }],
    identifier: [{
        system: 'https://abdm.gov.in/patients',
        value:  'ABHA-1234-5678-9012',
        type:   'ABHA'
    }],
    sourceSystem:    'MANUAL',
    resourceVersion: NumberLong(1),
    fhirResourceJson: JSON.stringify({
        resourceType: 'Patient',
        id: 'sample-patient-gaurav-001',
        active: true,
        name: [{ use: 'official', family: 'Aggarwal', given: ['Gaurav'] }],
        gender: 'male',
        birthDate: '1993-08-12'
    }),
    createdAt: new Date(),
    updatedAt: new Date()
});

// ── Sample Observation (Heart Rate) ──────────────────────────────────────────
db.observations.insertOne({
    observationId:     'sample-obs-heartrate-001',
    patientId:         'sample-patient-gaurav-001',
    status:            'final',
    category:          'vital-signs',
    code: {
        system:  'http://loinc.org',
        code:    '8867-4',
        display: 'Heart rate',
        text:    'Heart rate'
    },
    valueQuantity: {
        value:  72,
        unit:   'beats/minute',
        system: 'http://unitsofmeasure.org',
        code:   '/min'
    },
    effectiveDateTime: '2024-01-15T10:30:00',
    interpretation:    'normal',
    sourceSystem:      'MANUAL',
    createdAt: new Date(),
    updatedAt: new Date()
});

print('✅ MongoDB initialized: fhirdb collections and indexes created');
print('✅ Sample patient inserted: sample-patient-gaurav-001');
print('✅ Sample observation inserted: Heart rate 72 bpm');
