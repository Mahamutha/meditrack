package com.airtribe.meditrack.contract;

/** Something that can be matched against a search keyword. */
public interface Searchable {

    /** Returns true if this object matches the keyword (case-insensitive). */
    boolean matches(String keyword);

    /** Default method: a short label that search results can print. */
    default String searchLabel() {
        return toString();
    }
}
