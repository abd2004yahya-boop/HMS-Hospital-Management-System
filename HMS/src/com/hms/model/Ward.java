package com.hms.model;

/**
 * A physical hospital asset that Admin Staff allocates: a consultation room, an
 * inpatient ward, a laboratory, or an X-ray / imaging room.
 * <p>
 * The category is modelled as the nested {@link AssetType} enum rather than a
 * free-text string, so a typo can never create a phantom fifth category and the
 * allocation logic can match on the type safely.
 */
public class Ward implements Identifiable {

    /** The four asset categories named in the assignment brief. */
    public enum AssetType {
        CONSULTATION_ROOM("Consultation Room"),
        INPATIENT_WARD("Inpatient Ward"),
        LAB("Laboratory"),
        IMAGING_ROOM("X-ray / Imaging Room");

        private final String label;

        AssetType(String label) { this.label = label; }

        public String getLabel() { return label; }

        /** Lenient lookup so older data files using the display label still load. */
        public static AssetType fromString(String s) {
            if (s == null) return CONSULTATION_ROOM;
            String t = s.trim();
            for (AssetType a : values()) {
                if (a.name().equalsIgnoreCase(t) || a.label.equalsIgnoreCase(t)) return a;
            }
            return CONSULTATION_ROOM;
        }

        @Override
        public String toString() { return label; }
    }

    private final String wardId;
    private String name;
    private AssetType type;
    private int capacity;
    private boolean available;
    private String location;

    public Ward(String wardId, String name, AssetType type, int capacity,
                boolean available, String location) {
        this.wardId = wardId;
        this.name = name;
        this.type = type == null ? AssetType.CONSULTATION_ROOM : type;
        this.capacity = capacity;
        this.available = available;
        this.location = location == null ? "" : location;
    }

    @Override
    public String getId() { return wardId; }

    public String getWardId() { return wardId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public AssetType getType() { return type; }
    public void setType(AssetType type) { if (type != null) this.type = type; }

    public int getCapacity() { return capacity; }
    public void setCapacity(int capacity) { this.capacity = capacity; }

    public boolean isAvailable() { return available; }
    public void setAvailable(boolean available) { this.available = available; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location == null ? "" : location; }

    /** @return true when this asset can host a doctor's consultation. */
    public boolean isConsultationSpace() { return type == AssetType.CONSULTATION_ROOM; }

    /** @return true when this asset can fulfil a lab test or an imaging request. */
    public boolean isDiagnosticSpace() {
        return type == AssetType.LAB || type == AssetType.IMAGING_ROOM;
    }

    @Override
    public String toFileString() {
        return String.join("|", wardId, name, type.name(), String.valueOf(capacity),
                String.valueOf(available), location.replace("|", ";"));
    }

    @Override
    public String toString() { return name + " - " + type.getLabel(); }
}
