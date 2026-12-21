package com.airtribe.meditrack.util;

import com.airtribe.meditrack.contract.Identifiable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Generic in-memory storage keyed by id. A HashMap gives fast lookup by id; a LinkedHashMap
 * keeps insertion order so lists print in a predictable order.
 *
 * <p>Every method is {@code synchronized}, because the reminder timer thread reads the store
 * while the menu thread changes it. A LinkedHashMap that is changed by one thread while another
 * reads it can throw or return wrong data. Each method locks the store object, so only one thread
 * runs inside the store at a time.
 */
public class DataStore<T extends Identifiable> implements Iterable<T> {

    private final Map<Integer, T> items = new LinkedHashMap<>();

    /** Adds or replaces the item with the same id. */
    public synchronized void save(T item) {
        items.put(item.getId(), item);
    }

    public synchronized Optional<T> findById(int id) {
        return Optional.ofNullable(items.get(id));
    }

    /** Returns a new list, so callers cannot change the store through it. */
    public synchronized List<T> findAll() {
        return new ArrayList<>(items.values());
    }

    public synchronized List<T> findAll(Predicate<? super T> filter) {
        List<T> result = new ArrayList<>();
        for (T item : items.values()) {
            if (filter.test(item)) {
                result.add(item);
            }
        }
        return result;
    }

    public synchronized boolean remove(int id) {
        return items.remove(id) != null;
    }

    /**
     * Removes every item that matches, and returns how many were removed. It uses an explicit
     * Iterator, because removing from a collection inside a for-each loop throws
     * ConcurrentModificationException. Iterator.remove() is the safe way.
     */
    public synchronized int removeIf(Predicate<? super T> filter) {
        int removed = 0;
        Iterator<T> it = items.values().iterator();
        while (it.hasNext()) {
            if (filter.test(it.next())) {
                it.remove();
                removed++;
            }
        }
        return removed;
    }

    public synchronized void clear() {
        items.clear();
    }

    public synchronized boolean contains(int id) {
        return items.containsKey(id);
    }

    public synchronized int size() {
        return items.size();
    }

    /**
     * Lets the store be used in a for-each loop. The loop runs over a snapshot, so the store can
     * change while the loop runs, and the loop never throws ConcurrentModificationException.
     * remove() is blocked on purpose: it would change the snapshot, not the store. Use removeIf instead.
     */
    @Override
    public synchronized Iterator<T> iterator() {
        Iterator<T> snapshot = new ArrayList<>(items.values()).iterator();
        return new Iterator<T>() {
            @Override
            public boolean hasNext() {
                return snapshot.hasNext();
            }

            @Override
            public T next() {
                return snapshot.next();
            }

            @Override
            public void remove() {
                throw new UnsupportedOperationException("use DataStore.removeIf or remove(id)");
            }
        };
    }
}
