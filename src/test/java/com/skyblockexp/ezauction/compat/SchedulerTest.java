package com.skyblockexp.ezauction.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class SchedulerTest {

    @Test
    void paperIsNotFolia() {
        assertFalse(Scheduler.isFolia());
    }

    @Test
    void runOwnedRunsInlineWhenThreadOwnsTheEntity() {
        AtomicInteger ran = new AtomicInteger();
        AtomicInteger retired = new AtomicInteger();
        Scheduler.runOwned(null, ran::incrementAndGet, retired::incrementAndGet);
        assertEquals(1, ran.get());
        assertEquals(0, retired.get());
        assertTrue(Scheduler.isOwnedByCurrentThread(null));
    }

    @Test
    void noneTaskIsAlreadyCancelled() {
        assertTrue(Scheduler.Task.NONE.isCancelled());
        Scheduler.Task.NONE.cancel();
        assertTrue(Scheduler.runFor(null, () -> { }) == Scheduler.Task.NONE, "a missing entity schedules nothing");
    }
}
