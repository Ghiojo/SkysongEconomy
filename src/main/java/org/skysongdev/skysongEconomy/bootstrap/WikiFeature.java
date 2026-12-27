package org.skysongdev.skysongEconomy.bootstrap;

import org.bukkit.plugin.java.JavaPlugin;
import org.skysongdev.skysongEconomy.commands.CommandGroup;
import org.skysongdev.skysongEconomy.commands.SubCommand;
import org.skysongdev.skysongEconomy.commands.wiki.WikiPublishCommand;
import org.skysongdev.skysongEconomy.config.ConfigException;
import org.skysongdev.skysongEconomy.config.YamlFiles;
import org.skysongdev.skysongEconomy.messaging.Messenger;
import org.skysongdev.skysongEconomy.prices.PriceDatabase;
import org.skysongdev.skysongEconomy.prices.PriceSettings;
import org.skysongdev.skysongEconomy.wiki.ExecutorWorker;
import org.skysongdev.skysongEconomy.wiki.GitHubContents;
import org.skysongdev.skysongEconomy.wiki.PriceSnapshot;
import org.skysongdev.skysongEconomy.wiki.PublishScheduler;
import org.skysongdev.skysongEconomy.wiki.WikiPriceSettings;
import org.skysongdev.skysongEconomy.wiki.WikiPublisher;

import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Wiki prices: {@code wiki-prices.yml}, and publishing every base value to GitHub a while after
 * each price change and once after start-up, or by hand with {@code /skyeco wiki publish}. Off unless
 * the file turns it on.
 */
public final class WikiFeature implements AutoCloseable {
    private final Optional<PublishScheduler> scheduler;
    private final SubCommand command;

    private WikiFeature(Optional<PublishScheduler> scheduler, Messenger messenger) {
        this.scheduler = scheduler;
        // Registered while publishing is off too, so staff are told it is off.
        this.command = new CommandGroup("wiki", null, messenger).register(new WikiPublishCommand(scheduler, messenger));
    }

    /**
     * Reads {@code wiki-prices.yml} and, when publishing is on, follows the price database. A broken
     * file keeps publishing off; the rest of the plugin runs as usual.
     */
    public static WikiFeature start(JavaPlugin plugin, YamlFiles configFiles, PriceDatabase prices,
                                    PriceSettings priceSettings, Messenger messenger) {
        Logger logger = plugin.getLogger();
        WikiPriceSettings settings;
        try {
            settings = WikiPriceSettings.parse(configFiles.load(WikiPriceSettings.FILE), System::getenv);
        } catch (ConfigException e) {
            logger.severe("Wiki prices are not published until " + WikiPriceSettings.FILE + " is fixed: " + e.getMessage());
            return new WikiFeature(Optional.empty(), messenger);
        }
        if (!settings.enabled()) {
            logger.info("Wiki prices are not published (off in " + WikiPriceSettings.FILE + ")");
            return new WikiFeature(Optional.empty(), messenger);
        }
        WikiPublisher publisher = new WikiPublisher(new GitHubContents(GitHubContents.GITHUB_API, settings),
                logger::warning);
        PublishScheduler scheduler = new PublishScheduler(settings.publishDelay(),
                () -> PriceSnapshot.of(prices, priceSettings), publisher,
                task -> plugin.getServer().getScheduler().runTask(plugin, task),
                new ExecutorWorker("SkysongEconomy wiki prices", logger), logger);
        prices.addListener(scheduler::changed);
        // Once after start-up, so the wiki catches up with changes made while the plugin was off.
        scheduler.changed();
        logger.info("Wiki prices are published to " + settings.repository() + " (" + settings.branch() + ", "
                + settings.folder() + "/) " + settings.publishDelay().toSeconds() + " s after each price change");
        return new WikiFeature(Optional.of(scheduler), messenger);
    }

    /** @return what publishes the prices; empty when publishing is off */
    public Optional<PublishScheduler> scheduler() {
        return scheduler;
    }

    /** @return the {@code /skyeco wiki} command */
    public List<SubCommand> commands() {
        return List.of(command);
    }

    /** Stops publishing, waiting a few seconds at most for a publish in flight. */
    @Override
    public void close() {
        scheduler.ifPresent(PublishScheduler::close);
    }
}
