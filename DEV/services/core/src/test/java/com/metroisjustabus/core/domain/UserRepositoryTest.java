package com.metroisjustabus.core.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Repository slice test for User domain entity and UserRepository.
 *
 * Traceability:
 * - REQ-ACC-01: User persistence with UUID and audit timestamps.
 * - REQ-ACC-02: Case-insensitive email uniqueness check and retrieval.
 * - REQ-ACC-06: Default role assignment ("passenger").
 * - TASK-ACC-02: Verifiable completion condition in tasks.md.
 */
@DataJpaTest
@ActiveProfiles("test")
class UserRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private UserRepository userRepository;

    @Test
    @DisplayName("Persisting a user entity generates UUID and sets timestamps (REQ-ACC-01)")
    void persistUser_generatesUuidAndTimestamps() {
        User user = new User("carlos.mendes@example.com", "$2a$12$hashedpassword", "Carlos Mendes", "passenger");

        User savedUser = userRepository.save(user);
        entityManager.flush();

        assertThat(savedUser.getId()).isNotNull();
        assertThat(savedUser.getCreatedAt()).isNotNull();
        assertThat(savedUser.getUpdatedAt()).isNotNull();
        assertThat(savedUser.getRole()).isEqualTo("passenger");
        assertThat(savedUser.getTokenVersion()).isEqualTo(1);
    }

    @Test
    @DisplayName("Incrementing token_version persists updated version (RF-058, AS-31)")
    void persistUser_incrementTokenVersion_persistsUpdatedVersion() {
        User user = new User("diogo.valente@example.com", "$2a$12$hashedpassword", "Diogo Valente", "passenger");
        User savedUser = userRepository.save(user);
        entityManager.flush();
        entityManager.clear();

        User retrieved = userRepository.findById(savedUser.getId()).orElseThrow();
        assertThat(retrieved.getTokenVersion()).isEqualTo(1);

        retrieved.setTokenVersion(retrieved.getTokenVersion() + 1);
        userRepository.save(retrieved);
        entityManager.flush();
        entityManager.clear();

        User updated = userRepository.findById(savedUser.getId()).orElseThrow();
        assertThat(updated.getTokenVersion()).isEqualTo(2);
    }

    @Test
    @DisplayName("findByEmailIgnoreCase successfully matches regardless of casing (REQ-ACC-02)")
    void findByEmailIgnoreCase_matchesRegardlessOfCasing() {
        User user = new User("Ana.Costa@Example.COM", "$2a$12$hashedpassword", "Ana Costa", "passenger");
        userRepository.save(user);
        entityManager.flush();

        Optional<User> foundLower = userRepository.findByEmailIgnoreCase("ana.costa@example.com");
        Optional<User> foundUpper = userRepository.findByEmailIgnoreCase("ANA.COSTA@EXAMPLE.COM");
        Optional<User> foundMixed = userRepository.findByEmailIgnoreCase("Ana.Costa@example.com");

        assertThat(foundLower).isPresent();
        assertThat(foundUpper).isPresent();
        assertThat(foundMixed).isPresent();
        assertThat(foundLower.get().getId()).isEqualTo(user.getId());
    }

    @Test
    @DisplayName("existsByEmailIgnoreCase returns true for existing email and false otherwise (REQ-ACC-02)")
    void existsByEmailIgnoreCase_verifiesEmailPresence() {
        User user = new User("bruno.silva@example.com", "$2a$12$hashedpassword", "Bruno Silva", "passenger");
        userRepository.save(user);
        entityManager.flush();

        assertThat(userRepository.existsByEmailIgnoreCase("BRUNO.SILVA@EXAMPLE.COM")).isTrue();
        assertThat(userRepository.existsByEmailIgnoreCase("bruno.silva@example.com")).isTrue();
        assertThat(userRepository.existsByEmailIgnoreCase("nonexistent@example.com")).isFalse();
    }
}
