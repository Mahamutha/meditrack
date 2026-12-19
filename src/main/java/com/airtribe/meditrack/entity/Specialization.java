package com.airtribe.meditrack.entity;

/** Doctor specializations. An enum with a field, so each value carries its display name. */
public enum Specialization {
    GENERAL_PHYSICIAN("General Physician"),
    CARDIOLOGY("Cardiology"),
    DERMATOLOGY("Dermatology"),
    PEDIATRICS("Pediatrics"),
    ORTHOPEDICS("Orthopedics");

    private final String displayName;

    Specialization(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
