package com.metroisjustabus.core.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for Stop domain entity.
 * 
 * Traceability:
 * - RF-002: Stop entity supports network consultation
 * - RF-002: Stop tracks serving lines
 * - TASK-NET-08: Verifiable completion condition
 */
class StopTest {

    @Test
    @DisplayName("Stop entity initializes with default values (RF-002)")
    void stop_initializesWithDefaultValues() {
        Stop stop = new Stop();
        
        assertThat(stop.getId()).isNull();
        assertThat(stop.getName()).isNull();
        assertThat(stop.getLatitude()).isEqualTo(0.0);
        assertThat(stop.getLongitude()).isEqualTo(0.0);
        assertThat(stop.getDescription()).isNull();
        assertThat(stop.getLineStops()).isNotNull().isEmpty();
    }

    @Test
    @DisplayName("Stop entity constructor sets all fields correctly (RF-002)")
    void stop_constructorSetsAllFields() {
        String name = "Central Station";
        double latitude = 40.7128;
        double longitude = -74.0060;
        String description = "Main city station";
        
        Stop stop = new Stop(name, latitude, longitude, description);
        
        assertThat(stop.getName()).isEqualTo(name);
        assertThat(stop.getLatitude()).isEqualTo(latitude);
        assertThat(stop.getLongitude()).isEqualTo(longitude);
        assertThat(stop.getDescription()).isEqualTo(description);
        assertThat(stop.getCreatedAt()).isNotNull();
        assertThat(stop.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("Stop entity setters update fields correctly (RF-002)")
    void stop_settersUpdateFields() {
        Stop stop = new Stop();
        UUID id = UUID.randomUUID();
        String name = "Updated Stop";
        double latitude = 41.0;
        double longitude = -73.0;
        String description = "Updated Description";
        Instant now = Instant.now();
        
        stop.setId(id);
        stop.setName(name);
        stop.setLatitude(latitude);
        stop.setLongitude(longitude);
        stop.setDescription(description);
        stop.setCreatedAt(now);
        stop.setUpdatedAt(now);
        
        assertThat(stop.getId()).isEqualTo(id);
        assertThat(stop.getName()).isEqualTo(name);
        assertThat(stop.getLatitude()).isEqualTo(latitude);
        assertThat(stop.getLongitude()).isEqualTo(longitude);
        assertThat(stop.getDescription()).isEqualTo(description);
        assertThat(stop.getCreatedAt()).isEqualTo(now);
        assertThat(stop.getUpdatedAt()).isEqualTo(now);
    }

    @Test
    @DisplayName("Stop entity pre-persist sets timestamps (RF-002)")
    void stop_prePersistSetsTimestamps() {
        Stop stop = new Stop("Test", 0.0, 0.0, "Test");
        // Simulate pre-persist
        stop.onCreate();
        
        assertThat(stop.getCreatedAt()).isNotNull();
        assertThat(stop.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("Stop entity pre-update updates timestamp (RF-002)")
    void stop_preUpdateUpdatesTimestamp() {
        Stop stop = new Stop("Test", 0.0, 0.0, "Test");
        Instant original = Instant.now();
        stop.setCreatedAt(original);
        stop.setUpdatedAt(original);
        
        // Simulate delay
        try { Thread.sleep(10); } catch (InterruptedException e) {}
        
        // Simulate pre-update
        stop.onUpdate();
        
        assertThat(stop.getCreatedAt()).isEqualTo(original);
        assertThat(stop.getUpdatedAt()).isAfter(original);
    }

    @Test
    @DisplayName("Stop entity adds and removes line stops correctly (RF-002)")
    void stop_addsAndRemovesLineStops() {
        Stop stop = new Stop("Test", 0.0, 0.0, "Test");
        Line line = new Line("Test", "Test");
        LineStop lineStop = new LineStop(line, stop, 1);
        
        assertThat(stop.getLineStops()).isEmpty();
        
        stop.addLineStop(lineStop);
        assertThat(stop.getLineStops()).hasSize(1);
        
        stop.removeLineStop(lineStop);
        assertThat(stop.getLineStops()).isEmpty();
    }

    @Test
    @DisplayName("Stop entity equals and hashCode work correctly (RF-002)")
    void stop_equalsAndHashCodeWork() {
        UUID id1 = UUID.randomUUID();
        UUID id2 = UUID.randomUUID();
        
        Stop stop1 = new Stop();
        stop1.setId(id1);
        
        Stop stop2 = new Stop();
        stop2.setId(id1);
        
        Stop stop3 = new Stop();
        stop3.setId(id2);
        
        assertThat(stop1).isEqualTo(stop2);
        assertThat(stop1.hashCode()).isEqualTo(stop2.hashCode());
        assertThat(stop1).isNotEqualTo(stop3);
    }
}
