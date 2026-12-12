package com.stockflow.service;

import java.math.BigDecimal;

/**
 * Payment gateway abstraction. The default implementation is a clearly-labelled
 * simulation used until a real gateway (Stripe/PayPal/etc.) is integrated.
 */
public interface PaymentGateway {

    record GatewayResult(boolean approved, String transactionId, String failureReason) {}

    GatewayResult charge(BigDecimal amount, String orderNumber, String method);
}
