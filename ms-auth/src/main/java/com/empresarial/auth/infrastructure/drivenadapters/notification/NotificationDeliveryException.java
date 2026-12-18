package com.empresarial.auth.infrastructure.drivenadapters.notification;

/** Deliberately omits provider details, addresses, tokens and credentials. */
public final class NotificationDeliveryException extends RuntimeException {
    public NotificationDeliveryException() { super("Notification delivery failed"); }
}
