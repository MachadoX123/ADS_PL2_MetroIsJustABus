package com.metroisjustabus.notifications.subscription;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

/**
 * JPA slice tests for SubscriptionRepository. These validate the @Query JPQL at
 * context startup — the previous COALESCE(..., '0001-01-01'::date) version used
 * PostgreSQL cast syntax that is invalid HQL and crashed the service at boot
 * (only visible with a real EntityManagerFactory, not in mocked unit tests).
 *
 * Traceability: RF-038, RF-039 (duplicate check includes occurrenceDate).
 */
@DataJpaTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:subscriptions;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.flyway.enabled=false",
    "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class SubscriptionRepositoryTest {

    @Autowired
    private SubscriptionRepository subscriptionRepository;

    @Test
    @DisplayName("existsByPassengerAndTargetAndDate matches when both occurrence dates are null")
    void exists_nullDate_matchesNullDate() {
        UUID passengerId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        subscriptionRepository.save(new Subscription(passengerId, TargetType.LINE, targetId, null));

        assertThat(subscriptionRepository.existsByPassengerAndTargetAndDate(
                passengerId, TargetType.LINE, targetId, null)).isTrue();
    }

    @Test
    @DisplayName("existsByPassengerAndTargetAndDate distinguishes different occurrence dates (RF-039)")
    void exists_differentDates_doNotCollide() {
        UUID passengerId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        subscriptionRepository.save(new Subscription(
                passengerId, TargetType.OCCURRENCE, targetId, LocalDate.of(2026, 12, 10)));

        assertThat(subscriptionRepository.existsByPassengerAndTargetAndDate(
                passengerId, TargetType.OCCURRENCE, targetId, LocalDate.of(2026, 12, 10))).isTrue();
        assertThat(subscriptionRepository.existsByPassengerAndTargetAndDate(
                passengerId, TargetType.OCCURRENCE, targetId, LocalDate.of(2026, 12, 11))).isFalse();
        assertThat(subscriptionRepository.existsByPassengerAndTargetAndDate(
                passengerId, TargetType.OCCURRENCE, targetId, null)).isFalse();
    }

    @Test
    @DisplayName("existsByPassengerAndTargetAndDate ignores inactive subscriptions")
    void exists_inactiveSubscription_notMatched() {
        UUID passengerId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        Subscription sub = new Subscription(passengerId, TargetType.LINE, targetId, null);
        sub.setActive(false);
        subscriptionRepository.save(sub);

        assertThat(subscriptionRepository.existsByPassengerAndTargetAndDate(
                passengerId, TargetType.LINE, targetId, null)).isFalse();
    }
}
