package com.hms.model;

/**
 * OOP CONCEPT - INHERITANCE.
 * Administrative staff add no extra stored fields beyond their job profile, so
 * this subclass exists to supply the three abstract answers {@link User} demands.
 * It inherits every other field and accessor unchanged.
 * <p>
 * <b>Job profiles.</b> Non-clinical staff at the hospital do very different jobs
 * - reception, billing, pharmacy, laboratory, housekeeping and so on - while
 * sharing one set of stored columns. That variation is carried by
 * {@link StaffProfile} rather than by twelve extra subclasses, so the class
 * hierarchy stays as it was while {@link #getMenuOptions()} and
 * {@link #getRoleDescription()} still answer differently for each job. The
 * profile is the <em>only</em> thing that decides which screens this account can
 * reach; see {@link com.hms.security.AccessControl}.
 */
public class AdminStaff extends User {

    private StaffProfile profile;

    /**
     * Creates administrative staff whose profile is inferred from the username.
     * Retained so that every existing call site keeps compiling and behaving
     * exactly as before.
     */
    public AdminStaff(String userId, String username, String password, String fullName,
                      String email, String phone) {
        this(userId, username, password, fullName, email, phone,
                StaffProfile.inferFromUsername(username));
    }

    /** Creates administrative staff with an explicit job profile. */
    public AdminStaff(String userId, String username, String password, String fullName,
                      String email, String phone, StaffProfile profile) {
        super(userId, username, password, fullName, email, phone);
        this.profile = profile == null
                ? StaffProfile.inferFromUsername(username) : profile;
    }

    @Override
    public String getRole() { return "AdminStaff"; }

    /** @return the job this member of staff does, never {@code null}. */
    public StaffProfile getProfile() { return profile; }

    public void setProfile(StaffProfile profile) {
        if (profile != null) this.profile = profile;
    }

    /**
     * POLYMORPHISM: the navigation destinations for this member of staff.
     * The answer depends on the job profile, so reception and pharmacy accounts
     * are handed genuinely different systems by the same call.
     */
    @Override
    public String[] getMenuOptions() { return profile.getMenu(); }

    @Override
    public String getRoleDescription() { return profile.getLabel(); }

    /**
     * Appends the profile as a ninth column.
     * <p>
     * Rows written before profiles existed have eight columns and still load:
     * {@code UserService} treats the ninth field as optional and falls back to
     * {@link StaffProfile#inferFromUsername(String)}. No existing record had to
     * be rewritten to introduce this feature.
     */
    @Override
    public String toFileString() {
        return toBaseFileString() + "|" + profile.name();
    }
}
