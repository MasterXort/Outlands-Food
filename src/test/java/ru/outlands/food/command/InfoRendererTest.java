package ru.outlands.food.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;
import ru.outlands.food.api.StageInfo;
import ru.outlands.food.config.model.Stage;

class InfoRendererTest {

    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();
    private static final Messages MESSAGES = MessagesTest.shipped();
    private static final List<Stage> STAGES = List.of(
            new Stage("fresh", 83, "<!italic><green>Свежее", 1.0, 1.0, List.of()),
            new Stage("stale", 750, "<!italic><yellow>Полежавшее", 1.0, 1.0, List.of()));

    private static String text(ItemInfo info) {
        return String.join("\n", InfoRenderer.render(info, STAGES, MESSAGES).stream().map(PLAIN::serialize).toList());
    }

    @Test
    void aMarkedItemShowsProfileStagePercentRateAndAnchor() {
        String text = text(new ItemInfo.Marked("bread", 500, java.util.Optional.of(new StageInfo("stale", 1, 83, 750)),
                1.0, 123456789L));
        assertTrue(text.contains("bread"), text);
        assertTrue(text.contains("Полежавшее"), text);
        assertTrue(text.contains("50.0%"), text);
        assertTrue(text.contains("1.0"), text);
        assertTrue(text.contains("123456789"), text);
    }

    @Test
    void rottenFoodShowsTheRotTextInsteadOfAStageAndCapsThePercent() {
        String text = text(new ItemInfo.Marked("bread", 1234, java.util.Optional.empty(), 1.0, 1L));
        assertTrue(text.contains("гниль"), text);
        assertTrue(text.contains("100.0%"), text);
        assertTrue(!text.contains("123.4%"), text);
    }

    @Test
    void anUnmarkedItemSaysThereIsNoMarkYet() {
        String text = text(new ItemInfo.Unmarked("bread", new StageInfo("fresh", 0, 0, 83), false));
        assertTrue(text.contains("bread"), text);
        assertTrue(text.contains("Свежее"), text);
        assertTrue(text.contains("Метки нет"), text);
    }

    @Test
    void aCorruptMarkIsSaidToBeDamaged() {
        String text = text(new ItemInfo.Unmarked("bread", new StageInfo("fresh", 0, 0, 83), true));
        assertTrue(text.contains("повреждена"), text);
    }

    @Test
    void aMarkOfANewerVersionIsSaidToBeUnreadable() {
        String text = text(new ItemInfo.Unreadable("bread", 2));
        assertTrue(text.contains("bread"), text);
        assertTrue(text.contains("2"), text);
        assertTrue(text.contains("новой версии"), text);
    }

    @Test
    void aProfileNameCannotInjectMiniMessage() {
        String text = text(new ItemInfo.Unreadable("<red>x", 2));
        assertEquals(true, text.contains("<red>x"), text);
    }
}
