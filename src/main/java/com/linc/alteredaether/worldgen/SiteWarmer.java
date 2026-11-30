/*
 * Altered Aether
 * Copyright (C) 2026 Linc Stoel
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public
 * License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later
 * version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program. If not, see
 * <https://www.gnu.org/licenses/>.
 */
package com.linc.alteredaether.worldgen;

import com.linc.alteredaether.AlteredAether;

import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Site searches done ahead, off the threads that must not wait for them.
 *
 * <p>The server thread only asks the fields what they already know ({@code ...IfKnown}); when a cell isn't known yet,
 * it hands the search here and carries on as if there were nothing there. The searches run one at a time on a single
 * low-priority thread of their own: on the shared worldgen pool they would queue ahead of the terrain the features step
 * waits for. The queue is small and drops what it can't take; whoever needs the cell later asks again.
 */
public final class SiteWarmer {
    /** Searches waiting at most; past this they are dropped. */
    private static final int QUEUE = 64;

    private static final ThreadPoolExecutor EXECUTOR;
    /** Searches queued or running, by owner and cell, so each is asked for once. */
    private static final Set<Key> PENDING = ConcurrentHashMap.newKeySet();

    static {
        AtomicInteger count = new AtomicInteger();
        EXECUTOR = new ThreadPoolExecutor(1, 1, 30, TimeUnit.SECONDS, new ArrayBlockingQueue<>(QUEUE), runnable -> {
            Thread thread = new Thread(runnable, "Altered Aether site search " + count.incrementAndGet());
            thread.setDaemon(true);
            thread.setPriority(Thread.MIN_PRIORITY);
            return thread;
        }, new ThreadPoolExecutor.AbortPolicy());
        EXECUTOR.allowCoreThreadTimeOut(true);
    }

    /**
     * Queues {@code search} for {@code owner}'s cell {@code cell} (the grid and packed cell coordinates, whatever the
     * owner uses) unless it is already queued. Returns at once; a failed search is left for whoever asks next.
     */
    public static void warm(Object owner, String grid, long cell, Runnable search) {
        Key key = new Key(owner, grid, cell);
        if (!PENDING.add(key)) {
            return;
        }
        try {
            EXECUTOR.execute(new Task(key, search));
        } catch (RejectedExecutionException full) {
            PENDING.remove(key);
        }
    }

    /** Drops what is queued for {@code owner}: a field whose world has closed. A search already running finishes. */
    public static void forget(Object owner) {
        EXECUTOR.getQueue().removeIf(runnable -> runnable instanceof Task task && task.key.owner == owner);
        PENDING.removeIf(key -> key.owner == owner);
    }

    /** Whether nothing is queued or running; for tests. */
    public static boolean idle() {
        return PENDING.isEmpty();
    }

    private record Key(Object owner, String grid, long cell) {
        // identity, not equals: two fields of different worlds are different owners however alike
        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && key.owner == owner && key.cell == cell && key.grid.equals(grid);
        }

        @Override
        public int hashCode() {
            return (System.identityHashCode(owner) * 31 + grid.hashCode()) * 31 + Long.hashCode(cell);
        }
    }

    private record Task(Key key, Runnable search) implements Runnable {
        @Override
        public void run() {
            try {
                search.run();
            } catch (RuntimeException error) {
                AlteredAether.LOGGER.debug("A site search ahead failed; it is left for later", error);
            } finally {
                PENDING.remove(key);
            }
        }
    }

    private SiteWarmer() {
    }
}
