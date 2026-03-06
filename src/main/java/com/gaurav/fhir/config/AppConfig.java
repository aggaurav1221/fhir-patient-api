package com.gaurav.fhir.config;

import ca.uhn.fhir.context.FhirContext;
import ca.uhn.fhir.validation.FhirValidator;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Application configuration beans:
 * - HAPI FHIR R4 context and validator
 * - Apache Kafka producer (idempotent, acks=all)
 * - Caffeine local cache for hot patient lookups
 */
@Configuration
public class AppConfig {

    @Value("${spring.kafka.bootstrap-servers:localhost:9092}")
    private String bootstrapServers;

    // ── HAPI FHIR ─────────────────────────────────────────────────

    /**
     * Singleton FHIR R4 context — expensive to create, must be shared.
     * FhirContext is thread-safe.
     */
    @Bean
    public FhirContext fhirContext() {
        FhirContext ctx = FhirContext.forR4();
        // Performance: set default encoding to JSON
        ctx.setDefaultEncoding(ca.uhn.fhir.rest.api.EncodingEnum.JSON);
        return ctx;
    }

    /**
     * HAPI FHIR R4 Validator.
     * Validates resources against FHIR R4 core specification.
     * In production: add US Core profile validators for CMS compliance.
     */
    @Bean
    public FhirValidator fhirValidator(FhirContext fhirContext) {
        FhirValidator validator = fhirContext.newValidator();
        // Add schema/schematron validators
        validator.registerValidatorModule(
            new ca.uhn.fhir.validation.SchemaBaseValidator(fhirContext));
        return validator;
    }

    // ── Kafka Producer ────────────────────────────────────────────

    /**
     * Kafka producer factory with:
     * - enable.idempotence=true → exactly-once producer guarantees
     * - acks=all → wait for all replicas to acknowledge
     * - retries=3 → retry on transient failures
     * - compression=lz4 → best latency-compression trade-off for events
     */
    @Bean
    public ProducerFactory<String, String> producerFactory() {
        Map<String, Object> config = new HashMap<>();
        config.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,      bootstrapServers);
        config.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG,   StringSerializer.class);
        config.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        config.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG,     true);
        config.put(ProducerConfig.ACKS_CONFIG,                   "all");
        config.put(ProducerConfig.RETRIES_CONFIG,                3);
        config.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION, 1);
        config.put(ProducerConfig.COMPRESSION_TYPE_CONFIG,       "lz4");
        config.put(ProducerConfig.BATCH_SIZE_CONFIG,             16384);   // 16KB
        config.put(ProducerConfig.LINGER_MS_CONFIG,              5);       // 5ms batching window
        return new DefaultKafkaProducerFactory<>(config);
    }

    @Bean
    public KafkaTemplate<String, String> kafkaTemplate(ProducerFactory<String, String> pf) {
        return new KafkaTemplate<>(pf);
    }

    // ── Cache (Caffeine) ──────────────────────────────────────────

    /**
     * Local Caffeine cache for patient lookups.
     * - patients: 5-minute TTL, max 10,000 entries
     * - fhir-patients: 5-minute TTL for serialized FHIR resources
     *
     * In production with multiple pods: replace with Redis for shared cache.
     */
    @Bean
    public CacheManager cacheManager() {
        CaffeineCacheManager manager = new CaffeineCacheManager("patients", "fhir-patients");
        manager.setCaffeine(Caffeine.newBuilder()
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .maximumSize(10_000)
                .recordStats());
        return manager;
    }
}
