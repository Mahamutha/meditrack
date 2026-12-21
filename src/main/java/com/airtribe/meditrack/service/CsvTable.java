package com.airtribe.meditrack.service;

import com.airtribe.meditrack.contract.Identifiable;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.util.CSVUtil;
import com.airtribe.meditrack.util.DataStore;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Template Method pattern. {@link #load} and {@link #save} fix the steps: read lines, parse each
 * one, wrap any failure with the bad line, store the result. Subclasses fill in only the parts
 * that differ for each entity: {@link #parse} and {@link #toFields}.
 */
abstract class CsvTable<T extends Identifiable> {

    private final String label;
    private final DataStore<T> store;

    protected CsvTable(String label, DataStore<T> store) {
        this.label = label;
        this.store = store;
    }

    /** Hook: build one object from the fields of one CSV line. */
    protected abstract T parse(List<String> fields);

    /** Hook: turn one object into the fields of one CSV line. */
    protected abstract String[] toFields(T item);

    /** Template method. Loads the file into the store and returns the highest id seen (0 if none). */
    final int load(Path file) {
        int highestId = 0;
        for (String line : CSVUtil.readLines(file)) {
            try {
                T item = parse(CSVUtil.fromLine(line));
                store.save(item);
                highestId = Math.max(highestId, item.getId());
            } catch (RuntimeException e) {
                throw new InvalidDataException("bad " + label + " line: " + line, e);
            }
        }
        return highestId;
    }

    /** Template method. Writes every item in the store, one line each. */
    final void save(Path file) {
        List<String> lines = new ArrayList<>();
        for (T item : store) {
            lines.add(CSVUtil.toLine(toFields(item)));
        }
        CSVUtil.writeLines(file, lines);
    }
}
