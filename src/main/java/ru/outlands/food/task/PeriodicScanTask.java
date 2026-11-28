package ru.outlands.food.task;

import org.bukkit.Server;
import org.bukkit.entity.Player;
import ru.outlands.food.service.PlayerScanner;

/**
 * Re-checks the inventories of online players every {@code settings.scan_interval} (spec 5.1). It runs every tick, but
 * each player is only processed on their own tick of the interval ({@link ScanSchedule}), so the load is spread out.
 */
public final class PeriodicScanTask implements Runnable {

    private final Server server;
    private final PlayerScanner scanner;
    private final ScanSchedule schedule;
    private long tick;

    /** Creates the task; schedule it with a period of 1 tick. */
    public PeriodicScanTask(Server server, PlayerScanner scanner, ScanSchedule schedule) {
        this.server = server;
        this.scanner = scanner;
        this.schedule = schedule;
    }

    @Override
    public void run() {
        long current = tick++;
        for (Player player : server.getOnlinePlayers()) {
            if (schedule.isDue(player.getUniqueId(), current)) {
                scanner.scan(player);
            }
        }
    }
}
