package com.goldshop;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

public class GoldShopPlugin extends JavaPlugin implements Listener {

    private static final int MAX_ITEMS = 10;
    private static final int[] ITEM_SLOTS = {11, 12, 13, 14, 15, 20, 21, 22, 23, 24};
    private static final int BALANCE_SLOT = 4;
    private static final int CLOSE_SLOT = 40;

    private NamespacedKey itemKeyTag;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.itemKeyTag = new NamespacedKey(this, "shop_item_key");
        getServer().getPluginManager().registerEvents(this, this);
    }

    private static class ShopHolder implements InventoryHolder {
        private Inventory inventory;

        @Override
        public @NotNull Inventory getInventory() {
            return inventory;
        }

        public void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }
    }

    private void openShop(Player player) {
        ShopHolder holder = new ShopHolder();
        Component title = Component.text("GOLD SHOP", NamedTextColor.GOLD, TextDecoration.BOLD);
        Inventory gui = Bukkit.createInventory(holder, 45, title);
        holder.setInventory(gui);

        ItemStack blackGlass = createFiller(Material.BLACK_STAINED_GLASS_PANE, Component.empty());
        ItemStack yellowGlass = createFiller(Material.YELLOW_STAINED_GLASS_PANE, Component.empty());
        ItemStack emptySlot = createFiller(Material.GRAY_STAINED_GLASS_PANE,
                Component.text("Empty Slot", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false));

        for (int i = 0; i < 45; i++) {
            gui.setItem(i, blackGlass);
        }

        int[] corners = {0, 8, 36, 44};
        for (int c : corners) {
            gui.setItem(c, yellowGlass);
        }

        for (int slot : ITEM_SLOTS) {
            gui.setItem(slot, emptySlot);
        }

        // Balance indicator at top center
        int totalGold = getTotalGold(player);
        int balBlocks = totalGold / 9;
        int balIngots = totalGold % 9;
        ItemStack balanceItem = new ItemStack(Material.GOLD_BLOCK);
        ItemMeta balMeta = balanceItem.getItemMeta();
        if (balMeta != null) {
            balMeta.displayName(Component.text("Your Gold Balance", NamedTextColor.GOLD, TextDecoration.BOLD)
                    .decoration(TextDecoration.ITALIC, false));
            List<Component> balLore = List.of(
                    Component.text("Total: ", NamedTextColor.GRAY)
                            .append(Component.text(totalGold + " Gold Ingots", NamedTextColor.YELLOW))
                            .decoration(TextDecoration.ITALIC, false),
                    Component.text("(" + balBlocks + " Gold Blocks + " + balIngots + " Ingots)", NamedTextColor.DARK_GRAY)
                            .decoration(TextDecoration.ITALIC, false)
            );
            balMeta.lore(balLore);
            balanceItem.setItemMeta(balMeta);
        }
        gui.setItem(BALANCE_SLOT, balanceItem);

        // Close button at bottom center
        ItemStack closeBtn = new ItemStack(Material.BARRIER);
        ItemMeta closeMeta = closeBtn.getItemMeta();
        if (closeMeta != null) {
            closeMeta.displayName(Component.text("Close Shop", NamedTextColor.RED, TextDecoration.BOLD)
                    .decoration(TextDecoration.ITALIC, false));
            closeBtn.setItemMeta(closeMeta);
        }
        gui.setItem(CLOSE_SLOT, closeBtn);

        // Populate up to 10 shop items
        ConfigurationSection section = getConfig().getConfigurationSection("items");
        if (section != null) {
            int index = 0;
            for (String key : section.getKeys(false)) {
                if (index >= MAX_ITEMS) break;
                ItemStack displayItem = loadItemStack(key);
                if (displayItem == null) continue;

                int price = section.getInt(key + ".price", 0);
                int blocks = price / 9;
                int ingots = price % 9;

                ItemMeta meta = displayItem.getItemMeta();
                if (meta != null) {
                    if (!meta.hasDisplayName()) {
                        meta.displayName(Component.text(key.toUpperCase(), NamedTextColor.AQUA, TextDecoration.BOLD)
                                .decoration(TextDecoration.ITALIC, false));
                    }

                    List<Component> lore = meta.hasLore() && meta.lore() != null
                            ? new ArrayList<>(meta.lore())
                            : new ArrayList<>();
                    lore.add(Component.empty());
                    lore.add(Component.text("Price: ", NamedTextColor.GRAY)
                            .append(Component.text(price + " Gold Ingots", NamedTextColor.GOLD, TextDecoration.BOLD))
                            .decoration(TextDecoration.ITALIC, false));
                    if (blocks > 0) {
                        lore.add(Component.text("or " + blocks + " Gold Blocks" + (ingots > 0 ? " + " + ingots + " Ingots" : ""),
                                NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false));
                    }
                    lore.add(Component.empty());
                    boolean canAfford = totalGold >= price;
                    lore.add(canAfford
                            ? Component.text("> Click to buy!", NamedTextColor.GREEN, TextDecoration.BOLD).decoration(TextDecoration.ITALIC, false)
                            : Component.text("x Not enough gold!", NamedTextColor.RED).decoration(TextDecoration.ITALIC, false));

                    meta.lore(lore);
                    meta.getPersistentDataContainer().set(itemKeyTag, PersistentDataType.STRING, key);
                    displayItem.setItemMeta(meta);
                }
                gui.setItem(ITEM_SLOTS[index++], displayItem);
            }
        }

        player.openInventory(gui);
    }

    private ItemStack createFiller(Material material, Component name) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(name);
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack loadItemStack(String key) {
        String path = "items." + key;
        if (getConfig().isItemStack(path + ".item")) {
            ItemStack saved = getConfig().getItemStack(path + ".item");
            if (saved != null) {
                ItemStack clone = saved.clone();
                clone.setAmount(1);
                return clone;
            }
        }
        String matName = getConfig().getString(path + ".material", "");
        Material mat = Material.matchMaterial(matName);
        return mat != null ? new ItemStack(mat, 1) : null;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof ShopHolder)) return;
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getRawSlot() >= 45 || event.getRawSlot() < 0) return;

        if (event.getRawSlot() == CLOSE_SLOT) {
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1f, 1f);
            player.closeInventory();
            return;
        }

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.AIR || !clicked.hasItemMeta()) return;

        String key = clicked.getItemMeta().getPersistentDataContainer().get(itemKeyTag, PersistentDataType.STRING);
        if (key == null || !getConfig().contains("items." + key)) return;

        int price = getConfig().getInt("items." + key + ".price");
        ItemStack reward = loadItemStack(key);
        if (reward == null) return;

        int totalGold = getTotalGold(player);
        if (totalGold < price) {
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            player.sendMessage(Component.text("You don't have enough Gold! Need " + price + " Gold Ingots (You have " + totalGold + ").", NamedTextColor.RED));
            return;
        }

        if (player.getInventory().firstEmpty() == -1) {
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            player.sendMessage(Component.text("Your inventory is full! Please leave at least 1 empty slot.", NamedTextColor.RED));
            return;
        }

        deductGold(player, price, totalGold);
        player.getInventory().addItem(reward);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.2f);
        player.sendMessage(Component.text("Purchased " + key.toUpperCase() + " for " + price + " Gold!", NamedTextColor.GREEN));
        openShop(player);
    }

    private int getTotalGold(Player player) {
        int total = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (item == null) continue;
            if (item.getType() == Material.GOLD_INGOT) {
                total += item.getAmount();
            } else if (item.getType() == Material.GOLD_BLOCK) {
                total += item.getAmount() * 9;
            }
        }
        return total;
    }

    private void deductGold(Player player, int price, int totalGold) {
        for (int i = 0; i < player.getInventory().getSize(); i++) {
            ItemStack item = player.getInventory().getItem(i);
            if (item != null && (item.getType() == Material.GOLD_INGOT || item.getType() == Material.GOLD_BLOCK)) {
                player.getInventory().setItem(i, null);
            }
        }
        int remaining = totalGold - price;
        int blocks = remaining / 9;
        int ingots = remaining % 9;

        if (blocks > 0) giveOrDrop(player, new ItemStack(Material.GOLD_BLOCK, blocks));
        if (ingots > 0) giveOrDrop(player, new ItemStack(Material.GOLD_INGOT, ingots));
    }

    private void giveOrDrop(Player player, ItemStack stack) {
        HashMap<Integer, ItemStack> overflow = player.getInventory().addItem(stack);
        for (ItemStack left : overflow.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), left);
        }
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use this command.");
            return true;
        }

        if (args.length == 0) {
            openShop(player);
            return true;
        }

        if (!player.hasPermission("goldshop.admin")) {
            player.sendMessage(Component.text("Only OP can use this command!", NamedTextColor.RED));
            return true;
        }

        String sub = args[0].toLowerCase();
        switch (sub) {
            case "add" -> {
                if (args.length < 3) {
                    player.sendMessage(Component.text("Usage: /shop add <name> <gold_price> (hold item in hand)", NamedTextColor.YELLOW));
                    return true;
                }
                ConfigurationSection section = getConfig().getConfigurationSection("items");
                String name = args[1].toLowerCase();
                if (section != null && !section.contains(name) && section.getKeys(false).size() >= MAX_ITEMS) {
                    player.sendMessage(Component.text("Shop is full (max 10 items)! Remove an old item first using /shop remove <name>.", NamedTextColor.RED));
                    return true;
                }
                ItemStack hand = player.getInventory().getItemInMainHand();
                if (hand.getType() == Material.AIR) {
                    player.sendMessage(Component.text("Please hold the item you want to sell in your main hand!", NamedTextColor.RED));
                    return true;
                }
                try {
                    int price = Integer.parseInt(args[2]);
                    if (price <= 0) throw new NumberFormatException();

                    ItemStack toSave = hand.clone();
                    toSave.setAmount(1);
                    getConfig().set("items." + name + ".item", toSave);
                    getConfig().set("items." + name + ".material", hand.getType().name());
                    getConfig().set("items." + name + ".price", price);
                    saveConfig();
                    player.sendMessage(Component.text("Added " + name + " for " + price + " Gold to the shop!", NamedTextColor.GREEN));
                } catch (NumberFormatException e) {
                    player.sendMessage(Component.text("Price must be a positive number!", NamedTextColor.RED));
                }
            }
            case "remove" -> {
                if (args.length < 2) {
                    player.sendMessage(Component.text("Usage: /shop remove <name>", NamedTextColor.YELLOW));
                    return true;
                }
                String name = args[1].toLowerCase();
                if (!getConfig().contains("items." + name)) {
                    player.sendMessage(Component.text("Item '" + name + "' not found in the shop!", NamedTextColor.RED));
                    return true;
                }
                getConfig().set("items." + name, null);
                saveConfig();
                player.sendMessage(Component.text("Removed " + name + " from the shop!", NamedTextColor.GREEN));
            }
            case "setprice" -> {
                if (args.length < 3) {
                    player.sendMessage(Component.text("Usage: /shop setprice <name> <new_price>", NamedTextColor.YELLOW));
                    return true;
                }
                String name = args[1].toLowerCase();
                if (!getConfig().contains("items." + name)) {
                    player.sendMessage(Component.text("Item '" + name + "' not found in the shop!", NamedTextColor.RED));
                    return true;
                }
                try {
                    int price = Integer.parseInt(args[2]);
                    if (price <= 0) throw new NumberFormatException();
                    getConfig().set("items." + name + ".price", price);
                    saveConfig();
                    player.sendMessage(Component.text("Updated price of " + name + " to " + price + " Gold!", NamedTextColor.GREEN));
                } catch (NumberFormatException e) {
                    player.sendMessage(Component.text("Price must be a positive number!", NamedTextColor.RED));
                }
            }
            default -> player.sendMessage(Component.text("Usage: /shop [add|remove|setprice]", NamedTextColor.YELLOW));
        }
        return true;
    }
}
