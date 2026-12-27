package org.skysongdev.skysongEconomy.commands.claim;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;
import org.skysongdev.skysongEconomy.character.CharacterDirectory;
import org.skysongdev.skysongEconomy.character.CharacterRef;
import org.skysongdev.skysongEconomy.claims.ClaimGateway;
import org.skysongdev.skysongEconomy.claims.ClaimListing;
import org.skysongdev.skysongEconomy.claims.ClaimPricing;
import org.skysongdev.skysongEconomy.claims.ClaimSales;
import org.skysongdev.skysongEconomy.claims.ClaimView;
import org.skysongdev.skysongEconomy.gui.claim.ClaimBuyScreens;
import org.skysongdev.skysongEconomy.messaging.Messenger;
import org.skysongdev.skysongEconomy.messaging.RefusedException;
import org.skysongdev.skysongEconomy.money.Wallet;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Function;

/** What the /skyeco claim commands share: the services, and turning amounts and Claims into message placeholders. */
final class ClaimCommandSupport {
    final ClaimSales sales;
    final ClaimPricing pricing;
    final ClaimGateway claims;
    final Wallet wallet;
    final Messenger messenger;
    /** The buying confirmation, or {@code null} when menus are off because businesses are disabled. */
    final @Nullable ClaimBuyScreens buying;
    final Function<Location, Optional<ClaimView>> claimAt;
    final CharacterDirectory characters;
    final BiConsumer<ClaimListing, BigDecimal> listed;

    ClaimCommandSupport(ClaimCommand.Services services) {
        this.sales = services.sales();
        this.pricing = services.pricing();
        this.claims = services.claims();
        this.wallet = services.wallet();
        this.messenger = services.messenger();
        this.buying = services.buying();
        this.claimAt = services.claimAt();
        this.characters = services.characters();
        this.listed = services.listed();
    }

    /** @return whether the sender is staff, who may sell and take off sale any Claim for the server */
    static boolean isStaff(CommandSender sender) {
        return sender.hasPermission(ClaimCommand.ADMIN);
    }

    /** @return the character the player is playing, empty for the console or a player without one */
    Optional<CharacterRef> character(CommandSender sender) {
        return sender instanceof Player player ? characters.active(player.getUniqueId()) : Optional.empty();
    }

    /** @return the ids of the Claims the sender's character owns that start with what was typed */
    List<String> ownedIds(CommandSender sender, String typed) {
        String lower = typed.toLowerCase(Locale.ROOT);
        return character(sender).map(owner -> claims.all().stream().filter(claim -> claim.isOwnedBy(owner))
                .map(ClaimView::id).filter(id -> id.startsWith(lower)).sorted().toList()).orElse(List.of());
    }

    /** @return {@code <claim>}: the Claim's id */
    static TagResolver claim(String claimId) {
        return Placeholder.unparsed("claim", claimId);
    }

    /** @return {@code <price>}: the amount as players read it, such as {@code 2,000 Pouches} */
    TagResolver price(BigDecimal amount) {
        return Placeholder.unparsed("price", wallet.format(amount));
    }

    /** Shows why something was refused. */
    void refuse(CommandSender sender, RefusedException refusal) {
        messenger.send(sender, refusal);
    }

    /** @return the words from {@code from} on, joined by spaces, such as a price expression typed with spaces */
    static String join(String[] args, int from) {
        return String.join(" ", Arrays.copyOfRange(args, from, args.length));
    }

    /** @return the ids of the Claims that start with what was typed, for tab completion */
    List<String> claimIds(String typed) {
        String lower = typed.toLowerCase(Locale.ROOT);
        return claims.all().stream().map(ClaimView::id).filter(id -> id.startsWith(lower)).sorted().toList();
    }

    /** @return the ids of the Claims SkysongEconomy has on sale that start with what was typed */
    List<String> listedIds(String typed) {
        String lower = typed.toLowerCase(Locale.ROOT);
        return sales.listed().stream().map(ClaimView::id).filter(id -> id.startsWith(lower)).sorted().toList();
    }
}
