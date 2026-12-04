package com.subhit.parsing;

import java.math.BigDecimal;

public class ParsedSubscription {
	private String merchantName;
	private BigDecimal amount;
	private String currency;
	private String billingCycle;
	private String emailType;
	
	public ParsedSubscription(String merchantName, BigDecimal amount, String currency, String billingCycle) {
	    this(merchantName, amount, currency, billingCycle, "OTHER");
	}

	public ParsedSubscription(String merchantName, BigDecimal amount, String currency, String billingCycle, String emailType) {
	    this.merchantName = merchantName;
	    this.amount = amount;
	    this.currency = currency;
	    this.billingCycle = billingCycle;
	    this.emailType = emailType;
	}

	public String getMerchantName() {
		return merchantName;
	}

	public BigDecimal getAmount() {
		return amount;
	}

	public String getCurrency() {
		return currency;
	}

	public String getBillingCycle() {
		return billingCycle;
	}
	public String getEmailType() { return emailType; }
	@Override
	public String toString() {
		return "ParsingSubscription [merchantName=" + merchantName + ", amount=" + amount + ", currency=" + currency
				+ ", billingCycle=" + billingCycle + "]";
	}
	
	
	
}

