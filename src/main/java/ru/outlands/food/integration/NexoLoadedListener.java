package ru.outlands.food.integration;

import com.nexomc.nexo.api.events.NexoItemsLoadedEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import ru.outlands.food.config.NexoAwareItemKeyChecker;

/**
 * Reacts to {@code NexoItemsLoadedEvent}: Nexo keys can now be checked, so the configs are loaded again. The event
 * repeats on {@code /nexo reload}. Uses a Nexo class: register it only when Nexo is enabled.
 */
final class NexoLoadedListener implements Listener {

    private final NexoAwareItemKeyChecker checker;
    private final Runnable reload;

    NexoLoadedListener(NexoAwareItemKeyChecker checker, Runnable reload) {
        this.checker = checker;
        this.reload = reload;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onItemsLoaded(NexoItemsLoadedEvent event) {
        checker.markLoaded();
        reload.run();
    }
}
