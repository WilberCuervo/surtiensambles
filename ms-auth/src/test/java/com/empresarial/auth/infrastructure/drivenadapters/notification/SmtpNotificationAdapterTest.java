package com.empresarial.auth.infrastructure.drivenadapters.notification;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import reactor.test.StepVerifier;

class SmtpNotificationAdapterTest {
    @Test void sendsOtpThroughSmtpAndUsesTemplate() {
        JavaMailSender sender=mock(JavaMailSender.class);
        SmtpNotificationAdapter adapter=new SmtpNotificationAdapter(sender,"auth@example.test","",true,Duration.ofSeconds(1));
        StepVerifier.create(adapter.sendOtp("recipient@example.test","123456")).verifyComplete();
        var message=org.mockito.ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(sender).send(message.capture());
        assertEquals("auth@example.test",message.getValue().getFrom());
        assertTrue(message.getValue().getText().contains("123456"));
    }

    @Test void disabledMailFailsClosedWithoutCallingProvider() {
        JavaMailSender sender=mock(JavaMailSender.class);
        SmtpNotificationAdapter adapter=new SmtpNotificationAdapter(sender,"auth@example.test","",false,Duration.ofMillis(20));
        StepVerifier.create(adapter.sendOtp("recipient@example.test","654321"))
                .expectError(NotificationDeliveryException.class).verify();
        verifyNoInteractions(sender);
    }

    @Test void providerFailureIsNormalizedAndDoesNotExposeItsMessage() {
        JavaMailSender sender=mock(JavaMailSender.class);
        doThrow(new MailSendException("secret=do-not-leak token=do-not-leak")).when(sender).send(any(SimpleMailMessage.class));
        SmtpNotificationAdapter adapter=new SmtpNotificationAdapter(sender,"auth@example.test","",true,Duration.ofSeconds(1));
        StepVerifier.create(adapter.sendEmailVerification("recipient@example.test","sensitive-verification-token"))
                .expectErrorSatisfies(error -> {
                    assertInstanceOf(NotificationDeliveryException.class,error);
                    assertFalse(error.getMessage().contains("secret"));
                    assertFalse(error.getMessage().contains("sensitive-verification-token"));
                }).verify();
    }

    @Test void slowProviderTimesOutAndErrorIsNormalized() {
        JavaMailSender sender=mock(JavaMailSender.class);
        var release = new java.util.concurrent.CountDownLatch(1);
        doAnswer(invocation -> {
            try { release.await(5, java.util.concurrent.TimeUnit.SECONDS); }
            catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
            return null;
        }).when(sender).send(any(SimpleMailMessage.class));
        SmtpNotificationAdapter adapter=new SmtpNotificationAdapter(sender,"auth@example.test","",true,Duration.ofMillis(10));
        try {
            StepVerifier.create(adapter.sendOtp("recipient@example.test","999999"))
                    .expectError(NotificationDeliveryException.class).verify(Duration.ofSeconds(5));
        } finally { release.countDown(); }
    }

    @Test void providerIsLazyAndRunsOutsideTheNonBlockingEventLoop() {
        JavaMailSender sender=mock(JavaMailSender.class);
        var blockingWorker = new java.util.concurrent.atomic.AtomicBoolean();
        doAnswer(invocation -> {
            blockingWorker.set(!reactor.core.scheduler.Schedulers.isInNonBlockingThread());
            return null;
        }).when(sender).send(any(SimpleMailMessage.class));
        SmtpNotificationAdapter adapter=new SmtpNotificationAdapter(sender,"auth@example.test","",true,Duration.ofSeconds(1));
        var delivery = adapter.sendOtp("recipient@example.test","123456");
        verifyNoInteractions(sender);
        StepVerifier.create(delivery.subscribeOn(reactor.core.scheduler.Schedulers.parallel())).verifyComplete();
        assertTrue(blockingWorker.get());
    }
}
