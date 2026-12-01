package ru.outlands.food.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;
import ru.outlands.food.config.model.Stage;

class DisplayRendererTest {

    private static final Stage FRESH = stage("fresh", 83, "<!italic><green>Fresh");
    private static final Stage STALE = stage("stale", 750, "<!italic><yellow>Stale");
    private static final Stage OLD = stage("old", 1000, "<!italic><gold>Old");

    private final DisplayRenderer renderer = new DisplayRenderer(List.of(FRESH, STALE, OLD));

    private static Stage stage(String id, int until, String display) {
        return new Stage(id, until, display, 1.0, 1.0, List.of());
    }

    private static List<String> plain(List<Component> lines) {
        return lines.stream().map(line -> PlainTextComponentSerializer.plainText().serialize(line)).toList();
    }

    private static Component text(String value) {
        return Component.text(value);
    }

    @Test
    void lineIsTheRenderedMiniMessageText() {
        assertEquals("Fresh", plain(List.of(renderer.line(FRESH))).get(0));
    }

    @Test
    void emptyLoreGetsOnlyOurLine() {
        assertEquals(List.of("Fresh"), plain(renderer.apply(List.of(), FRESH)));
    }

    @Test
    void foreignLoreIsKeptAndOurLineGoesLast() {
        List<Component> lore = List.of(text("Rye bread"), text("Baked fresh"));
        assertEquals(List.of("Rye bread", "Baked fresh", "Fresh"), plain(renderer.apply(lore, FRESH)));
    }

    @Test
    void lineOfAnotherStageIsReplaced() {
        List<Component> lore = List.of(text("Rye bread"), text("Fresh"));
        assertEquals(List.of("Rye bread", "Stale"), plain(renderer.apply(lore, STALE)));
    }

    @Test
    void everyStageLineOfTheSameItemIsRemoved() {
        List<Component> lore = List.of(text("Fresh"), text("Rye bread"), text("Old"), text("Fresh"));
        assertEquals(List.of("Rye bread", "Old"), plain(renderer.apply(lore, OLD)));
    }

    @Test
    void ourLineIsMovedBehindLoreAddedByAnotherPlugin() {
        List<Component> lore = List.of(text("Fresh"), text("Added later"));
        assertEquals(List.of("Added later", "Fresh"), plain(renderer.apply(lore, FRESH)));
    }

    @Test
    void blankForeignLinesAreNotTouched() {
        List<Component> lore = List.of(text(""), text("Rye bread"), text(" "));
        assertEquals(List.of("", "Rye bread", " ", "Fresh"), plain(renderer.apply(lore, FRESH)));
    }

    @Test
    void stageThatRendersToNothingNeverMatchesBlankLines() {
        Stage blank = stage("blank", 1000, "<red>");
        DisplayRenderer blankRenderer = new DisplayRenderer(List.of(blank));
        List<Component> lore = List.of(text(""), text("Rye bread"));
        assertEquals(List.of("", "Rye bread", ""), plain(blankRenderer.apply(lore, blank)));
    }

    @Test
    void loreWithOneCurrentLastLineIsCurrent() {
        assertTrue(renderer.isCurrent(List.of(text("Rye bread"), text("Fresh")), FRESH));
    }

    @Test
    void missingLineIsNotCurrent() {
        assertFalse(renderer.isCurrent(List.of(text("Rye bread")), FRESH));
    }

    @Test
    void lineOfAnotherStageIsNotCurrent() {
        assertFalse(renderer.isCurrent(List.of(text("Rye bread"), text("Stale")), FRESH));
    }

    @Test
    void lineNotAtTheEndIsNotCurrent() {
        assertFalse(renderer.isCurrent(List.of(text("Fresh"), text("Added later")), FRESH));
    }

    @Test
    void withoutOursDropsEveryLineOfAnyStageAndKeepsTheRest() {
        List<Component> lore = List.of(text("Rye bread"), text("Fresh"), text(""), text("Old"), text("Baked"));
        assertEquals(List.of("Rye bread", "", "Baked"), plain(renderer.withoutOurs(lore)));
    }

    @Test
    void withoutOursOfForeignLoreChangesNothing() {
        List<Component> lore = List.of(text("Rye bread"), text("Baked"));
        assertEquals(List.of("Rye bread", "Baked"), plain(renderer.withoutOurs(lore)));
    }

    @Test
    void hasOursSeesALineOfAnyStage() {
        assertTrue(renderer.hasOurs(List.of(text("Rye bread"), text("Old"))));
        assertFalse(renderer.hasOurs(List.of(text("Rye bread"), text(""))));
        assertFalse(renderer.hasOurs(List.of()));
    }

    @Test
    void duplicatedLineIsNotCurrent() {
        assertFalse(renderer.isCurrent(List.of(text("Fresh"), text("Rye bread"), text("Fresh")), FRESH));
    }
}
