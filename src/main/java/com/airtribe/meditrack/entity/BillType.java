package com.airtribe.meditrack.entity;

import com.airtribe.meditrack.constants.Constants;
import com.airtribe.meditrack.contract.BillingStrategy;

/**
 * Strategy pattern: each bill type is a different way to price the consultation.
 * Each constant gets its own lambda, so no if/else chain is needed.
 */
public enum BillType implements BillingStrategy {
    STANDARD(fee -> fee),
    SENIOR_CITIZEN(fee -> fee * (1 - Constants.SENIOR_DISCOUNT)),
    INSURANCE(fee -> fee * (1 - Constants.INSURANCE_COVERAGE));

    private final BillingStrategy strategy;

    BillType(BillingStrategy strategy) {
        this.strategy = strategy;
    }

    @Override
    public double apply(double consultationFee) {
        return strategy.apply(consultationFee);
    }
}
