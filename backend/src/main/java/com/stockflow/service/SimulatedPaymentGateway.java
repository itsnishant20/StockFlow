package com.stockflow.service;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * SIMULATED payment gateway — no real money moves.
 * Approves every charge and returns a deterministic-looking transaction id.
 * Replace with a real gateway implementation to process live payments.
 */
@Component
public class SimulatedPaymentGateway implements PaymentGateway {

    @Override
    public GatewayResult charge(BigDecimal amount, String orderNumber, String method) {
        if (amount == null || amount.signum() <= 0) {
            return new GatewayResult(false, null, "Invalid amount");
        }
        String txnId = "SIM-" + method + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        return new GatewayResult(true, txnId + "-" + orderNumber, null);
    }
}
