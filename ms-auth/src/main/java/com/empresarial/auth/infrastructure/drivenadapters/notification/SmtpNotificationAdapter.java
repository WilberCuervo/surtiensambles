package com.empresarial.auth.infrastructure.drivenadapters.notification;

import java.time.Duration;
import java.nio.charset.StandardCharsets;
import java.util.function.Supplier;
import org.springframework.core.io.ClassPathResource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import com.empresarial.auth.application.port.out.NotificationPort;

/** SMTP adapter; blocking JavaMail calls are isolated from the WebFlux event loop. */
@Component
public final class SmtpNotificationAdapter implements NotificationPort {
    private final JavaMailSender sender;
    private final String from;
    private final String verificationBaseUrl;
    private final boolean enabled;
    private final Duration timeout;
    @Autowired
    public SmtpNotificationAdapter(JavaMailSender sender,
            @Value("${auth.mail.from}") String from,
            @Value("${auth.mail.verification-base-url:}") String verificationBaseUrl,
            @Value("${auth.mail.enabled:false}") boolean enabled) {
        this(sender,from,verificationBaseUrl,enabled,Duration.ofSeconds(10));
    }
    SmtpNotificationAdapter(JavaMailSender sender, String from, String verificationBaseUrl, boolean enabled, Duration timeout) {
        this.sender=sender; this.from=from; this.verificationBaseUrl=verificationBaseUrl; this.enabled=enabled; this.timeout=timeout;
    }
    @Override public Mono<Void> sendOtp(String destination, String code) {
        return deliver(destination, "Your sign-in verification code", () -> render("templates/mail/otp.txt", "{{code}}", code));
    }
    @Override public Mono<Void> sendEmailVerification(String destination, String token) {
        String verification = verificationBaseUrl.isBlank()
                ? "Use this verification token in the confirmation endpoint: " + token
                : "Confirm your email using this link: " + verificationBaseUrl + "?token=" + token;
        return deliver(destination, "Verify your email address", () -> render("templates/mail/email-verification.txt", "{{verification}}", verification));
    }
    private String render(String path, String marker, String value) {
        try (var stream=new ClassPathResource(path).getInputStream()) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8).replace(marker, value);
        } catch (Exception e) { throw new IllegalStateException("Notification template is unavailable"); }
    }
    private Mono<Void> deliver(String destination, String subject, Supplier<String> body) {
        if (!enabled) return Mono.error(new NotificationDeliveryException());
        return Mono.<Void>fromRunnable(() -> {
            SimpleMailMessage message=new SimpleMailMessage();
            message.setFrom(from); message.setTo(destination); message.setSubject(subject); message.setText(body.get());
            sender.send(message);
        }).subscribeOn(Schedulers.boundedElastic()).timeout(timeout)
                .onErrorMap(error -> new NotificationDeliveryException());
    }
}
