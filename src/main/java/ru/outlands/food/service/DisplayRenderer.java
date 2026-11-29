package ru.outlands.food.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import ru.outlands.food.config.FoodConfig;
import ru.outlands.food.config.model.Stage;
import ru.outlands.food.config.model.StagePreset;

/**
 * The stage line at the end of an item's lore (spec 6). Our lines are recognised by their plain text, so any lore the
 * item has by itself, including Nexo lore, is never touched.
 */
public final class DisplayRenderer {

    private static final MiniMessage MINI = MiniMessage.miniMessage();
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private final Map<Stage, Component> rendered = new HashMap<>();
    private final Set<String> ours = new HashSet<>();

    /**
     * Creates a renderer that knows the display text of these stages.
     *
     * @param stages every stage of every preset: a line of any of them counts as ours
     */
    public DisplayRenderer(Collection<Stage> stages) {
        for (Stage stage : stages) {
            Component line = MINI.deserialize(stage.display());
            rendered.put(stage, line);
            String text = PLAIN.serialize(line);
            if (!text.isBlank()) {
                ours.add(text);
            }
        }
    }

    /** Creates a renderer for all stages of all presets of a config. */
    public static DisplayRenderer of(FoodConfig config) {
        return new DisplayRenderer(config.presets().values().stream().map(StagePreset::stages)
                .flatMap(List::stream).toList());
    }

    /** The rendered line of a stage. */
    public Component line(Stage stage) {
        Component line = rendered.get(stage);
        return line != null ? line : MINI.deserialize(stage.display());
    }

    /**
     * Lore with every line of ours removed and the line of {@code stage} appended.
     *
     * @param lore current lore, not modified
     * @return the new lore
     */
    public List<Component> apply(List<Component> lore, Stage stage) {
        List<Component> result = withoutOurs(lore);
        result.add(line(stage));
        return result;
    }

    /**
     * Lore with every line of ours removed (of any stage), used by {@code strip}.
     *
     * @param lore current lore, not modified
     * @return a new, modifiable list
     */
    public List<Component> withoutOurs(List<Component> lore) {
        List<Component> result = new ArrayList<>(lore.size() + 1);
        for (Component line : lore) {
            if (!isOurs(line)) {
                result.add(line);
            }
        }
        return result;
    }

    /** Whether the lore holds a line of ours (of any stage). */
    public boolean hasOurs(List<Component> lore) {
        return lore.stream().anyMatch(this::isOurs);
    }

    private boolean isOurs(Component line) {
        return ours.contains(PLAIN.serialize(line));
    }

    /** Whether the lore already is what {@link #apply} would produce: exactly our line of this stage, last. */
    public boolean isCurrent(List<Component> lore, Stage stage) {
        return plain(lore).equals(plain(apply(lore, stage)));
    }

    private static List<String> plain(List<Component> lines) {
        return lines.stream().map(PLAIN::serialize).toList();
    }
}
