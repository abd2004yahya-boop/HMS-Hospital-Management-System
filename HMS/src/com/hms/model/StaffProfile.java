package com.hms.model;

/**
 * The job profile held by a member of {@link AdminStaff}.
 * <p>
 * A real hospital does not employ a dozen interchangeable "administrators": the
 * front desk, the billing office, the pharmacy, the laboratory and the cleaning
 * team are all non-clinical staff, but each one does a different job and each
 * one should therefore see a different system. This enum is what makes that
 * distinction explicit.
 * <p>
 * <b>Why an enum rather than twelve new subclasses of {@link User}?</b> Every one
 * of these profiles stores exactly the same columns as an ordinary member of
 * administrative staff - there is no extra field to model - and they all share
 * the same persistence format. A subclass per profile would add twelve classes
 * that differ only in the constant they return, while an enum keeps the one
 * {@code AdminStaff} class and moves the varying part (the navigation menu and
 * the job description) into data. The inheritance hierarchy the rest of the
 * system relies on is therefore untouched: {@code AdminStaff} is still one
 * concrete subclass of {@code User}, and {@code getMenuOptions()} is still the
 * polymorphic call that drives the sidebar.
 * <p>
 * <b>Least privilege.</b> Each constant lists only the screens its job actually
 * needs. {@link com.hms.security.AccessControl} derives the permitted screen set
 * from exactly this list, so a menu and the permission behind it can never drift
 * apart - they are the same array.
 */
public enum StaffProfile {

    /** Full system administration: accounts, assets, configuration and audit. */
    SYSTEM_ADMIN("System Administrator",
            "Full administrative control of accounts, assets and configuration",
            new String[]{
                    "Dashboard", "Hospital Overview", "My Profile", "Manage Users",
                    "Doctor Assignments", "Hospital Assets", "Ward & Beds",
                    "Rates & Insurance", "Lab / Imaging Requests", "Billing",
                    "Emergency Cases", "Doctor Workload", "Audit Trail",
                    "Notifications", "Hospital Assistant"
            }),

    /** Front desk: registration, appointment management and check-in. */
    RECEPTION("Reception",
            "Front desk registration, appointment management and patient check-in",
            new String[]{
                    "Dashboard", "My Profile", "Patient Records", "Appointment Desk",
                    "Front Desk Check-In", "Waiting List",
                    "Notifications", "Hospital Assistant"
            }),

    /** Finance office: revenue and settlement reporting, no payment handling. */
    ACCOUNTING("Accounting",
            "Revenue, settlement and outstanding-balance reporting",
            new String[]{
                    "Dashboard", "My Profile", "Financial Overview",
                    "Analytical Reports", "Notifications", "Hospital Assistant"
            }),

    /** Billing counter: invoices and payment collection. */
    BILLING("Billing Office",
            "Invoice management and collection of patient payments",
            new String[]{
                    "Dashboard", "My Profile", "Billing",
                    "Notifications", "Hospital Assistant"
            }),

    /** Dispensary: fulfils prescriptions a doctor has already written. */
    PHARMACY("Pharmacy",
            "Dispensing of medication prescribed by a doctor",
            new String[]{
                    "Dashboard", "My Profile", "Prescription Queue",
                    "Notifications", "Hospital Assistant"
            }),

    /** Laboratory bench: processes lab test requests only. */
    LABORATORY("Laboratory Technician",
            "Processing of laboratory test requests and entry of results",
            new String[]{
                    "Dashboard", "My Profile", "Laboratory Requests",
                    "Notifications", "Hospital Assistant"
            }),

    /** Imaging suite: processes X-ray and specialised imaging requests only. */
    RADIOLOGY("Radiology Technician",
            "Processing of X-ray and specialised imaging requests",
            new String[]{
                    "Dashboard", "My Profile", "Imaging Requests",
                    "Notifications", "Hospital Assistant"
            }),

    /** Ward floor support: bed state and occupancy, no clinical records. */
    WARD_SUPPORT("Ward Support",
            "Bed occupancy and ward operational status",
            new String[]{
                    "Dashboard", "My Profile", "Ward & Beds",
                    "Notifications", "Hospital Assistant"
            }),

