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

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.junit.jupiter.api.Test;

/**
 * Tests the order of tasks
 *
 * @author Mark Herwege - Initial contribution
 */
@NonNullByDefault
public class SequentialExecutorTest {

    /** The tasks that could run at the same time */
    private final Queue<Runnable> started = new ArrayDeque<>();
    private final SequentialExecutor executor = new SequentialExecutor(started::add);
    private final List<String> done = new ArrayList<>();

    private void runNext() {
        started.remove().run();
    }

    @Test
    public void tasksWithTheSameKeyWaitForEachOther() {
        executor.execute("a", () -> done.add("a1"));
        executor.execute("a", () -> done.add("a2"));
        executor.execute("b", () -> done.add("b1"));

        // a2 waits for a1, b1 doesn't
        assertEquals(2, started.size());
        runNext();
        assertEquals(List.of("a1"), done);
        runNext();
        runNext();
        assertEquals(List.of("a1", "b1", "a2"), done);
        assertTrue(started.isEmpty());

        executor.execute("a", () -> done.add("a3"));
        assertEquals(1, started.size());
    }

    @Test
    public void failedTaskDoesNotStopTheNextOne() {
        executor.execute("a", () -> {
            throw new IllegalStateException("test");
        });
        executor.execute("a", () -> done.add("a2"));
        runNext();
        runNext();

        assertEquals(List.of("a2"), done);
    }
}
