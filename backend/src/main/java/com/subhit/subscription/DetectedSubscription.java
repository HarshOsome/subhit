package com.subhit.subscription;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.subhit.email.EmailConnection;
import com.subhit.user.User;

@Entity
@Table(name = "detected_subscriptions")
public class DetectedSubscription {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne
	@JoinColumn(name = "user_id")
	private User owner;

	// which Gmail this subscription was found in
	@ManyToOne
	@JoinColumn(name = "connection_id")
	private EmailConnection connection;

	private String merchantName;
	private BigDecimal amount;
	private String currency;
	private String billingCycle;

	private LocalDateTime detectedAt;
	private LocalDateTime lastChargeAt;
	private LocalDateTime cancelledAt;

	public DetectedSubscription() {
		// JPA requires a no-argument constructor
	}

	public DetectedSubscription(String merchantName, BigDecimal amount, String currency, String billingCycle) {
		this.merchantName = merchantName;
		this.amount = amount;
		this.currency = currency;
		this.billingCycle = billingCycle;
		this.detectedAt = LocalDateTime.now();
	}

	public Long getId() { return id; }
	public User getOwner() { return owner; }
	public EmailConnection getConnection() { return connection; }
	public String getMerchantName() { return merchantName; }
	public BigDecimal getAmount() { return amount; }
	public String getCurrency() { return currency; }
	public String getBillingCycle() { return billingCycle; }
	public LocalDateTime getDetectedAt() { return detectedAt; }
	public LocalDateTime getLastChargeAt() { return lastChargeAt; }
	public LocalDateTime getCancelledAt() { return cancelledAt; }

	public void setId(Long id) { this.id = id; }
	public void setOwner(User owner) { this.owner = owner; }
	public void setConnection(EmailConnection connection) { this.connection = connection; }
	public void setMerchantName(String merchantName) { this.merchantName = merchantName; }
	public void setAmount(BigDecimal amount) { this.amount = amount; }
	public void setCurrency(String currency) { this.currency = currency; }
	public void setBillingCycle(String billingCycle) { this.billingCycle = billingCycle; }
	public void setDetectedAt(LocalDateTime detectedAt) { this.detectedAt = detectedAt; }
	public void setLastChargeAt(LocalDateTime lastChargeAt) { this.lastChargeAt = lastChargeAt; }
	public void setCancelledAt(LocalDateTime cancelledAt) { this.cancelledAt = cancelledAt; }
}