    /** Security post: operational awareness only, never clinical triage. */
    SECURITY("Security",
            "Operational awareness of emergency activity and access incidents",
            new String[]{
                    "Dashboard", "My Profile", "Security Operations",
                    "Notifications", "Hospital Assistant"
            }),

    /** Estates: takes physical assets in and out of service. */
    MAINTENANCE("Maintenance",
            "Operational status of physical hospital assets",
            new String[]{
                    "Dashboard", "My Profile", "Asset Maintenance",
                    "Notifications", "Hospital Assistant"
            }),

    /** Domestic services: room and bed turnaround. */
    HOUSEKEEPING("Housekeeping",
            "Cleaning and turnaround of wards, rooms and beds",
            new String[]{
                    "Dashboard", "My Profile", "Cleaning Tasks",
                    "Notifications", "Hospital Assistant"
            }),

    /** Enquiries desk: non-clinical patient and appointment assistance. */
    GENERAL_SUPPORT("General Support",
            "Non-clinical patient enquiries and appointment assistance",
            new String[]{
                    "Dashboard", "My Profile", "Support Desk",
                    "Notifications", "Hospital Assistant"
            });

    private final String label;
    private final String description;
    private final String[] menu;

    StaffProfile(String label, String description, String[] menu) {
        this.label = label;
        this.description = description;
        this.menu = menu;
    }

    /** The profile name shown in the interface, e.g. {@code "Laboratory Technician"}. */
    public String getLabel() { return label; }

    /** The one-line job description shown beneath the user's name in the sidebar. */
    public String getDescription() { return description; }

    /**
     * The navigation destinations this profile is allowed to open.
     *
     * @return a defensive copy - callers cannot widen their own permissions by
     *         writing into the returned array
     */
    public String[] getMenu() { return menu.clone(); }

    /** @return {@code true} when {@code label} is one of this profile's screens. */
    public boolean allows(String screenLabel) {
        if (screenLabel == null) return false;
        for (String m : menu) {
            if (m.equals(screenLabel)) return true;
        }
        return false;
    }

    /** Lenient lookup used when reading {@code users.txt}. */
    public static StaffProfile fromName(String name, StaffProfile fallback) {
        if (name != null) {
            String t = name.trim();
            for (StaffProfile p : values()) {
                if (p.name().equalsIgnoreCase(t) || p.label.equalsIgnoreCase(t)) return p;
            }
        }
        return fallback;
    }

    /**
     * Works out the profile of an account stored before profiles existed.
     * <p>
     * The demonstration hospital was seeded with usernames that already name the
     * job - {@code reception1}, {@code labtech1}, {@code cleaner1} and so on - so
     * a row with no profile column can be classified from its username without
     * anybody having to edit {@code users.txt} by hand. An unrecognised username
     * stays {@link #SYSTEM_ADMIN}, which is how the single original {@code admin}
     * account keeps working untouched.
     *
     * @param username the stored username, may be {@code null}
     * @return the inferred profile, never {@code null}
     */
    public static StaffProfile inferFromUsername(String username) {
        if (username == null) return SYSTEM_ADMIN;
        String u = username.trim().toLowerCase(java.util.Locale.ROOT);
        if (u.startsWith("reception") || u.startsWith("frontdesk")) return RECEPTION;
        if (u.startsWith("account")) return ACCOUNTING;
        if (u.startsWith("billing")) return BILLING;
        if (u.startsWith("pharmacy") || u.startsWith("pharm")) return PHARMACY;
        if (u.startsWith("labtech") || u.startsWith("lab")) return LABORATORY;
        if (u.startsWith("radtech") || u.startsWith("rad")) return RADIOLOGY;
        if (u.startsWith("wardstaff") || u.startsWith("ward")) return WARD_SUPPORT;
        if (u.startsWith("security") || u.startsWith("guard")) return SECURITY;
        if (u.startsWith("maint")) return MAINTENANCE;
        if (u.startsWith("cleaner") || u.startsWith("housekeep")) return HOUSEKEEPING;
        if (u.startsWith("support") || u.startsWith("helpdesk")) return GENERAL_SUPPORT;
        return SYSTEM_ADMIN;
    }

    @Override
    public String toString() { return label; }
}
