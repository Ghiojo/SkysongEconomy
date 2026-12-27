package org.skysongdev.skysongEconomy.commands.wiki;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.skysongdev.skysongEconomy.commands.SubCommand;
import org.skysongdev.skysongEconomy.messaging.Messenger;
import org.skysongdev.skysongEconomy.wiki.PublishResult;
import org.skysongdev.skysongEconomy.wiki.PublishScheduler;

import java.util.Optional;

/**
 * {@code /skyeco wiki publish}: publishes the wiki prices now, without waiting for the delay after the
 * last change, and says how it went.
 */
public final class WikiPublishCommand implements SubCommand {
    /** Who may publish the wiki prices by hand. */
    public static final String PERMISSION = "skysongeconomy.wiki.publish";

    private final Optional<PublishScheduler> scheduler;
    private final Messenger messenger;

    /** @param scheduler what publishes the prices; empty when publishing is off */
    public WikiPublishCommand(Optional<PublishScheduler> scheduler, Messenger messenger) {
        this.scheduler = scheduler;
        this.messenger = messenger;
    }

    @Override
    public String name() {
        return "publish";
    }

    @Override
    public String permission() {
        return PERMISSION;
    }

    @Override
    public String usage() {
        return "";
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (scheduler.isEmpty()) {
            messenger.send(sender, "wiki.disabled");
            return;
        }
        messenger.send(sender, "wiki.publishing");
        scheduler.get().publishNow(result -> reply(sender, result));
    }

    private void reply(CommandSender sender, PublishResult result) {
        var sent = Placeholder.unparsed("sent", String.valueOf(result.sent()));
        var upToDate = Placeholder.unparsed("up_to_date", String.valueOf(result.upToDate()));
        switch (result.outcome()) {
            case PUBLISHED -> messenger.send(sender, "wiki.published", sent, upToDate);
            case UP_TO_DATE -> messenger.send(sender, "wiki.up-to-date", upToDate);
            case NO_PRICES -> messenger.send(sender, "wiki.no-prices");
            case FAILED -> messenger.send(sender, "wiki.failed", sent, Placeholder.unparsed("problem", result.problem()));
        }
    }
}
