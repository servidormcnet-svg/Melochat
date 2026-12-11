
package com.meloncraft.melonchat;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MelonChat extends JavaPlugin implements Listener {

    private static final Pattern LEGACY =
        Pattern.compile("&([0-9a-fk-or])", Pattern.CASE_INSENSITIVE);

    private static final Pattern HEX =
        Pattern.compile("&#([A-Fa-f0-9]{6})");

    private static final Map<Character, String> COLORS = Map.ofEntries(
        Map.entry('0', "<black>"),
        Map.entry('1', "<dark_blue>"),
        Map.entry('2', "<dark_green>"),
        Map.entry('3', "<dark_aqua>"),
        Map.entry('4', "<dark_red>"),
        Map.entry('5', "<dark_purple>"),
        Map.entry('6', "<gold>"),
        Map.entry('7', "<gray>"),
        Map.entry('8', "<dark_gray>"),
        Map.entry('9', "<blue>"),
        Map.entry('a', "<green>"),
        Map.entry('b', "<aqua>"),
        Map.entry('c', "<red>"),
        Map.entry('d', "<light_purple>"),
        Map.entry('e', "<yellow>"),
        Map.entry('f', "<white>"),
        Map.entry('k', "<obfuscated>"),
        Map.entry('l', "<bold>"),
        Map.entry('m', "<strikethrough>"),
        Map.entry('n', "<underlined>"),
        Map.entry('o', "<italic>"),
        Map.entry('r', "<reset>")
    );

    @Override
public void onEnable() {
    saveDefaultConfig();

    if (!Bukkit.getPluginManager()
            .isPluginEnabled("UltimateClans")) {
        getLogger().severe(
            "UltimateClans no está instalado."
        );
        Bukkit.getPluginManager().disablePlugin(this);
        return;
    }

    getLogger().info(
        "Integración con UltimateClans activada."
    );

    Bukkit.getPluginManager().registerEvents(this, this);

    getLogger().info("MelonChat activado correctamente.");
}

    @EventHandler
    public void onChat(AsyncChatEvent event) {

        Player player = event.getPlayer();

        String display = getConfig().getString(
            "display", "{displayName}"
        );

        String format = getConfig().getString(
            "message-format", " &8» &f{message}"
        );

        String marker = "MELONCHAT_MESSAGE_MARKER";

        String template = display + format;

        template = template
            .replace("{prefix}", luckPermsMeta(player, "prefix"))
            .replace("{suffix}", luckPermsMeta(player, "suffix"))
            .replace("{name}", player.getName())
            .replace("{displayname}", player.getName())
            .replace("{displayName}", player.getName())
            .replace("{world}", player.getWorld().getName())
            .replace("{message}", marker);

        template = applyPlaceholders(player, template);

        String[] parts = template.split(
            Pattern.quote(marker), -1
        );

        Component before = colorize(parts[0]);

        Component after = parts.length > 1
            ? colorize(parts[1])
            : Component.empty();
        
        String messageColor = getMessageColor(player);

event.renderer((source, displayName, message, viewer) -> {
    String texto = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
            .plainText()
            .serialize(message);

    return before.append(colorize(messageColor + texto)).append(after);
});
        
    private String applyPlaceholders(Player player, String text) {
    if (text == null || text.isEmpty()) {
        return text;
    }

    if (!Bukkit.getPluginManager()
            .isPluginEnabled("PlaceholderAPI")) {
        return text;
    }

    try {
        return me.clip.placeholderapi.PlaceholderAPI
            .setPlaceholders(player, text);

    } catch (Exception e) {
        getLogger().warning(
            "Error procesando variables: " + e.getMessage()
        );
        return text;
    }
}

    private String luckPermsMeta(Player player, String key) {

        try {
            Class<?> provider = Class.forName(
                "net.luckperms.api.LuckPermsProvider"
            );

            Object api = provider.getMethod("get").invoke(null);

            Object adapter = api.getClass()
                .getMethod("getPlayerAdapter", Class.class)
                .invoke(api, Player.class);

            Object user = adapter.getClass()
                .getMethod("getUser", Object.class)
                .invoke(adapter, player);

            if (user == null) return "";

            Object cached = user.getClass()
                .getMethod("getCachedData")
                .invoke(user);

            Object meta = cached.getClass()
                .getMethod("getMetaData")
                .invoke(cached);

            Object result = meta.getClass()
                .getMethod(key)
                .invoke(meta);

            return result == null ? "" : result.toString();

        } catch (Exception e) {
            return "";
        }
    }
    private String getMessageColor(Player player) {
    try {
        LuckPerms luckPerms = LuckPermsProvider.get();

        String group = luckPerms
                .getPlayerAdapter(Player.class)
                .getUser(player)
                .getPrimaryGroup();

        String path = "rank-colors." + group.toLowerCase(Locale.ROOT);

        return getConfig().getString(
                path,
                getConfig().getString("rank-colors.default", "&f")
        );

    } catch (Exception e) {
        return getConfig().getString("rank-colors.default", "&f");
    }
    }

    private Component colorize(String input) {

        Matcher hex = HEX.matcher(input);
        StringBuffer hexResult = new StringBuffer();

        while (hex.find()) {
            hex.appendReplacement(
                hexResult,
                Matcher.quoteReplacement(
                    "<#" + hex.group(1) + ">"
                )
            );
        }

        hex.appendTail(hexResult);

        Matcher legacy = LEGACY.matcher(hexResult.toString());
        StringBuffer result = new StringBuffer();

        while (legacy.find()) {
            char code = Character.toLowerCase(
                legacy.group(1).charAt(0)
            );

            legacy.appendReplacement(
                result,
                Matcher.quoteReplacement(
                    COLORS.getOrDefault(code, "")
                )
            );
        }

        legacy.appendTail(result);

        return MiniMessage.miniMessage().deserialize(
            result.toString()
        );
    }

    @Override
    public boolean onCommand(
        CommandSender sender,
        Command command,
        String label,
        String[] args
    ) {

        if (!command.getName().equalsIgnoreCase("melonchat")) {
            return false;
        }

        if (!sender.hasPermission("melonchat.admin")) {
            sender.sendMessage(colorize("&cNo tienes permiso."));
            return true;
        }

        if (args.length == 1 &&
            args[0].equalsIgnoreCase("reload")) {

            reloadConfig();

            sender.sendMessage(
                colorize("&aMelonChat se ha recargado correctamente.")
            );

            return true;
        }

        sender.sendMessage(colorize("&eUsa: /melonchat reload"));
        return true;
    }
          }
              
