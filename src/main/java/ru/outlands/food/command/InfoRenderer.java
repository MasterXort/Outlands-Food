package ru.outlands.food.command;

import java.util.List;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import ru.outlands.food.api.StageInfo;
import ru.outlands.food.config.PercentParser;
import ru.outlands.food.config.model.Stage;

/** Turns an {@link ItemInfo} into the lines of {@code messages.yml}. */
public final class InfoRenderer {

    private static final MiniMessage MINI = MiniMessage.miniMessage();

    private InfoRenderer() {
    }

    /**
     * Renders the info lines.
     *
     * @param info     what is known about the item
     * @param stages   the stages of the item's profile (their display text names the stage)
     * @param messages the texts
     * @return the lines to send
     */
    public static List<Component> render(ItemInfo info, List<Stage> stages, Messages messages) {
        return switch (info) {
            case ItemInfo.Marked m -> messages.render(MessageKeys.INFO_MARKED,
                    Placeholder.unparsed("profile", m.profile()),
                    Placeholder.component("stage", stageText(m.stage(), stages, messages)),
                    Placeholder.unparsed("percent", PercentParser.format(Math.min(m.progressPermille(), 1000))),
                    Placeholder.unparsed("rate", String.valueOf(m.rate())),
                    Placeholder.unparsed("anchor", String.valueOf(m.anchor())));
            case ItemInfo.Unmarked u -> messages.render(u.corrupt() ? MessageKeys.INFO_CORRUPT
                            : MessageKeys.INFO_UNMARKED,
                    Placeholder.unparsed("profile", u.profile()),
                    Placeholder.component("stage", stageText(Optional.of(u.stage()), stages, messages)));
            case ItemInfo.Unreadable r -> messages.render(MessageKeys.INFO_UNREADABLE,
                    Placeholder.unparsed("profile", r.profile()),
                    Placeholder.unparsed("version", String.valueOf(r.version())));
        };
    }

    /**
     * The display text of a stage of the profile, as rendered in the lore.
     *
     * @param stage the stage, empty for rotten food
     */
    static Component stageText(Optional<StageInfo> stage, List<Stage> stages, Messages messages) {
        if (stage.isEmpty()) {
            return messages.joined(MessageKeys.INFO_ROTTEN_STAGE);
        }
        return MINI.deserialize(stages.get(stage.get().index()).display());
    }
}
