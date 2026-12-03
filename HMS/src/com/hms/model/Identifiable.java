package com.hms.model;

/**
 * OOP CONCEPT - ABSTRACTION (via interface).
 * <p>
 * Every entity that is persisted to a text file has a unique primary key and
 * knows how to turn itself into one pipe-delimited line. Declaring that
 * contract here - rather than repeating it in thirteen unrelated classes -
 * lets {@link com.hms.service.BaseService} store and retrieve <em>any</em>
 * entity without knowing which concrete class it is holding.
 * <p>
 * Implemented by: {@link Appointment}, {@link Assessment}, {@link AssessmentType},
 * {@link Billing}, {@link Department}, {@link Feedback}, {@link InsuranceNetwork},
 * {@link LabRequest}, {@link Prescription}, {@link RosterEntry}, {@link Ward}
 * and {@link User}.
 */
public interface Identifiable {

    /** @return the entity's unique primary key (e.g. {@code "AP001"}). */
    String getId();

    /** @return this entity encoded as a single pipe-delimited text-file line. */
    String toFileString();
}
