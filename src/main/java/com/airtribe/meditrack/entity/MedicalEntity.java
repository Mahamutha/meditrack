package com.airtribe.meditrack.entity;


import com.airtribe.meditrack.contract.Identifiable;
import com.airtribe.meditrack.contract.Searchable;
import com.airtribe.meditrack.util.Validator;


import java.io.Serializable;
import java.util.Objects;


/**
 * Abstract base for everything with a name and id in the clinic.
 * Subclasses must say what role they play.
 *
 * <p>Two entities are equal when they have the same class and the same id. The id is final and
 * never changes, so the hash code is stable, even if the name changes. A clone is therefore
 * equal to its original: it is a snapshot of the same patient or doctor.
 */
public abstract class MedicalEntity implements Identifiable, Searchable, Serializable {


    private static final long serialVersionUID = 1L;


    private final int id;
    private String name;


    protected MedicalEntity(int id, String name) {
        this.id = id;
        this.name = Validator.requireText(name, "name");
    }


    @Override
    public int getId() {
        return id;
    }


    public String getName() {
        return name;
    }


    public void setName(String name) {
        this.name = Validator.requireText(name, "name");
    }


    /** Each subclass describes itself, for example "Doctor" or "Patient". */
    public abstract String role();


    @Override
    public boolean matches(String keyword) {
        // A blank keyword matches nothing. Otherwise contains("") would match every record.
        return keyword != null && !keyword.isBlank() && name.toLowerCase().contains(keyword.trim().toLowerCase());
    }


    @Override
    public String searchLabel() {
        return role() + " #" + id + " " + name;
    }


    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (other == null || getClass() != other.getClass()) {
            return false;
        }
        return id == ((MedicalEntity) other).id;
    }


    @Override
    public int hashCode() {
        return Objects.hash(getClass().getName(), id);
    }


    @Override
    public String toString() {
        return searchLabel();
    }
}
