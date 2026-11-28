package ru.outlands.food.task;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ScanScheduleTest {

    private static UUID player(int n) {
        return new UUID(0x1234_5678_9abc_def0L * n, 0x0fed_cba9_8765_4321L + n * 7919L);
    }

    @Test
    void sixtySecondsIsTwelveHundredTicks() {
        assertEquals(1200, ScanSchedule.of(Duration.ofSeconds(60)).intervalTicks());
    }

    @Test
    void partialTickRoundsUpSoScansAreNeverMoreFrequentThanConfigured() {
        assertEquals(2, ScanSchedule.of(Duration.ofMillis(51)).intervalTicks());
    }

    @Test
    void intervalShorterThanATickIsOneTick() {
        assertEquals(1, ScanSchedule.of(Duration.ofMillis(10)).intervalTicks());
    }

    @Test
    void absurdlyLongIntervalDoesNotOverflow() {
        assertEquals(Integer.MAX_VALUE, ScanSchedule.of(Duration.ofDays(1_000_000)).intervalTicks());
    }

    @Test
    void everyPlayerIsDueExactlyOncePerInterval() {
        ScanSchedule schedule = new ScanSchedule(1200);
        for (int n = 1; n <= 20; n++) {
            UUID id = player(n);
            int due = 0;
            for (long tick = 5000; tick < 5000 + 1200; tick++) {
                if (schedule.isDue(id, tick)) {
                    due++;
                }
            }
            assertEquals(1, due, "player " + n);
        }
    }

    @Test
    void playerIsDueOnTheSameSlotEveryInterval() {
        ScanSchedule schedule = new ScanSchedule(100);
        UUID id = player(3);
        long first = -1;
        for (long tick = 0; tick < 100; tick++) {
            if (schedule.isDue(id, tick)) {
                first = tick;
            }
        }
        assertTrue(schedule.isDue(id, first + 100));
        assertTrue(schedule.isDue(id, first + 1000));
    }

    @Test
    void playersAreSpreadOverTheInterval() {
        ScanSchedule schedule = new ScanSchedule(1200);
        Set<Integer> slots = new HashSet<>();
        for (int n = 1; n <= 50; n++) {
            slots.add(schedule.slotOf(player(n)));
        }
        assertTrue(slots.size() >= 40, "50 players landed on only " + slots.size() + " distinct ticks");
    }

    @Test
    void intervalOfOneTickScansEveryoneEveryTick() {
        ScanSchedule schedule = new ScanSchedule(1);
        assertTrue(schedule.isDue(player(1), 0));
        assertTrue(schedule.isDue(player(2), 7));
    }

    @Test
    void nonPositiveIntervalIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new ScanSchedule(0));
    }
}
