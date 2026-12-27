package org.skysongdev.skysongEconomy.messaging;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.CommandSender;

import java.util.Map;

/**
 * Sends prefixed MiniMessage messages to players and the console.
 * <p>
 * New code sends texts from {@code messages.yml} by key with {@link #send}. The older
 * {@code info}, {@code success} and {@code error} methods take the text itself.
 * <p>
 * Values that come from users (material IDs, good types, ...) must be passed as
 * {@link net.kyori.adventure.text.minimessage.tag.resolver.Placeholder#unparsed unparsed placeholders}
 * so they can never inject MiniMessage tags.
 * <p>
 * Every text can use {@code <command>}: the main command as players type it, such as {@code /skyeco}. It comes
 * from the command's one name in the code, so renaming the command never means touching a text.
 */
public final class Messenger {
    private static final String PREFIX = "<dark_gray>[<gold>SkysongEconomy<dark_gray>] <reset>";

    /** The placeholder every text can use for the main command, slash included. */
    public static final String COMMAND_PLACEHOLDER = "command";

    private final MiniMessage miniMessage;
    private final MessageCatalog catalog;
    private final TagResolver command;

    /**
     * @param catalog     the texts of {@code messages.yml}, used by {@link #send} and {@link #render}
     * @param mainCommand the main command as players type it, slash included, such as {@code /skyeco}
     */
    public Messenger(MiniMessage miniMessage, MessageCatalog catalog, String mainCommand) {
        this.miniMessage = miniMessage;
        this.catalog = catalog;
        this.command = Placeholder.unparsed(COMMAND_PLACEHOLDER, mainCommand);
    }

    /**
     * Sends the {@code messages.yml} text {@code key}, after the configured prefix.
     *
     * @param placeholders values for the text's {@code <name>} placeholders; use unparsed ones for user input
     */
    public void send(CommandSender recipient, String key, TagResolver... placeholders) {
        recipient.sendMessage(deserialize(catalog.text(MessageCatalog.PREFIX) + catalog.text(key), placeholders));
    }

    /** Sends the message of a refused action, with its placeholders as unparsed text. */
    public void send(CommandSender recipient, RefusedException refusal) {
        send(recipient, refusal.messageKey(), unparsed(refusal.placeholders()));
    }

    /** Sends a text another plugin wrote, after the configured prefix. */
    public void send(CommandSender recipient, Component message) {
        recipient.sendMessage(miniMessage.deserialize(catalog.text(MessageCatalog.PREFIX)).append(message));
    }

    /** @return the {@code messages.yml} text {@code key} as a component, without the prefix */
    public Component render(String key, TagResolver... placeholders) {
        return deserialize(catalog.text(key), placeholders);
    }

    /** @return the {@code messages.yml} text {@code key} without any formatting, e.g. a word players type */
    public String plainText(String key) {
        return PlainTextComponentSerializer.plainText().serialize(render(key));
    }

    /** @return MiniMessage text that is not in {@code messages.yml}, such as one lore line of a message */
    public Component renderText(String template, TagResolver... placeholders) {
        return deserialize(template, placeholders);
    }

    /** @return one unparsed placeholder per entry, so user-typed values can't inject tags */
    public static TagResolver[] unparsed(Map<String, String> values) {
        return values.entrySet().stream()
                .map(entry -> Placeholder.unparsed(entry.getKey(), entry.getValue()))
                .toArray(TagResolver[]::new);
    }

    /** @return one parsed placeholder per entry; only for MiniMessage that staff wrote, never for player-typed text */
    public static TagResolver[] parsed(Map<String, String> values) {
        return values.entrySet().stream()
                .map(entry -> Placeholder.parsed(entry.getKey(), entry.getValue()))
                .toArray(TagResolver[]::new);
    }

    public void info(CommandSender recipient, String message, TagResolver... placeholders) {
        sendText(recipient, "<gray>" + message, placeholders);
    }

    public void success(CommandSender recipient, String message, TagResolver... placeholders) {
        sendText(recipient, "<green>" + message, placeholders);
    }

    public void error(CommandSender recipient, String message, TagResolver... placeholders) {
        sendText(recipient, "<red>" + message, placeholders);
    }

    private void sendText(CommandSender recipient, String message, TagResolver... placeholders) {
        recipient.sendMessage(deserialize(PREFIX + message, placeholders));
    }

    /** Fills {@code template} with {@code placeholders} and {@code <command>}. */
    private Component deserialize(String template, TagResolver... placeholders) {
        return miniMessage.deserialize(template, TagResolver.resolver(TagResolver.resolver(placeholders), command));
    }
}
