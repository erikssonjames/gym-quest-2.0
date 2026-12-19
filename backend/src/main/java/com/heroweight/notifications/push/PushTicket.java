package com.heroweight.notifications.push;

import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * A push the push service took in, kept until its receipt was asked for. The receipt says whether
 * the push reached Apple or Google, and is how the backend learns that a phone no longer takes
 * pushes.
 */
@Entity
@Table(name = "push_ticket")
public class PushTicket extends AssignedIdEntity {

    private UUID deviceId;
    private String receiptId;
    private Instant sentAt;

    protected PushTicket() {}

    public PushTicket(UUID id, UUID deviceId, String receiptId, Instant now) {
        super(id);
        this.deviceId = deviceId;
        this.receiptId = receiptId;
        this.sentAt = now;
    }

    public UUID getDeviceId() {
        return deviceId;
    }

    public String getReceiptId() {
        return receiptId;
    }
}
