package com.cafeaurora.domain;

import com.cafeaurora.domain.enums.PaymentStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "payment_transactions")
public class PaymentTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus status = PaymentStatus.PENDING;

    @Column(nullable = false, length = 20)
    private String method = "PIX";

    @Column(name = "gateway_provider", nullable = false, length = 30)
    private String gatewayProvider;

    @Column(name = "external_id", unique = true, length = 120)
    private String externalId;

    @Column(name = "qr_code", columnDefinition = "text")
    private String qrCode;

    @Column(name = "checkout_url", length = 500)
    private String checkoutUrl;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metadata")
    private Map<String, Object> metadata = new LinkedHashMap<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "paid_at")
    private Instant paidAt;

    protected PaymentTransaction() {
    }

    public PaymentTransaction(Order order, BigDecimal amount, String gatewayProvider) {
        this.order = order;
        this.amount = amount;
        this.gatewayProvider = gatewayProvider;
        this.status = PaymentStatus.PENDING;
        this.method = "PIX";
    }

    public void attachGatewayData(String externalId, String qrCode, String checkoutUrl, Map<String, Object> metadata) {
        this.externalId = externalId;
        this.qrCode = qrCode;
        this.checkoutUrl = checkoutUrl;
        if (metadata != null) {
            this.metadata = new LinkedHashMap<>(metadata);
        }
    }

    public void markPaid(Instant when) {
        this.status = PaymentStatus.PAID;
        this.paidAt = when;
    }

    public void transitionTo(PaymentStatus newStatus, Instant when) {
        this.status = newStatus;
        if (newStatus == PaymentStatus.PAID) {
            this.paidAt = when;
        }
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public Order getOrder() {
        return order;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public String getMethod() {
        return method;
    }

    public String getGatewayProvider() {
        return gatewayProvider;
    }

    public String getExternalId() {
        return externalId;
    }

    public String getQrCode() {
        return qrCode;
    }

    public String getCheckoutUrl() {
        return checkoutUrl;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getPaidAt() {
        return paidAt;
    }
}
