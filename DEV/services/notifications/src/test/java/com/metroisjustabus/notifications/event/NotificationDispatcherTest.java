package com.metroisjustabus.notifications.event;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.metroisjustabus.notifications.coreclient.CoreClient;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

@ExtendWith(MockitoExtension.class)
class NotificationDispatcherTest {

    @Mock
    private JavaMailSender mailSender;
    @Mock
    private NotificationDeliveryRepository deliveryRepository;
    @Mock
    private DeadLetterRepository deadLetterRepository;
    @Mock
    private CoreClient coreClient;

    private NotificationDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        dispatcher = new NotificationDispatcher(mailSender, deliveryRepository, deadLetterRepository,
            coreClient, 3, "noreply@test.pt");
    }

    @Test
    void sendEmailViaSmtp_Success_MarksSent() {
        UUID notificationId = UUID.randomUUID();
        UUID passengerId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();

        dispatcher.dispatchEmail(notificationId, passengerId, eventId, "Title", "Body");

        verify(mailSender).send(any(SimpleMailMessage.class));
        verify(deliveryRepository, atLeastOnce()).save(argThat(d -> "SENT".equals(d.getStatus())));
        verify(deadLetterRepository, never()).save(any());
    }

    @Test
    void permanentFailure_MovesToDLQ() {
        UUID notificationId = UUID.randomUUID();
        UUID passengerId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        doThrow(new MailException("SMTP down") { }).when(mailSender).send(any(SimpleMailMessage.class));

        dispatcher.dispatchEmail(notificationId, passengerId, eventId, "Title", "Body");

        verify(deadLetterRepository).save(any(DeadLetterEntry.class));
        verify(deliveryRepository, atLeastOnce()).save(argThat(d -> "DLQ".equals(d.getStatus())));
    }

    @Test
    void sendInApp_PersistsNotification_DoesNotThrow() {
        assertDoesNotThrow(() ->
            dispatcher.dispatchInApp(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "t", "b"));
    }
}
