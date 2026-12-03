package com.hms.model;

/**
 * OOP CONCEPT - ABSTRACTION and ENCAPSULATION.
 * <p>
 * <b>Abstraction:</b> {@code User} is declared {@code abstract}, so "a user"
 * exists as a concept but can never be created on its own - only a concrete
 * {@link AdminStaff}, {@link MedicalManager}, {@link Doctor} or {@link Patient}
 * can. The three abstract methods below are the contract every role must fill
 * in: what it is called, what it can see, and what its dashboard greeting says.
 * <p>
 * <b>Encapsulation:</b> every field is {@code private}. Nothing outside this
 * class can reach {@code password} or {@code active} except through the
 * accessors, which is what lets {@link #setPassword(String)} stay the single
 * place a password is ever changed.
 * <p>
 * <b>Inheritance:</b> the four role classes extend this one and reuse
 * {@link #toBaseFileString()} for the fields they all share.
 * <p>
 * Note: this class deliberately does <em>not</em> implement
 * {@code java.io.Serializable}. The brief requires plain text-file storage, so
 * persistence goes through {@link #toFileString()} only.
 */
public abstract class User implements Identifiable {

    private final String userId;
    private String username;
    private String password;
    private String fullName;
    private String email;
    private String phone;
    private boolean active;

    protected User(String userId, String username, String password, String fullName,
                   String email, String phone) {
        this.userId = userId;
        this.username = username;
        this.password = password;
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
        this.active = true;
    }

    // ================= ABSTRACTION: every role must answer these =================

    /** @return the role name exactly as stored in {@code users.txt}. */
    public abstract String getRole();

    /**
     * OOP CONCEPT - POLYMORPHISM.
     * {@code MainFrame} holds a single {@code User} reference and asks it for its
     * menu; the answer differs entirely depending on the object's runtime class.
     *
     * @return the navigation items this role is allowed to open
     */
    public abstract String[] getMenuOptions();

    /**
     * OOP CONCEPT - POLYMORPHISM.
     * A one-line, role-appropriate description shown on the dashboard header.
     *
     * @return e.g. "Cardiology consultant" for a doctor
     */
    public abstract String getRoleDescription();

    // ================= ENCAPSULATION: controlled access to private state =========

    /** Implements {@link Identifiable}; the user id is also the primary key. */
    @Override
    public String getId() { return userId; }

    public String getUserId() { return userId; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    // ================= shared persistence =======================================

    /**
     * The common columns every role writes to {@code users.txt}. Subclasses that
     * carry extra fields append to this rather than repeating it - a small but
     * very direct example of reusing inherited behaviour.
     */
    public String toBaseFileString() {
        return String.join("|", userId, getRole(), username, password,
                fullName, email, phone, String.valueOf(active));
    }

    /**
     * OOP CONCEPT - METHOD OVERRIDING.
     * The base implementation is correct for {@link AdminStaff}; the other three
     * roles override it to append their role-specific columns.
     */
    @Override
    public String toFileString() {
        return toBaseFileString();
    }

    /** Used directly as the display text inside every {@code JComboBox} of users. */
    @Override
    public String toString() {
        return fullName + " (" + getRole() + ")";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof User)) return false;
        return userId.equals(((User) o).userId);
    }

    @Override
    public int hashCode() { return userId.hashCode(); }
}
