package com.airtribe.meditrack.contract;

import com.airtribe.meditrack.constants.Constants;

/** Anything with an amount that a patient must pay. */
public interface Payable {

    /** The amount before tax. */
    double baseAmount();

    /** Default method: tax computed from the shared tax rate. */
    default double taxAmount() {
        return baseAmount() * Constants.TAX_RATE;
    }

    /** Default method: base amount plus tax. */
    default double totalAmount() {
        return baseAmount() + taxAmount();
    }
}
