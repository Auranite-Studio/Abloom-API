package com.auranite.abloom;

import java.util.ArrayDeque;
import java.util.NavigableMap;
import java.util.TreeMap;

/** Tasks with the same deadline run in registration order. Tasks may enqueue more work. */
final class ServerWorkQueue {
    private final NavigableMap<Long, ArrayDeque<Runnable>> deadlines = new TreeMap<>();
    private long now;

    synchronized void schedule(int delay, Runnable action) {
        long deadline = now + Math.max(1, delay);
        deadlines.computeIfAbsent(deadline, ignored -> new ArrayDeque<>()).add(action);
    }

    void tick() {
        ArrayDeque<Runnable> due;
        synchronized (this) {
            due = deadlines.remove(++now);
        }
        if (due != null) due.forEach(Runnable::run);
    }

    synchronized void clear() {
        deadlines.clear();
        now = 0;
    }
}
