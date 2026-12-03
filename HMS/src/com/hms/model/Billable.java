package com.hms.model;

/**
 * OOP CONCEPT - ABSTRACTION + POLYMORPHISM (via interface).
 * <p>
 * Anything the hospital can charge money for implements this contract, so the
 * reporting and billing screens can total up a mixed list of charges by calling
 * {@link #getFinalAmount()} without caring what kind of charge each item is.
 * <p>
 * Implemented by {@link Billing}. Written as an interface (rather than putting
 * the methods straight on {@code Billing}) specifically so that future charge
 * types - day-surgery fees, ward stay charges - can be dropped into the same
 * revenue calculations with no change to {@code ReportService}.
 */
public interface Billable {

    /** @return the amount actually payable after surcharges and discounts. */
    double getFinalAmount();

    /** @return {@code true} when this charge has been settled. */
    boolean isSettled();

    /** @return a human-readable one-line breakdown for display on a bill. */
    String describeCharges();
}
