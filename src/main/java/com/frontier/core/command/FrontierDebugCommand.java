package com.frontier.core.command;

import com.frontier.core.FrontierPlugin;
import com.frontier.core.economy.AccountService;
import com.frontier.core.economy.PlayerAccount;
import com.frontier.core.item.FrontierItem;
import com.frontier.core.item.ItemRegistry;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Debug entrypoint (/frontier debug <seed|item|account|discord|msg|reload>) for < 60s verification.
 */
public final class FrontierDebugCommand implements CommandExecutor, TabCompleter {

    private final FrontierPlugin plugin;

    public FrontierDebugCommand(FrontierPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length < 2 || !args[0].equalsIgnoreCase("debug")) {
            sender.sendMessage(Component.text("Usage: /frontier debug <seed|item|account|discord|msg|reload>", NamedTextColor.YELLOW));
            return true;
        }

        String sub = args[1].toLowerCase();
        switch (sub) {
            case "seed" -> handleSeed(sender);
            case "item" -> handleItem(sender, args);
            case "account" -> handleAccount(sender, args);
            case "discord" -> handleDiscord(sender);
            case "msg" -> handleMsg(sender, args);
            case "reload" -> handleReload(sender);
            default -> sender.sendMessage(plugin.getMessageService().render(
                    "system.unknown_subcommand", Map.of("subcommand", sub)));
        }
        return true;
    }

    private void handleSeed(CommandSender sender) {
        ItemRegistry reg = plugin.getItemRegistry();
        sender.sendMessage(Component.text(
                "[Frontier] Curated Seed loaded: " + reg.getAllItems().size()
                        + " items, " + reg.getContracts().size() + " contracts. SoftDepends: "
                        + plugin.getSoftDepends().summary(),
                NamedTextColor.GREEN
        ));
    }

    private void handleItem(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Run this command as a player to receive the item.", NamedTextColor.RED));
            return;
        }
        if (args.length < 3) {
            sender.sendMessage(Component.text("Usage: /frontier debug item <item_id> [tier]", NamedTextColor.YELLOW));
            return;
        }
        String itemId = args[2];
        Byte tierOverride = null;
        if (args.length >= 4) {
            try {
                tierOverride = Byte.parseByte(args[3]);
            } catch (NumberFormatException ex) {
                sender.sendMessage(Component.text("Invalid tier byte: " + args[3], NamedTextColor.RED));
                return;
            }
        }

        Optional<ItemStack> created = plugin.getItemRegistry().createItemStack(itemId, 1, tierOverride);
        if (created.isEmpty()) {
            sender.sendMessage(Component.text("Unknown frontier:item_id '" + itemId + "'", NamedTextColor.RED));
            return;
        }
        player.getInventory().addItem(created.get());
        FrontierItem def = plugin.getItemRegistry().getById(itemId).orElseThrow();
        sender.sendMessage(Component.text(
                "Granted " + def.displayName() + " (id=" + def.id() + ", weight=" + def.weight() + ", cmd=" + def.customModelData() + ")",
                NamedTextColor.AQUA
        ));
    }

    private void handleAccount(CommandSender sender, String[] args) {
        AccountService accounts = plugin.getAccountService();
        Player target = args.length >= 3 ? Bukkit.getPlayerExact(args[2]) : (sender instanceof Player p ? p : null);
        if (target == null) {
            sender.sendMessage(Component.text("Specify an online player: /frontier debug account <player> [addxu <amount>]", NamedTextColor.YELLOW));
            return;
        }
        if (args.length >= 5 && args[3].equalsIgnoreCase("addxu")) {
            long amt;
            try {
                amt = Long.parseLong(args[4]);
            } catch (NumberFormatException ex) {
                sender.sendMessage(MiniMessage.miniMessage().deserialize("<red>Invalid Xu amount: expected a whole number."));
                return;
            }
            accounts.depositXu(target.getUniqueId(), target.getName(), amt);
        }
        PlayerAccount acc = accounts.getOrLoad(target.getUniqueId(), target.getName());
        sender.sendMessage(Component.text(
                target.getName() + " | Xu: " + acc.getXu() + " | Glory: " + acc.getGlory(),
                NamedTextColor.GOLD
        ));
    }

    private void handleDiscord(CommandSender sender) {
        plugin.getDiscordBot().sendFeedMessage("Phase 0 Debug Ping", "Triggered by " + sender.getName());
        sender.sendMessage(Component.text(
                "Discord Bot mode: " + plugin.getDiscordBot().statusLabel() + " (ping logged/sent).",
                NamedTextColor.GREEN
        ));
    }

    private void handleMsg(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(plugin.getMessageService().render("system.debug_msg_usage"));
            return;
        }
        sender.sendMessage(plugin.getMessageService().render(args[2]));
    }

    private void handleReload(CommandSender sender) {
        plugin.reloadConfig();
        plugin.getMessageService().reload();
        sender.sendMessage(plugin.getMessageService().render(
                "system.reload_success",
                Map.of("count", String.valueOf(plugin.getMessageService().keyCount()))
        ));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            out.add("debug");
        } else if (args.length == 2 && args[0].equalsIgnoreCase("debug")) {
            out.addAll(List.of("seed", "item", "account", "discord", "msg", "reload"));
        } else if (args.length == 3 && args[0].equalsIgnoreCase("debug") && args[1].equalsIgnoreCase("item")) {
            String prefix = args[2].toLowerCase();
            for (FrontierItem item : plugin.getItemRegistry().getAllItems()) {
                if (item.id().startsWith(prefix)) {
                    out.add(item.id());
                }
            }
        } else if (args.length == 3 && args[0].equalsIgnoreCase("debug") && args[1].equalsIgnoreCase("msg")) {
            String prefix = args[2].toLowerCase();
            for (String key : plugin.getMessageService().keys()) {
                if (key.startsWith(prefix)) {
                    out.add(key);
                }
            }
        }
        return out;
    }
}
