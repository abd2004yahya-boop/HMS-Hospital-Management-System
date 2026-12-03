package com.hms.service;

import com.hms.model.Identifiable;
import com.hms.util.FileStorage;
import com.hms.util.IdGenerator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * OOP CONCEPT - ABSTRACTION, INHERITANCE and POLYMORPHISM, all in one class.
 * <p>
 * <b>Abstraction:</b> {@code BaseService} is declared {@code abstract} and can
 * never be instantiated. It defines <em>what</em> persistence means for every
 * entity (read all, add, update, delete, find by id) while deliberately leaving
 * <em>how</em> a single line of text becomes an object to its subclasses via the
 * abstract methods {@link #fileName()}, {@link #idPrefix()} and
 * {@link #parse(String[])}.
 * <p>
 * <b>Inheritance:</b> all eleven entity services
 * ({@code AppointmentService}, {@code AssessmentService}, {@code BillingService},
 * {@code DepartmentService}, ...) extend this class and therefore inherit the
 * whole CRUD implementation for free instead of copy-pasting it.
 * <p>
 * <b>Polymorphism (Template Method pattern):</b> {@link #getAll()} is written
 * once here, but the {@code parse(String[])} call inside it is resolved at
 * runtime against the concrete subclass, so the same inherited loop produces
 * {@code Appointment} objects for one subclass and {@code Billing} objects for
 * another.
 * <p>
 * <b>Generics:</b> the type parameter {@code <T extends Identifiable>} keeps the
 * whole hierarchy type-safe - a {@code DepartmentService} can only ever hand
 * back {@code Department} objects, checked by the compiler.
 * <p>
 * Robustness note (assignment general requirement "the system must run
 * continuously"): {@link #getAll()} defensively skips any line that is short,
 * blank or unparseable instead of throwing, so a hand-edited or truncated
 * {@code .txt} file can never crash the running application.
 *
 * @param <T> the entity type this service persists
 */
public abstract class BaseService<T extends Identifiable> {

    // ---- ABSTRACTION: subclasses must supply these three pieces of knowledge ----

    /** @return the .txt file inside {@code data/} that backs this entity. */
    protected abstract String fileName();

    /** @return the id prefix used when generating new keys, e.g. {@code "AP"}. */
    protected abstract String idPrefix();

    /**
     * Converts one already-split pipe-delimited record into an entity.
     *
     * @param p the fields of the line, never {@code null}
     * @return the parsed entity, or {@code null} if this record should be skipped
     * @throws RuntimeException freely - {@link #getAll()} catches and skips
     */
    protected abstract T parse(String[] p);

    /** @return the minimum number of fields a valid record must contain. */
    protected abstract int minimumFields();

    // ---- Inherited CRUD, written once for every subclass ----

    /**
     * Reads every record from this service's text file.
     * Corrupt, short or blank lines are skipped rather than propagated.
     *
     * @return a fresh, never-{@code null} list (empty when the file is absent)
     */
    public List<T> getAll() {
        List<T> list = new ArrayList<>();
        for (String line : FileStorage.readLines(fileName())) {
            String[] p = line.split("\\|", -1);
            if (p.length < minimumFields()) {
                FileStorage.warnSkipped(fileName(), line, "expected at least "
                        + minimumFields() + " fields but found " + p.length);
                continue;
            }
            try {
                T item = parse(p);
                if (item != null) list.add(item);
            } catch (RuntimeException ex) {
                // Malformed number, unknown enum value, etc. Skip the row, keep running.
                FileStorage.warnSkipped(fileName(), line, ex.getClass().getSimpleName()
                        + ": " + ex.getMessage());
            }
        }
        return list;
    }

    /** Overwrites the backing file with the supplied records. */
    protected void saveAll(List<T> list) {
        List<String> lines = new ArrayList<>();
        for (T item : list) lines.add(item.toFileString());
        FileStorage.writeLines(fileName(), lines);
    }

    /** @return the next unused id for this entity, e.g. {@code "AP004"}. */
    public String nextId() {
        return IdGenerator.nextId(idPrefix(), fileName());
    }

    /** Appends a new record. */
    public void add(T item) {
        if (item == null) return;
        List<T> list = getAll();
        list.add(item);
        saveAll(list);
    }

    /** Replaces the stored record whose id matches {@code updated}. */
    public void update(T updated) {
        if (updated == null) return;
        List<T> list = getAll();
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).getId().equals(updated.getId())) {
                list.set(i, updated);
                break;
            }
        }
        saveAll(list);
    }

    /**
     * Permanently removes the record with the given id.
     *
     * @return {@code true} if a record was actually removed
     */
    public boolean delete(String id) {
        if (id == null) return false;
        List<T> list = getAll();
        boolean removed = list.removeIf(item -> id.equals(item.getId()));
        if (removed) saveAll(list);
        return removed;
    }

    /** @return the record with this id, or {@code null} when not found. */
    public T findById(String id) {
        if (id == null) return null;
        for (T item : getAll()) {
            if (id.equals(item.getId())) return item;
        }
        return null;
    }

    /** @return {@code true} when at least one record exists. */
    public boolean isEmpty() {
        return getAll().isEmpty();
    }

    /** @return how many records are stored. */
    public int count() {
        return getAll().size();
    }

    /** Convenience for subclasses that want to expose an unmodifiable snapshot. */
    protected List<T> unmodifiable(List<T> list) {
        return Collections.unmodifiableList(list);
    }
}
