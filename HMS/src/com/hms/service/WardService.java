package com.hms.service;

import com.hms.model.Ward;

import java.util.ArrayList;
import java.util.List;

/**
 * Physical hospital asset inventory: consultation rooms, inpatient wards,
 * laboratories and X-ray / imaging rooms.
 * <p>
 * INHERITANCE: CRUD comes from {@link BaseService}; only allocation logic is new.
 */
public class WardService extends BaseService<Ward> {

    @Override protected String fileName() { return "wards.txt"; }
    @Override protected String idPrefix() { return "W"; }
    @Override protected int minimumFields() { return 6; }

    @Override
    protected Ward parse(String[] p) {
        return new Ward(p[0], p[1], Ward.AssetType.fromString(p[2]),
                Integer.parseInt(p[3].trim()), Boolean.parseBoolean(p[4].trim()), p[5]);
    }

    public boolean nameExists(String name, String excludingId) {
        if (name == null) return false;
        for (Ward w : getAll()) {
            if (w.getName().equalsIgnoreCase(name.trim())
                    && !w.getWardId().equals(excludingId)) return true;
        }
        return false;
    }

    /** @return every asset of one category, e.g. all imaging rooms. */
    public List<Ward> getByType(Ward.AssetType type) {
        List<Ward> result = new ArrayList<>();
        for (Ward w : getAll()) if (w.getType() == type) result.add(w);
        return result;
    }

    /** @return only the assets of that category currently marked available. */
    public List<Ward> getAvailableByType(Ward.AssetType type) {
        List<Ward> result = new ArrayList<>();
        for (Ward w : getByType(type)) if (w.isAvailable()) result.add(w);
        return result;
    }

    /**
     * Allocates the first free asset of the requested category.
     * Used when a doctor confirms an appointment (consultation room) and when
     * Admin schedules a lab request (lab / imaging room).
     *
     * @return the allocated asset, or {@code null} when none is free
     */
    public Ward allocateFirstAvailable(Ward.AssetType type) {
        List<Ward> free = getAvailableByType(type);
        return free.isEmpty() ? null : free.get(0);
    }

    /** Human-readable label for an asset id, for display in tables. */
    public String nameOf(String wardId) {
        if (wardId == null || wardId.trim().isEmpty()) return "-";
        Ward w = findById(wardId);
        return w != null ? w.getName() : wardId;
    }

    public int countByType(Ward.AssetType type) { return getByType(type).size(); }
}
