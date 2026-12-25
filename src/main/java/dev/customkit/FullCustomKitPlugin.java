package dev.customkit;

import ga.strikepractice.StrikePractice;
import ga.strikepractice.battlekit.BattleKit;
import ga.strikepractice.playerkits.PlayerKits;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;
import java.util.stream.Collectors;

public final class FullCustomKitPlugin extends JavaPlugin implements Listener {
    private final Map<UUID, EditorSession> sessions = new HashMap<>();
    private final Map<UUID, String> pendingSearch = new HashMap<>();
    private final Map<UUID, Integer> cataloguePages = new HashMap<>();
    private final List<Material> catalogue = new ArrayList<>();

    private static final String EDITOR_TITLE = ChatColor.DARK_AQUA + "Custom Kit Editor";
    private static final String CATALOGUE_TITLE = ChatColor.DARK_AQUA + "Item Catalogue";
    private static final int[] ARMOR_SLOTS = {36, 37, 38, 39};
    private static final int SAVE_SLOT = 49;
    private static final int BROWSE_SLOT = 45;
    private static final int CLEAR_SLOT = 53;
    private static final int SEARCH_SLOT = 47;
    private static final int PREVIOUS_SLOT = 45;
    private static final int NEXT_SLOT = 53;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        buildCatalogue();
        Bukkit.getPluginManager().registerEvents(this, this);
        getLogger().info("Loaded " + catalogue.size() + " catalogue materials.");
    }

    private void buildCatalogue() {
        boolean hideTechnical = getConfig().getBoolean("hide-technical-items", false);
        for (Material material : Material.values()) {
            if (!material.isItem() || material.isAir()) continue;
            String n = material.name();
            if (hideTechnical && (n.endsWith("_SPAWN_EGG") || n.equals("DEBUG_STICK")
                    || n.equals("KNOWLEDGE_BOOK") || n.equals("COMMAND_BLOCK")
                    || n.equals("CHAIN_COMMAND_BLOCK") || n.equals("REPEATING_COMMAND_BLOCK")
                    || n.equals("STRUCTURE_BLOCK") || n.equals("JIGSAW")
                    || n.equals("BARRIER") || n.equals("LIGHT"))) continue;
            catalogue.add(material);
        }
        catalogue.sort(Comparator.comparing(m -> m.name().toLowerCase(Locale.ROOT)));
    }

    @EventHandler
    public void onCommand(PlayerCommandPreprocessEvent event) {
        String raw = event.getMessage().trim();
        String lower = raw.toLowerCase(Locale.ROOT);
        if (lower.equals("/customkit") || lower.equals("/strikepractice:customkit")) {
            event.setCancelled(true);
            Player player = event.getPlayer();
            if (!player.hasPermission("strikepractice.customkit")
                    && !player.hasPermission("fullcustomkit.use")
                    && !player.isOp()) {
                player.sendMessage(color("&cYou do not have permission to edit your custom kit."));
                return;
            }
            openEditor(player);
        }
        if (pendingSearch.containsKey(event.getPlayer().getUniqueId())
                && lower.startsWith("/")) {
            // A search is collected through chat, not a command.
            return;
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be used in-game.");
            return true;
        }
        if (command.getName().equalsIgnoreCase("fullcustomkit")) {
            openEditor(player);
            return true;
        }
        return false;
    }

    private void openEditor(Player player) {
        EditorSession session = loadSession(player);
        sessions.put(player.getUniqueId(), session);
        Inventory gui = Bukkit.createInventory(player, 54, EDITOR_TITLE);
        ItemStack[] items = session.contents.clone();
        for (int i = 0; i < 36; i++) gui.setItem(i, items[i]);
        for (int i = 0; i < 4; i++) gui.setItem(ARMOR_SLOTS[i], session.armor[i]);
        gui.setItem(BROWSE_SLOT, button(Material.COMPASS, "&bBrowse all items", "&7Open the full item catalogue"));
        gui.setItem(SEARCH_SLOT, button(Material.NAME_TAG, "&eSearch items", "&7Click, then type a material name in chat"));
        gui.setItem(SAVE_SLOT, button(Material.LIME_DYE, "&aSave custom kit", "&7Save it to StrikePractice"));
        gui.setItem(CLEAR_SLOT, button(Material.BARRIER, "&cClear kit", "&7Remove all items and armor"));
        player.openInventory(gui);
    }

    private EditorSession loadSession(Player player) {
        EditorSession current = sessions.get(player.getUniqueId());
        if (current != null) return current;
        EditorSession session = new EditorSession();
        try {
            PlayerKits playerKits = StrikePractice.getAPI().getPlayerKits(player);
            BattleKit custom = playerKits == null ? null : playerKits.getCustomKit();
            if (custom != null) {
                ItemStack[] source = custom.getInv();
                if (source != null) System.arraycopy(source, 0, session.contents, 0,
                        Math.min(36, source.length));
                session.armor[0] = cloneOrNull(custom.getHelmet());
                session.armor[1] = cloneOrNull(custom.getChestplate());
                session.armor[2] = cloneOrNull(custom.getLeggings());
                session.armor[3] = cloneOrNull(custom.getBoots());
            }
        } catch (Throwable error) {
            getLogger().warning("Could not load native custom kit for " + player.getName() + ": " + error.getMessage());
        }
        return session;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        String title = event.getView().getTitle();
        if (title.equals(EDITOR_TITLE)) {
            event.setCancelled(true);
            EditorSession session = sessions.computeIfAbsent(player.getUniqueId(), id -> new EditorSession());
            int slot = event.getRawSlot();
            if (slot < 0 || slot >= 54) return;
            if (slot < 36) {
                if (event.isRightClick() || event.isShiftClick()) {
                    session.contents[slot] = null;
                    openEditor(player);
                }
                return;
            }
            if (slot >= 36 && slot <= 39) {
                if (event.isRightClick() || event.isShiftClick()) {
                    session.armor[slot - 36] = null;
                    openEditor(player);
                }
                return;
            }
            if (slot == BROWSE_SLOT) {
                openCatalogue(player, 0, "");
            } else if (slot == SEARCH_SLOT) {
                pendingSearch.put(player.getUniqueId(), "catalogue");
                player.closeInventory();
                player.sendMessage(color("&eType an item name or material key in chat. Type 'cancel' to stop."));
            } else if (slot == SAVE_SLOT) {
                saveKit(player, session);
            } else if (slot == CLEAR_SLOT) {
                Arrays.fill(session.contents, null);
                Arrays.fill(session.armor, null);
                openEditor(player);
            }
            return;
        }
        if (title.startsWith(CATALOGUE_TITLE)) {
            event.setCancelled(true);
            int slot = event.getRawSlot();
            if (slot < 0 || slot >= 54) return;
            String query = searchFor.getOrDefault(player.getUniqueId(), "");
            int page = cataloguePages.getOrDefault(player.getUniqueId(), 0);
            if (slot == 46) {
                pendingSearch.put(player.getUniqueId(), "catalogue");
                player.closeInventory();
                player.sendMessage(color("&eType an item name or material key in chat. Type 'cancel' to stop."));
                return;
            }
            if (slot == PREVIOUS_SLOT) {
                openCatalogue(player, Math.max(0, page - 1), query);
                return;
            }
            if (slot == NEXT_SLOT) {
                openCatalogue(player, page + 1, query);
                return;
            }
            if (slot == 49) {
                openEditor(player);
                return;
            }
            ItemStack clicked = event.getCurrentItem();
            if (clicked == null || clicked.getType().isAir()) return;
            Material material = clicked.getType();
            EditorSession session = sessions.computeIfAbsent(player.getUniqueId(), id -> new EditorSession());
            String materialName = material.name();
            int armorSlot = armorIndex(materialName);
            if (armorSlot >= 0) {
                session.armor[armorSlot] = new ItemStack(material, 1);
                openCatalogue(player, page, query);
                return;
            }
            int empty = firstEmpty(session.contents);
            if (empty == -1) {
                player.sendMessage(color("&cYour kit inventory is full. Right-click an item to remove it."));
                return;
            }
            session.contents[empty] = new ItemStack(material, 1);
            openCatalogue(player, page, query);
        }
    }

    private final Map<UUID, String> searchFor = new HashMap<>();

    private void openCatalogue(Player player, int page, String query) {
        String q = query.toLowerCase(Locale.ROOT).trim();
        List<Material> filtered = catalogue.stream()
                .filter(m -> q.isEmpty() || m.name().toLowerCase(Locale.ROOT).contains(q))
                .collect(Collectors.toList());
        int perPage = Math.max(9, Math.min(45, getConfig().getInt("items-per-page", 45)));
        int maxPage = Math.max(0, (filtered.size() - 1) / perPage);
        page = Math.min(Math.max(0, page), maxPage);
        cataloguePages.put(player.getUniqueId(), page);
        searchFor.put(player.getUniqueId(), query);
        Inventory gui = Bukkit.createInventory(player, 54, CATALOGUE_TITLE + " (" + (page + 1) + "/" + (maxPage + 1) + ")");
        int start = page * perPage;
        for (int i = 0; i < perPage && start + i < filtered.size(); i++) {
            Material material = filtered.get(start + i);
            gui.setItem(i, new ItemStack(material));
        }
        gui.setItem(PREVIOUS_SLOT, button(Material.ARROW, "&ePrevious page"));
        gui.setItem(49, button(Material.BARRIER, "&cBack to kit editor"));
        gui.setItem(NEXT_SLOT, button(Material.ARROW, "&eNext page"));
        gui.setItem(46, button(Material.NAME_TAG, "&eSearch items", "&7Current search: " + (q.isEmpty() ? "none" : query)));
        player.openInventory(gui);
        if (filtered.isEmpty()) player.sendMessage(color(getConfig().getString("messages.no-items", "&cNo matching items found.")));
    }

    @EventHandler
    public void onInventoryDrag(org.bukkit.event.inventory.InventoryDragEvent event) {
        String title = event.getView().getTitle();
        if (title.equals(EDITOR_TITLE) || title.startsWith(CATALOGUE_TITLE)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getView().getTitle().equals(EDITOR_TITLE) || event.getView().getTitle().startsWith(CATALOGUE_TITLE)) {
            // Session is intentionally kept in memory until saved or player quits.
        }
    }

    @EventHandler
    public void onChat(org.bukkit.event.player.AsyncPlayerChatEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        if (!pendingSearch.containsKey(id)) return;
        event.setCancelled(true);
        String query = event.getMessage().trim();
        pendingSearch.remove(id);
        Bukkit.getScheduler().runTask(this, () -> {
            if (query.equalsIgnoreCase("cancel")) {
                openEditor(event.getPlayer());
            } else {
                openCatalogue(event.getPlayer(), 0, query);
            }
        });
    }

    private void saveKit(Player player, EditorSession session) {
        try {
            BattleKit kit = BattleKit.createKit("customkit");
            if (kit == null) throw new IllegalStateException("StrikePractice did not create a BattleKit.");
            kit.setName("Custom Kit");
            kit.setIcon(new ItemStack(Material.RECOVERY_COMPASS));
            kit.setInventory(Arrays.asList(session.contents.clone()));
            kit.setHelmet(cloneOrNull(session.armor[0]));
            kit.setChestplate(cloneOrNull(session.armor[1]));
            kit.setLeggings(cloneOrNull(session.armor[2]));
            kit.setBoots(cloneOrNull(session.armor[3]));
            kit.setEditable(true);
            PlayerKits playerKits = StrikePractice.getAPI().getPlayerKits(player);
            if (playerKits == null) throw new IllegalStateException("StrikePractice PlayerKits API returned null.");
            playerKits.setCustomKit(kit);
            playerKits.savePlayerKitsToFile();
            player.sendMessage(color(getConfig().getString("messages.prefix", "&8[&bCustomKit&8] ")
                    + getConfig().getString("messages.saved", "&aYour kit has been saved.")));
            player.closeInventory();
        } catch (Throwable error) {
            getLogger().severe("Failed to save custom kit for " + player.getName());
            error.printStackTrace();
            player.sendMessage(color("&cCould not save your kit. Check console for the error."));
        }
    }

    private int armorIndex(String material) {
        if (material.endsWith("_HELMET") || material.equals("TURTLE_HELMET")) return 0;
        if (material.endsWith("_CHESTPLATE") || material.equals("ELYTRA")) return 1;
        if (material.endsWith("_LEGGINGS")) return 2;
        if (material.endsWith("_BOOTS")) return 3;
        return -1;
    }

    private int firstEmpty(ItemStack[] contents) {
        for (int i = 0; i < contents.length; i++) if (contents[i] == null || contents[i].getType().isAir()) return i;
        return -1;
    }

    private ItemStack button(Material material, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(color(name));
        if (lore.length > 0) meta.setLore(Arrays.stream(lore).map(this::color).toList());
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack cloneOrNull(ItemStack item) {
        return item == null || item.getType().isAir() ? null : item.clone();
    }

    private String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text == null ? "" : text);
    }

    private static final class EditorSession {
        private final ItemStack[] contents = new ItemStack[36];
        private final ItemStack[] armor = new ItemStack[4];
    }
}
