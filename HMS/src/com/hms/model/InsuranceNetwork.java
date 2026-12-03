package com.hms.model;

/**
 * An insurance network accepted by the hospital, together with the discount rate
 * (0.0 - 1.0) it entitles its members to. Fully managed by Admin Staff rather
 * than hard-coded, per the brief's "configure ... accepted insurance networks".
 */
public class InsuranceNetwork implements Identifiable {

    private final String networkId;
    private String name;
    private double discountRate;
    private boolean accepted;

    public InsuranceNetwork(String networkId, String name, double discountRate, boolean accepted) {
        this.networkId = networkId;
        this.name = name;
        this.discountRate = discountRate;
        this.accepted = accepted;
    }

    @Override
    public String getId() { return networkId; }

    public String getNetworkId() { return networkId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public double getDiscountRate() { return discountRate; }
    public void setDiscountRate(double discountRate) { this.discountRate = discountRate; }

    /** A network can be suspended without deleting it (patients keep their history). */
    public boolean isAccepted() { return accepted; }
    public void setAccepted(boolean accepted) { this.accepted = accepted; }

    public int getDiscountPercent() { return (int) Math.round(discountRate * 100); }

    @Override
    public String toFileString() {
        return String.join("|", networkId, name, String.valueOf(discountRate),
                String.valueOf(accepted));
    }

    @Override
    public String toString() {
        if (discountRate <= 0) return name;
        return name + " (" + getDiscountPercent() + "% off)";
    }
}
