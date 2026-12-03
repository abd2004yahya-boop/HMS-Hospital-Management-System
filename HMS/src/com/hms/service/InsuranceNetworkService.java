package com.hms.service;

import com.hms.model.InsuranceNetwork;
import com.hms.util.FileStorage;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The insurance networks the hospital accepts, together with the discount each
 * one entitles its members to. Fully Admin-managed and stored in
 * {@code insurance.txt}; nothing here is hard-coded except the first-run seed.
 */
public class InsuranceNetworkService extends BaseService<InsuranceNetwork> {

    @Override protected String fileName() { return "insurance.txt"; }
    @Override protected String idPrefix() { return "IN"; }
    @Override protected int minimumFields() { return 4; }

    @Override
    protected InsuranceNetwork parse(String[] p) {
        return new InsuranceNetwork(p[0], p[1], Double.parseDouble(p[2].trim()),
                Boolean.parseBoolean(p[3].trim()));
    }

    /**
     * Writes a sensible starter list the first time the system runs, so the
     * patient registration form is never an empty drop-down. Called explicitly
     * from {@code Main} rather than from a constructor, so that merely reading
     * the networks never has the side effect of creating them.
     */
    public void seedDefaultsIfEmpty() {
        if (FileStorage.hasData(fileName())) return;
        List<InsuranceNetwork> defaults = new ArrayList<>();
        defaults.add(new InsuranceNetwork("IN001", "None", 0.00, true));
        defaults.add(new InsuranceNetwork("IN002", "MediShield", 0.20, true));
        defaults.add(new InsuranceNetwork("IN003", "Great Eastern", 0.15, true));
        defaults.add(new InsuranceNetwork("IN004", "AIA Health", 0.15, true));
        defaults.add(new InsuranceNetwork("IN005", "Prudential Care", 0.10, true));
        defaults.add(new InsuranceNetwork("IN006", "Allianz Medical", 0.12, true));
        saveAll(defaults);
    }

    public boolean nameExists(String name, String excludingId) {
        if (name == null) return false;
        for (InsuranceNetwork n : getAll()) {
            if (n.getName().equalsIgnoreCase(name.trim())
                    && !n.getNetworkId().equals(excludingId)) return true;
        }
        return false;
    }

    /** @return the names offered on registration / profile screens, accepted ones only. */
    public Set<String> getAcceptedNames() {
        Set<String> names = new LinkedHashSet<>();
        names.add("None");
        for (InsuranceNetwork n : getAll()) {
            if (n.isAccepted()) names.add(n.getName());
        }
        return names;
    }

    /**
     * @return the discount rate for a network name, or {@code 0.0} when the name
     *         is unknown or the network is no longer accepted - so a deleted
     *         network can never crash or over-discount a bill.
     */
    public double discountRateFor(String name) {
        if (name == null) return 0.0;
        for (InsuranceNetwork n : getAll()) {
            if (n.getName().equalsIgnoreCase(name.trim())) {
                return n.isAccepted() ? n.getDiscountRate() : 0.0;
            }
        }
        return 0.0;
    }

    public InsuranceNetwork findByName(String name) {
        if (name == null) return null;
        for (InsuranceNetwork n : getAll()) {
            if (n.getName().equalsIgnoreCase(name.trim())) return n;
        }
        return null;
    }
}
