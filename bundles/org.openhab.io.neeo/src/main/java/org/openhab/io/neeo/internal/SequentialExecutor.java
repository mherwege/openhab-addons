/*
 * Copyright (c) 2010-2026 Contributors to the openHAB project
 *
 * See the NOTICE file(s) distributed with this work for additional
 * information.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License 2.0 which is available at
 * http://www.eclipse.org/legal/epl-2.0
 *
 * SPDX-License-Identifier: EPL-2.0
 */
package org.openhab.io.neeo.internal;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.Executor;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Executes tasks with the same key one after the other, in the order they were added. Tasks with different keys can run
 * at the same time.
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class SequentialExecutor {

    private final Logger logger = LoggerFactory.getLogger(SequentialExecutor.class);

    private final Executor executor;

    /** The waiting tasks by key, there is a queue for each key with a running task */
    private final Map<String, Queue<Runnable>> queues = new HashMap<>();

    /**
     * Creates the executor
     *
     * @param executor the executor that runs the tasks
     */
    public SequentialExecutor(Executor executor) {
        this.executor = executor;
    }

    /**
     * Adds a task
     *
     * @param key the key
     * @param task the task
     */
    public void execute(String key, Runnable task) {
        synchronized (queues) {
            final Queue<Runnable> queue = queues.get(key);
            if (queue != null) {
                queue.add(task);
                return;
            }
            queues.put(key, new ArrayDeque<>());
        }
        executor.execute(() -> run(key, task));
    }

    private void run(String key, Runnable task) {
        try {
            task.run();
        } catch (RuntimeException e) {
            logger.debug("Task for {} failed: {}", key, e.getMessage(), e);
        }

        final @Nullable Runnable next;
        synchronized (queues) {
            final Queue<Runnable> queue = queues.get(key);
            next = queue == null ? null : queue.poll();
            if (next == null) {
                queues.remove(key);
            }
        }
        if (next != null) {
            executor.execute(() -> run(key, next));
        }
    }
}
