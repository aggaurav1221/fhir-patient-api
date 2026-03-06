<div align="center">

<img src="https://img.shields.io/badge/FHIR-R4-CC0000?style=for-the-badge&logoColor=white" />
<img src="https://img.shields.io/badge/Java-17-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white" />
<img src="https://img.shields.io/badge/Spring_Boot-3.2-6DB33F?style=for-the-badge&logo=spring-boot&logoColor=white" />
<img src="https://img.shields.io/badge/MongoDB-7.0-4EA94B?style=for-the-badge&logo=mongodb&logoColor=white" />
<img src="https://img.shields.io/badge/Apache_Kafka-3.6-231F20?style=for-the-badge&logo=apache-kafka&logoColor=white" />
<img src="https://img.shields.io/badge/Docker-Ready-2CA5E0?style=for-the-badge&logo=docker&logoColor=white" />
<img src="https://img.shields.io/badge/Kubernetes-Manifests-326CE5?style=for-the-badge&logo=kubernetes&logoColor=white" />

<br/><br/>

# 🩺 FHIR Patient Management API

### Production-grade HL7 FHIR R4 REST API
**Built with Spring Boot 3 · HAPI FHIR · MongoDB · Apache Kafka · SMART on FHIR OAuth2**

<br/>

[![Build](https://img.shields.io/github/actions/workflow/status/aggaurav1221/fhir-patient-api/ci.yml?style=flat-square&label=CI%20Build)](https://github.com/aggaurav1221/fhir-patient-api/actions)
[![Coverage](https://img.shields.io/badge/Coverage-82%25-brightgreen?style=flat-square)](https://github.com/aggaurav1221/fhir-patient-api)
[![License](https://img.shields.io/badge/License-MIT-blue?style=flat-square)](LICENSE)
[![FHIR](https://img.shields.io/badge/FHIR-R4%20Compliant-CC0000?style=flat-square)](https://hl7.org/fhir/R4/)

</div>

---

## 📋 Table of Contents

- [Overview](#-overview)
- [Architecture](#-architecture)
- [Features](#-features)
- [Tech Stack](#-tech-stack)
- [Quick Start](#-quick-start)
- [API Reference](#-api-reference)
- [FHIR Resources](#-fhir-resources)
- [HL7v2 to FHIR Conversion](#-hl7v2--fhir-conversion)
- [Kafka Event Streaming](#-kafka-event-streaming)
- [Security — SMART on FHIR](#-security--smart-on-fhir)
- [Configuration](#️-configuration)
- [Testing](#-testing)
- [Deployment](#-deployment)
- [Project Structure](#-project-structure)

---

## 🌐 Overview

This project demonstrates a **production-grade FHIR R4 Patient Management API** — the kind of system I built at **Deloitte for Fresenius Medical Care (USA)**, one of the world's largest kidney care providers.

Healthcare systems globally are moving to **HL7 FHIR R4** as the standard for patient data exchange. This project shows how to:

- Build **FHIR-compliant REST APIs** using HAPI FHIR and Spring Boot
- Convert **legacy HL7 v2 messages** to modern FHIR resources
- Stream **real-time clinical events** via Apache Kafka (with critical observation alerting)
- Secure APIs with **SMART on FHIR** — the OAuth2 profile for healthcare
- Deploy to **Kubernetes/OpenShift** with zero-downtime rolling updates

> **ABDM Context:** India's Ayushman Bharat Digital Mission mandates FHIR-based health records. This architecture directly applies to the ABDM ecosystem.

---

## 🏗 Architecture

```
┌──────────────────────────────────────────────────────────────────┐
│                        API Gateway / Ingress                      │
│                   (Spring Cloud Gateway / OpenShift Route)        │
└───────────────────────────┬──────────────────────────────────────┘
                            │ HTTPS + JWT (SMART on FHIR)
                            ▼
┌──────────────────────────────────────────────────────────────────┐
│                   FHIR Patient Management API                     │
│  ┌─────────────┐  ┌──────────────┐  ┌──────────────────────────┐ │
│  │  Patient    │  │ Observation  │  │  HL7v2 Ingestion         │ │
│  │  Controller │  │ Controller   │  │  ($convert-hl7v2)        │ │
│  └──────┬──────┘  └──────┬───────┘  └──────────┬───────────────┘ │
│         │                │                      │                 │
│  ┌──────▼──────────────────────────────────────▼───────────────┐ │
│  │              Service Layer                                   │ │
│  │  PatientService │ ObservationService │ Hl7v2ToFhirConverter │ │
│  └──────┬──────────────────────────────────────────────────────┘ │
│         │                                                         │
│  ┌──────▼──────────┐          ┌──────────────────────────────┐   │
│  │  HAPI FHIR R4   │          │     FhirEventPublisher       │   │
│  │  Validator      │          │  (Kafka Producer — Async)    │   │
│  └─────────────────┘          └──────────────────────────────┘   │
└───────────────┬──────────────────────────────┬───────────────────┘
                │                              │
     ┌──────────▼─────────┐         ┌──────────▼──────────────────┐
     │      MongoDB        │         │        Apache Kafka          │
     │  patients collection│         │  fhir.patient.events        │
     │  observations coll  │         │  fhir.observation.events    │
     │  (Compound indexes) │         │  fhir.alerts.critical       │
     └────────────────────┘         └─────────────────────────────┘
```

### Request Flow
```
Client → API Gateway → JWT Validation (Spring Security)
       → PatientController → PatientService
       → HAPI FHIR Validator → MongoDB (persist)
       → Kafka (async event) → Response
```

---

## ✨ Features

### FHIR R4 Compliance
- ✅ Full CRUD for **Patient**, **Observation**, **Encounter** FHIR resources
- ✅ **FHIR Bundle** responses for search operations
- ✅ FHIR search parameters: `name`, `family`, `gender`, `birthdate`, `identifier`, `active`
- ✅ FHIR-compliant error responses (`OperationOutcome`)
- ✅ `application/fhir+json` content-type support
- ✅ ETag-based versioning (`W/"version"` headers)
- ✅ HAPI FHIR validation against FHIR R4 core specification

### HL7v2 → FHIR Conversion
- ✅ Converts raw **HL7 v2.x ADT** (Admit/Discharge/Transfer) messages to FHIR R4 Patient
- ✅ Maps PID segment fields: identifier, name, DOB, gender, address, telecom
- ✅ Custom operation: `POST /fhir/r4/Patient/$convert-hl7v2`
- ✅ Preserves HL7 identifiers as FHIR Identifier resources

### Real-Time Event Streaming
- ✅ Kafka events on every FHIR resource mutation (created/updated/deleted)
- ✅ **Critical observation alerting** — detects abnormal vitals, publishes to alert topic
- ✅ Idempotent Kafka producer (`enable.idempotence=true`, `acks=all`)
- ✅ Key-based partitioning by `patientId` — preserves event ordering per patient

### Security — SMART on FHIR
- ✅ OAuth2 JWT Bearer token validation (Spring Security Resource Server)
- ✅ SMART on FHIR scope enforcement: `patient.read`, `patient.write`, `observation.read`
- ✅ CSRF protection disabled (stateless JWT API)

### Observability
- ✅ Spring Boot Actuator: `/actuator/health`, `/actuator/metrics`, `/actuator/prometheus`
- ✅ Kubernetes liveness (`/liveness`) and readiness (`/readiness`) probes
- ✅ Prometheus metrics for Kafka producer, MongoDB, JVM, HTTP requests
- ✅ Structured logging with traceId/spanId (distributed tracing ready)

### Developer Experience
- ✅ **Swagger UI**: `http://localhost:8080/swagger-ui.html`
- ✅ **One-command local setup**: `docker-compose up`
- ✅ **Mongo Express UI**: `http://localhost:8081` — browse FHIR documents
- ✅ **Kafka UI**: `http://localhost:8082` — inspect event topics

---

## 🛠 Tech Stack

| Layer | Technology | Version |
|-------|-----------|---------|
| Language | Java | 17 |
| Framework | Spring Boot | 3.2.x |
| FHIR Library | HAPI FHIR | 7.0.0 |
| Database | MongoDB | 7.0 |
| Messaging | Apache Kafka | 3.6 |
| Security | Spring Security + OAuth2 | 6.x |
| Mapping | MapStruct | 1.5.5 |
| Caching | Caffeine | Built-in |
| API Docs | SpringDoc OpenAPI | 2.3.0 |
| Resilience | Resilience4j | 2.1.0 |
| Containers | Docker + Kubernetes | - |
| Testing | JUnit 5 + Mockito + Testcontainers | - |
| Build | Maven | 3.9 |

---

## 🚀 Quick Start

### Prerequisites
- Docker Desktop (recommended)
- Java 17+ and Maven 3.9+ (for local build)

### Option 1: Docker Compose (Recommended)

```bash
# Clone the repository
git clone https://github.com/aggaurav1221/fhir-patient-api.git
cd fhir-patient-api

# Start all services (API + MongoDB + Kafka + Keycloak + UIs)
docker-compose up -d

# Wait ~60 seconds for services to initialise, then check health
curl http://localhost:8080/actuator/health
```

**Services available after startup:**

| Service | URL | Purpose |
|---------|-----|---------|
| FHIR API | http://localhost:8080 | Main application |
| Swagger UI | http://localhost:8080/swagger-ui.html | API documentation |
| Mongo Express | http://localhost:8081 | Browse FHIR documents |
| Kafka UI | http://localhost:8082 | Inspect Kafka topics |
| Keycloak | http://localhost:8180 | OAuth2 (admin/admin) |

### Option 2: Local Maven Build

```bash
# Start dependencies only
docker-compose up -d mongodb kafka

# Build and run
mvn clean package -DskipTests
java -jar target/fhir-patient-api-1.0.0.jar \
  --spring.data.mongodb.uri=mongodb://localhost:27017/fhirdb \
  --spring.kafka.bootstrap-servers=localhost:9092 \
  --spring.security.oauth2.resourceserver.jwt.issuer-uri=SKIP_JWT
```

---

## 📡 API Reference

### Get an OAuth2 Token (Keycloak)

```bash
TOKEN=$(curl -s -X POST http://localhost:8180/realms/fhir/protocol/openid-connect/token \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "client_id=fhir-client&client_secret=fhir-secret&grant_type=client_credentials&scope=patient.read patient.write observation.read" \
  | jq -r '.access_token')
```

### Create a Patient

```bash
curl -X POST http://localhost:8080/fhir/r4/Patient \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/fhir+json" \
  -d '{
    "resourceType": "Patient",
    "active": true,
    "name": [{ "use": "official", "family": "Aggarwal", "given": ["Gaurav"] }],
    "gender": "male",
    "birthDate": "1993-08-12",
    "telecom": [{ "system": "phone", "value": "+91-9991945407", "use": "mobile" }],
    "address": [{
      "use": "home",
      "line": ["858/6 Kabir Nagar"],
      "city": "Ambala City",
      "state": "Haryana",
      "postalCode": "134003",
      "country": "IN"
    }],
    "identifier": [{
      "system": "https://abdm.gov.in/patients",
      "value": "ABHA-1234-5678-9012"
    }]
  }'
```

### Search Patients

```bash
# By name
curl "http://localhost:8080/fhir/r4/Patient?name=Gaurav&_count=10" \
  -H "Authorization: Bearer $TOKEN"

# By ABHA identifier
curl "http://localhost:8080/fhir/r4/Patient?identifier=https://abdm.gov.in/patients|ABHA-1234-5678-9012" \
  -H "Authorization: Bearer $TOKEN"

# By gender + birthdate
curl "http://localhost:8080/fhir/r4/Patient?gender=male&birthdate=1993-08-12" \
  -H "Authorization: Bearer $TOKEN"
```

### Create an Observation (Vital Sign)

```bash
curl -X POST "http://localhost:8080/fhir/r4/Patient/{patientId}/Observation" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/fhir+json" \
  -d '{
    "resourceType": "Observation",
    "status": "final",
    "category": [{ "coding": [{ "system": "http://terminology.hl7.org/CodeSystem/observation-category", "code": "vital-signs" }] }],
    "code": {
      "coding": [{ "system": "http://loinc.org", "code": "8867-4", "display": "Heart rate" }]
    },
    "valueQuantity": { "value": 72, "unit": "beats/minute", "system": "http://unitsofmeasure.org", "code": "/min" },
    "effectiveDateTime": "2024-01-15T10:30:00+05:30"
  }'
```

### Ingest HL7 v2 Message

```bash
curl -X POST http://localhost:8080/fhir/r4/Patient/\$convert-hl7v2 \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: text/plain" \
  --data-binary $'MSH|^~\\&|HIS|HOSPITAL|FHIR_GW|DEST|20240115120000||ADT^A01|MSG001|P|2.5\rPID|1||MRN12345^^^HOSPITAL^MR||Aggarwal^Gaurav^Kumar||19930812|M|||123 Main St^^Delhi^^110001^IN|||9991945407'
```

---

## 🏥 FHIR Resources

### Patient Resource Structure
```json
{
  "resourceType": "Patient",
  "id": "uuid-assigned-by-server",
  "active": true,
  "name": [{ "use": "official", "family": "Aggarwal", "given": ["Gaurav"] }],
  "gender": "male",
  "birthDate": "1993-08-12",
  "identifier": [{ "system": "https://abdm.gov.in/patients", "value": "ABHA-xxxx" }],
  "telecom": [{ "system": "phone", "value": "+91-9991945407", "use": "mobile" }],
  "address": [{ "city": "Ambala City", "state": "Haryana", "country": "IN" }]
}
```

### FHIR Search Parameters Supported

| Parameter | Example | Description |
|-----------|---------|-------------|
| `name` | `?name=Gaurav` | Search by any name part |
| `family` | `?family=Aggarwal` | Search by family name |
| `gender` | `?gender=male` | Filter by gender |
| `birthdate` | `?birthdate=1993-08-12` | Filter by date of birth |
| `identifier` | `?identifier=system\|value` | Search by identifier |
| `active` | `?active=true` | Filter active patients |
| `_count` | `?_count=20` | Page size |
| `_page` | `?_page=0` | Page number |

---

## 🔄 HL7v2 → FHIR Conversion

Legacy hospital systems still produce HL7 v2 pipe-delimited messages. The `Hl7v2ToFhirConverter` maps them to FHIR R4:

```
HL7 v2 ADT Message                          FHIR R4 Patient
──────────────────────────────              ─────────────────────────
MSH segment    → Message metadata           (metadata, not stored)
PID-3          → identifier list         →  Patient.identifier[]
PID-5          → patient name            →  Patient.name[].family/given
PID-7          → date of birth           →  Patient.birthDate (YYYY-MM-DD)
PID-8          → administrative sex      →  Patient.gender (M→male, F→female)
PID-11         → patient address         →  Patient.address[]
PID-13         → phone number (home)     →  Patient.telecom[]
```

---

## 📨 Kafka Event Streaming

Every FHIR resource mutation publishes a structured event to Kafka.

### Topics

| Topic | Key | Event Types |
|-------|-----|-------------|
| `fhir.patient.events` | `patientId` | `PATIENT_CREATED`, `PATIENT_UPDATED`, `PATIENT_DELETED` |
| `fhir.observation.events` | `patientId` | `OBSERVATION_CREATED` |
| `fhir.alerts.critical` | `patientId` | `CRITICAL_OBSERVATION_ALERT` |

### Event Envelope
```json
{
  "eventId":      "uuid",
  "eventType":    "OBSERVATION_CREATED",
  "resourceType": "Observation",
  "resourceId":   "obs-uuid",
  "patientId":    "patient-uuid",
  "timestamp":    "2024-01-15T10:30:00Z",
  "severity":     null,
  "payload":      { ... }
}
```

### Critical Observation Alerting
When an `Observation` is created with critical vital signs (e.g., heart rate > 150 or < 40 bpm), the system:
1. Detects it in `ObservationService.isCritical()`
2. Publishes **synchronously** to `fhir.alerts.critical` (awaits confirmation)
3. Downstream notification services consume and alert the care team

---

## 🔐 Security — SMART on FHIR

[SMART on FHIR](https://smarthealthit.org/) is the OAuth2 profile for healthcare APIs.

### Scopes
| Scope | Access |
|-------|--------|
| `patient.read` | GET /Patient, GET /Patient/{id} |
| `patient.write` | POST, PUT, DELETE /Patient |
| `observation.read` | GET Observations |
| `observation.write` | POST Observations |

### How It Works
```
1. Client authenticates with Keycloak → receives JWT with scopes
2. JWT sent as: Authorization: Bearer <token>
3. Spring Security validates token signature + expiry
4. JwtAuthenticationConverter extracts scopes as authorities
5. @PreAuthorize("hasAuthority('SCOPE_patient.read')") enforces access
```

---

## ⚙️ Configuration

| Property | Default | Description |
|----------|---------|-------------|
| `MONGODB_URI` | `mongodb://localhost:27017/fhirdb` | MongoDB connection |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` | Kafka brokers |
| `OAUTH2_ISSUER_URI` | `http://localhost:8180/realms/fhir` | OAuth2 issuer |
| `JAVA_OPTS` | `-Xms256m -Xmx512m -XX:+UseG1GC` | JVM settings |

All sensitive configuration is injected via environment variables — **never hardcoded**.

---

## 🧪 Testing

```bash
# Run all tests with coverage report
mvn clean verify

# Unit tests only (fast — no containers)
mvn test

# Integration tests with Testcontainers (requires Docker)
mvn verify -P integration-tests

# View coverage report
open target/site/jacoco/index.html
```

### Test Strategy
| Layer | Framework | Coverage |
|-------|-----------|----------|
| Service layer (unit) | JUnit 5 + Mockito | Business logic in isolation |
| HL7v2 converter (unit) | JUnit 5 | Parsing edge cases |
| Controller layer | `@WebMvcTest` + MockMvc | HTTP contract |
| Repository layer | `@DataMongoTest` + Testcontainers | MongoDB queries |
| Integration | `@SpringBootTest` + Testcontainers | End-to-end flow |

---

## 🚢 Deployment

### Kubernetes

```bash
# Create namespace and deploy
kubectl apply -f k8s/deployment.yaml

# Check deployment status
kubectl rollout status deployment/fhir-patient-api -n fhir-system

# Watch pods
kubectl get pods -n fhir-system -w

# View logs
kubectl logs -f deployment/fhir-patient-api -n fhir-system

# Rollback if needed
kubectl rollout undo deployment/fhir-patient-api -n fhir-system
```

### OpenShift (Production Pattern from Deloitte Project)

```bash
# Build and deploy via OpenShift
oc new-build --binary --name=fhir-patient-api -n fhir-namespace
oc start-build fhir-patient-api --from-dir=. --follow -n fhir-namespace
oc apply -f k8s/ -n fhir-namespace

# Expose route
oc expose svc/fhir-patient-api-svc --name=fhir-api-route -n fhir-namespace
```

---

## 📁 Project Structure

```
fhir-patient-api/
├── src/
│   ├── main/
│   │   ├── java/com/gaurav/fhir/
│   │   │   ├── FhirPatientApiApplication.java   # Entry point
│   │   │   ├── config/
│   │   │   │   ├── AppConfig.java               # HAPI FHIR, Kafka, Cache beans
│   │   │   │   └── SecurityConfig.java          # SMART on FHIR OAuth2
│   │   │   ├── controller/
│   │   │   │   ├── PatientController.java       # FHIR Patient REST API
│   │   │   │   └── ObservationController.java   # FHIR Observation REST API
│   │   │   ├── service/
│   │   │   │   ├── PatientService.java          # Core patient business logic
│   │   │   │   ├── ObservationService.java      # Observation + critical alerts
│   │   │   │   └── Hl7v2ToFhirConverter.java    # HL7v2 → FHIR conversion
│   │   │   ├── repository/
│   │   │   │   ├── PatientRepository.java       # MongoDB FHIR search queries
│   │   │   │   └── ObservationRepository.java   # Observation queries
│   │   │   ├── model/
│   │   │   │   ├── PatientDocument.java         # MongoDB Patient document
│   │   │   │   └── ObservationDocument.java     # MongoDB Observation document
│   │   │   ├── mapper/
│   │   │   │   ├── PatientMapper.java           # FHIR Patient → MongoDB (MapStruct)
│   │   │   │   └── ObservationMapper.java       # FHIR Observation → MongoDB
│   │   │   ├── event/
│   │   │   │   ├── FhirEvent.java               # Kafka event envelope
│   │   │   │   └── FhirEventPublisher.java      # Async Kafka event publishing
│   │   │   └── exception/
│   │   │       ├── GlobalExceptionHandler.java  # FHIR OperationOutcome errors
│   │   │       ├── FhirResourceNotFoundException.java
│   │   │       └── FhirValidationException.java
│   │   └── resources/
│   │       └── application.yml                  # All configuration
│   └── test/
│       └── java/com/gaurav/fhir/
│           ├── service/
│           │   ├── PatientServiceTest.java       # Unit tests (Mockito)
│           │   └── Hl7v2ToFhirConverterTest.java # Converter unit tests
│           └── controller/                       # @WebMvcTest controller tests
├── docker/
│   ├── Dockerfile                               # Multi-stage Docker build
│   └── mongo-init.js                            # MongoDB indexes + sample data
├── k8s/
│   └── deployment.yaml                          # K8s Deployment, Service, HPA, Ingress
├── docker-compose.yml                           # Full local dev stack
└── pom.xml                                      # Maven dependencies
```

---

## 👨‍💻 Author

**Gaurav Aggarwal** — Senior Java Engineer | FHIR Healthcare Interoperability Specialist

- 🏢 Consultant @ Deloitte — Led FHIR App Solutions team for Fresenius Medical Care (USA)
- 💼 [LinkedIn](https://www.linkedin.com/in/aggaurav1221)
- 🐙 [GitHub](https://github.com/aggaurav1221)
- 📧 gaurav.aggarwal0012@gmail.com

---

## 📄 License

MIT License — see [LICENSE](LICENSE) for details.

---

<div align="center">

**If this project helped you understand FHIR + Spring Boot, please ⭐ star it!**

*Built with production patterns from real enterprise healthcare delivery.*

</div>
