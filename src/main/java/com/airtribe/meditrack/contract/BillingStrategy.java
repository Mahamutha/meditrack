package com.airtribe.meditrack.contract;

/**
 * Strategy pattern: decides how a consultation fee is discounted before tax.
 * Each billing type supplies its own implementation.
 */
@FunctionalInterface
public interface BillingStrategy {

    /** Returns the amount to charge for the given consultation fee, before tax. */
    double apply(double consultationFee);
}
