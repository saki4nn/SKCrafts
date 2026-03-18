package saki4.skcrafts;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.DyeColor;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Banner;
import org.bukkit.block.banner.Pattern;
import org.bukkit.block.banner.PatternType;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.lang.reflect.Field;
import java.util.*;

public class SKCrafts extends JavaPlugin implements Listener, CommandExecutor {

    private final String PLUS_HEAD = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNzQzOGQwOGJkMDQwNWMwNWY0N2VhODZkNjY2NDM0MzRmZGQyZThjNDZmZjFlNmY4ODJiYjliZjg5MWM3ZDNhNSJ9fX0=";
    private final String RECIPE_HEAD = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvY2U3ZDhjMjQyZDJlNGY4MDI4ZjkzMGJlNzZmMzUwMTRiMjFiNTI1NTIwOGIxYzA0MTgxYjI1NzQxMzFiNzVhIn19fQ==";
    private final String ARTIFACT_TEXTURE = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvM2JiNjEyZWI0OTVlZGUyYzVjYTUxNzhkMmQxZWNmMWNhNWEyNTVkMjVkZmMzYzI1NGJjNDdmNjg0ODc5MWQ4In19fQ==";

    private final List<Integer> CRAFT_SLOTS = Arrays.asList(10, 11, 12, 19, 20, 21, 28, 29, 30);
    private final int RESULT_SLOT = 24;
    private final int SAVE_SLOT = 17;
    private final int CANCEL_SLOT = 35;

    private final List<Integer> CONTENT_SLOTS = Arrays.asList(
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    );

    private final List<Integer> CAT_RECIPE_SLOTS = new ArrayList<>();
    private NamespacedKey recipeIdKey;
    private final Map<UUID, String> awaitingChat = new HashMap<>();
    private final Set<UUID> currentlyCrafting = new HashSet<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        recipeIdKey = new NamespacedKey(this, "recipe_id");
        getServer().getPluginManager().registerEvents(this, this);
        if (getCommand("skcraft") != null) getCommand("skcraft").setExecutor(this);
        if (getCommand("crafts") != null) getCommand("crafts").setExecutor(this);
        loadAllRecipes();

        CAT_RECIPE_SLOTS.clear();
        CAT_RECIPE_SLOTS.addAll(CONTENT_SLOTS);
    }

    private String getMsg(String path) {
        String message = getConfig().getString("messages." + path, "&cСообщение не найдено: " + path);
        return ChatColor.translateAlternateColorCodes('&', message);
    }

    private void loadAllRecipes() {
        if (getConfig().getConfigurationSection("recipes") == null) return;
        for (String key : getConfig().getConfigurationSection("recipes").getKeys(false)) {
            registerRecipe(key);
        }
    }

    public void registerRecipe(String id) {
        String path = "recipes." + id;
        ItemStack result = getConfig().getItemStack(path + ".result");
        if (result == null || result.getType() == Material.AIR) return;

        NamespacedKey nsKey = new NamespacedKey(this, id.toLowerCase());
        Bukkit.removeRecipe(nsKey);

        ShapedRecipe recipe = new ShapedRecipe(nsKey, result);
        recipe.shape("ABC", "DEF", "GHI");
        char[] chars = {'A', 'B', 'C', 'D', 'E', 'F', 'G', 'H', 'I'};

        boolean hasIngredients = false;
        for (int i = 0; i < 9; i++) {
            ItemStack item = getConfig().getItemStack(path + ".matrix." + i);
            if (item != null && item.getType() != Material.AIR) {
                recipe.setIngredient(chars[i], new RecipeChoice.ExactChoice(item));
                hasIngredients = true;
            } else {
                recipe.setIngredient(chars[i], Material.AIR);
            }
        }
        if (hasIngredients) Bukkit.addRecipe(recipe);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) return true;
        if (command.getName().equalsIgnoreCase("skcraft")) {
            if (player.hasPermission("skcrafts.admin")) openAdminMainGUI(player, 0);
            else player.sendMessage(getMsg("no_permission"));
        } else if (command.getName().equalsIgnoreCase("crafts")) {
            openCategoriesGUI(player);
        }
        return true;
    }

    private void openAdminMainGUI(Player player, int page) {
        Inventory inv = Bukkit.createInventory(null, 54, "§8SKCraft: Рецепты | Стр. " + (page + 1));
        ItemStack greenGlass = createItem(Material.GREEN_STAINED_GLASS_PANE, " ");

        int[] greenSlots = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 17, 18, 26, 27, 35, 36, 44, 45, 46, 47, 48, 50, 51, 52, 53};
        for (int slot : greenSlots) {
            if (slot < inv.getSize()) inv.setItem(slot, greenGlass);
        }

        inv.setItem(49, createHead(PLUS_HEAD, "§aДобавить крафт"));

        ConfigurationSection recipeSec = getConfig().getConfigurationSection("recipes");
        if (recipeSec != null) {
            List<String> keys = new ArrayList<>(recipeSec.getKeys(false));
            int itemsPerPage = CONTENT_SLOTS.size();
            int start = page * itemsPerPage;
            int end = Math.min(start + itemsPerPage, keys.size());

            for (int i = start; i < end; i++) {
                String key = keys.get(i);
                String displayName = getConfig().getString("recipes." + key + ".name", key);
                int time = getConfig().getInt("recipes." + key + ".time", 3);
                String category = getConfig().getString("recipes." + key + ".category", "Материалы");
                int customSlot = getConfig().getInt("recipes." + key + ".slot", -1);
                int customPage = getConfig().getInt("recipes." + key + ".page", 0);

                ItemStack icon = createHead(RECIPE_HEAD, "§e" + displayName);
                ItemMeta meta = icon.getItemMeta();
                if (meta != null) {
                    meta.setLore(Arrays.asList(
                            "§7ID: §f" + key,
                            "§7Категория: §f" + category,
                            "§7Время: §f" + time + " сек.",
                            "§7Слот в меню: §f" + (customSlot == -1 ? "Авто" : customSlot),
                            "§7Страница в меню: §f" + (customPage + 1),
                            "",
                            "§eЛКМ §7- Изменить крафт",
                            "§eПКМ §7- Изменить название",
                            "§eShift + ЛКМ §7- Категория",
                            "§bC (Middle Click) §7- Выбрать слот",
                            "§bShift+C (Middle Click) §7- Выбрать страницу",
                            "§cQ §7- Удалить"
                    ));
                    meta.getPersistentDataContainer().set(recipeIdKey, PersistentDataType.STRING, key);
                    icon.setItemMeta(meta);
                }
                inv.setItem(CONTENT_SLOTS.get(i - start), icon);
            }

            if (page > 0) inv.setItem(47, createItem(Material.ARROW, "§eПредыдущая страница"));
            if (end < keys.size()) inv.setItem(51, createItem(Material.ARROW, "§eСледующая страница"));
        }
        player.openInventory(inv);
    }

    private void openEditGUI(Player player, String recipeId) {
        Inventory inv = Bukkit.createInventory(null, 45, "§8Редактор: " + recipeId);
        fillEditorBackground(inv, true);
        String path = "recipes." + recipeId;
        if (getConfig().contains(path)) {
            for (int i = 0; i < 9; i++) inv.setItem(CRAFT_SLOTS.get(i), getConfig().getItemStack(path + ".matrix." + i));
            inv.setItem(RESULT_SLOT, getConfig().getItemStack(path + ".result"));
        }
        player.openInventory(inv);
    }

    private void openCategoriesGUI(Player player) {
        Inventory inv = Bukkit.createInventory(null, 45, "§8Категории");
        fillCategoriesBackground(inv);
        populateCategories(inv);
        player.openInventory(inv);
    }

    private void openSelectCategoryGUI(Player player, String recipeId) {
        Inventory inv = Bukkit.createInventory(null, 45, "§8Выбор кат: " + recipeId);
        fillCategoriesBackground(inv);
        populateCategories(inv);
        player.openInventory(inv);
    }

    private void fillCategoriesBackground(Inventory inv) {
        ItemStack greenGlass = createItem(Material.GREEN_STAINED_GLASS_PANE, " ");
        int[] greenSlots = {0, 1, 7, 8, 9, 17, 27, 35, 36, 37, 43, 44};
        for (int slot : greenSlots) inv.setItem(slot, greenGlass);
    }

    private void populateCategories(Inventory inv) {
        ConfigurationSection catSec = getConfig().getConfigurationSection("categories");
        if (catSec != null) {
            for (String key : catSec.getKeys(false)) {
                int slot = catSec.getInt(key + ".slot");
                String matStr = catSec.getString(key + ".material");
                String name = catSec.getString(key + ".name");

                ItemStack item;
                if ("ARTIFACT_HEAD".equalsIgnoreCase(matStr)) {
                    item = createHead(ARTIFACT_TEXTURE, ChatColor.translateAlternateColorCodes('&', name));
                } else if ("CUSTOM_SHIELD".equalsIgnoreCase(matStr)) {
                    item = createCategoryShield(name);
                } else {
                    item = createItem(Material.valueOf(matStr), name);
                }

                if (slot < inv.getSize()) inv.setItem(slot, item);
            }
        }
    }

    private ItemStack createCategoryShield(String name) {
        ItemStack shield = new ItemStack(Material.SHIELD);
        BlockStateMeta meta = (BlockStateMeta) shield.getItemMeta();
        if (meta != null) {
            Banner banner = (Banner) meta.getBlockState();
            banner.setBaseColor(DyeColor.WHITE);
            banner.addPattern(new Pattern(DyeColor.BLACK, PatternType.FLOWER));
            banner.update();
            meta.setBlockState(banner);
            meta.setDisplayName(ChatColor.translateAlternateColorCodes('&', name));
            meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_POTION_EFFECTS);
            shield.setItemMeta(meta);
        }
        return shield;
    }

    private void openCategoryRecipesGUI(Player player, String categoryName, int page) {
        Inventory inv = Bukkit.createInventory(null, 54, "§8Категория: " + categoryName + " | Стр. " + (page + 1));

        ItemStack greenGlass = createItem(Material.GREEN_STAINED_GLASS_PANE, " ");
        int[] backgroundSlots = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 17, 18, 26, 27, 35, 36, 44, 45, 46, 47, 51, 52, 53};
        for (int slot : backgroundSlots) inv.setItem(slot, greenGlass);

        inv.setItem(48, createItem(Material.ARROW, "§eПредыдущая страница"));
        inv.setItem(49, createItem(Material.RED_DYE, "§cВернуться назад"));
        inv.setItem(50, createItem(Material.ARROW, "§eСледующая страница"));

        if (getConfig().getConfigurationSection("recipes") != null) {
            for (String key : getConfig().getConfigurationSection("recipes").getKeys(false)) {
                String recipeCat = getConfig().getString("recipes." + key + ".category", "Материалы");
                if (recipeCat.equalsIgnoreCase(ChatColor.stripColor(categoryName))) {

                    int targetPage = getConfig().getInt("recipes." + key + ".page", 0);
                    if (targetPage != page) continue;

                    ItemStack result = getConfig().getItemStack("recipes." + key + ".result");
                    if (result != null) {
                        ItemStack displayItem = result.clone();
                        ItemMeta meta = displayItem.getItemMeta();
                        if(meta != null) {
                            meta.getPersistentDataContainer().set(recipeIdKey, PersistentDataType.STRING, key);
                            meta.setLore(Collections.singletonList("§aНажмите, если хотите увидеть крафт"));
                            displayItem.setItemMeta(meta);
                        }

                        int customSlot = getConfig().getInt("recipes." + key + ".slot", -1);
                        if (customSlot != -1 && customSlot < 54) {
                            inv.setItem(customSlot, displayItem);
                        } else {
                            // Авто-заполнение в свободные слоты CONTENT_SLOTS
                            for (int contentSlot : CONTENT_SLOTS) {
                                if (inv.getItem(contentSlot) == null) {
                                    inv.setItem(contentSlot, displayItem);
                                    break;
                                }
                            }
                        }
                    }
                }
            }
        }
        player.openInventory(inv);
    }

    private void openViewRecipeGUI(Player player, String recipeId) {
        Inventory inv = Bukkit.createInventory(null, 45, "§8Просмотр крафта");
        fillEditorBackground(inv, false);
        String path = "recipes." + recipeId;
        for (int i = 0; i < 9; i++) inv.setItem(CRAFT_SLOTS.get(i), getConfig().getItemStack(path + ".matrix." + i));
        inv.setItem(RESULT_SLOT, getConfig().getItemStack(path + ".result"));
        player.openInventory(inv);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        String title = event.getView().getTitle();
        int slot = event.getRawSlot();

        if (title.startsWith("§8SKCraft: Рецепты")) {
            event.setCancelled(true);
            int page = 0;
            try { page = Integer.parseInt(title.split("Стр. ")[1]) - 1; } catch (Exception ignored) {}

            if (slot == 47 && event.getCurrentItem() != null && event.getCurrentItem().getType() == Material.ARROW) { openAdminMainGUI(player, page - 1); return; }
            if (slot == 51 && event.getCurrentItem() != null && event.getCurrentItem().getType() == Material.ARROW) { openAdminMainGUI(player, page + 1); return; }
            if (slot == 49) { player.closeInventory(); awaitingChat.put(player.getUniqueId(), "CREATE"); player.sendMessage(getMsg("enter_id")); return; }

            if (event.getCurrentItem() != null && event.getCurrentItem().hasItemMeta()) {
                String recipeId = event.getCurrentItem().getItemMeta().getPersistentDataContainer().get(recipeIdKey, PersistentDataType.STRING);
                if(recipeId == null) return;

                if (event.getClick() == ClickType.LEFT) openEditGUI(player, recipeId);
                else if (event.getClick() == ClickType.RIGHT) { player.closeInventory(); awaitingChat.put(player.getUniqueId(), "RENAME_" + recipeId); player.sendMessage(getMsg("enter_display_name")); }
                else if (event.getClick() == ClickType.SHIFT_LEFT) openSelectCategoryGUI(player, recipeId);
                else if (event.getClick() == ClickType.SHIFT_RIGHT) { player.closeInventory(); awaitingChat.put(player.getUniqueId(), "TIME_" + recipeId); player.sendMessage(getMsg("enter_time")); }
                else if (event.getClick() == ClickType.MIDDLE) {
                    player.closeInventory();
                    awaitingChat.put(player.getUniqueId(), "SLOT_" + recipeId);
                    player.sendMessage("§b[SKCraft] §fВведите номер слота (0-53) для этого рецепта:");
                }
                else if (event.getClick() == ClickType.SHIFT_LEFT && event.getClick().isCreativeAction() || event.getClick() == ClickType.SWAP_OFFHAND) {
                    // Используем Swap Offhand (F) или Shift+Middle как аналог Shift+C
                    player.closeInventory();
                    awaitingChat.put(player.getUniqueId(), "PAGE_" + recipeId);
                    player.sendMessage("§b[SKCraft] §fВведите номер страницы (от 1):");
                }
                else if (event.getClick() == ClickType.DROP) {
                    getConfig().set("recipes." + recipeId, null);
                    saveConfig();
                    Bukkit.removeRecipe(new NamespacedKey(this, recipeId.toLowerCase()));
                    player.sendMessage(getMsg("deleted").replace("%id%", recipeId));
                    openAdminMainGUI(player, page);
                }
            }
        }
        else if (title.startsWith("§8Редактор: ")) {
            if (slot == SAVE_SLOT) { event.setCancelled(true); saveRecipeMatrix(player, event.getInventory(), title.substring(12)); player.closeInventory(); }
            else if (slot == CANCEL_SLOT) { event.setCancelled(true); player.closeInventory(); player.sendMessage(getMsg("cancelled")); }
            else if (slot < 45 && !CRAFT_SLOTS.contains(slot) && slot != RESULT_SLOT) { event.setCancelled(true); }
        }
        else if (title.equals("§8Просмотр крафта")) { event.setCancelled(true); }
        else if (title.startsWith("§8Выбор кат: ")) {
            event.setCancelled(true);
            if (event.getCurrentItem() != null && event.getCurrentItem().getType() != Material.AIR && event.getCurrentItem().getType() != Material.GREEN_STAINED_GLASS_PANE) {
                String recipeId = title.substring(13);
                String catName = ChatColor.stripColor(event.getCurrentItem().getItemMeta().getDisplayName());
                getConfig().set("recipes." + recipeId + ".category", catName);
                saveConfig();
                player.sendMessage(getMsg("category_changed").replace("%cat%", catName));
                openAdminMainGUI(player, 0);
            }
        }
        else if (title.equals("§8Категории")) {
            event.setCancelled(true);
            if (event.getCurrentItem() != null && event.getCurrentItem().getType() != Material.AIR && event.getCurrentItem().getType() != Material.GREEN_STAINED_GLASS_PANE) {
                String catName = ChatColor.stripColor(event.getCurrentItem().getItemMeta().getDisplayName());
                openCategoryRecipesGUI(player, catName, 0);
            }
        }
        else if (title.startsWith("§8Категория: ")) {
            event.setCancelled(true);
            String rawCategory = title.substring(13).split(" \\| Стр.")[0];
            int page = 0;
            try { page = Integer.parseInt(title.split("Стр. ")[1]) - 1; } catch (Exception ignored) {}

            if (slot == 48) { if (page > 0) openCategoryRecipesGUI(player, rawCategory, page - 1); return; }
            if (slot == 49) { openCategoriesGUI(player); return; }
            if (slot == 50) { openCategoryRecipesGUI(player, rawCategory, page + 1); return; }

            if (event.getCurrentItem() != null) {
                ItemMeta meta = event.getCurrentItem().getItemMeta();
                if (meta != null) {
                    String recipeId = meta.getPersistentDataContainer().get(recipeIdKey, PersistentDataType.STRING);
                    if (recipeId != null) openViewRecipeGUI(player, recipeId);
                }
            }
        }
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        if (!awaitingChat.containsKey(player.getUniqueId())) return;
        event.setCancelled(true);
        String message = event.getMessage();
        String action = awaitingChat.remove(player.getUniqueId());

        Bukkit.getScheduler().runTask(this, () -> {
            if (action.equals("CREATE")) {
                String id = message.replace(" ", "_").toLowerCase();
                getConfig().set("recipes." + id + ".name", id);
                getConfig().set("recipes." + id + ".category", "Материалы");
                getConfig().set("recipes." + id + ".time", 3);
                saveConfig();
                openEditGUI(player, id);
            } else if (action.startsWith("RENAME_")) {
                String id = action.substring(7);
                getConfig().set("recipes." + id + ".name", ChatColor.translateAlternateColorCodes('&', message));
                saveConfig();
                player.sendMessage(getMsg("renamed"));
                openAdminMainGUI(player, 0);
            } else if (action.startsWith("TIME_")) {
                String id = action.substring(5);
                try {
                    int time = Integer.parseInt(message);
                    getConfig().set("recipes." + id + ".time", time);
                    saveConfig();
                    player.sendMessage(getMsg("time_set").replace("%time%", String.valueOf(time)));
                } catch (NumberFormatException e) { player.sendMessage("§cОшибка! Введите число."); }
                openAdminMainGUI(player, 0);
            } else if (action.startsWith("SLOT_")) {
                String id = action.substring(5);
                try {
                    int targetSlot = Integer.parseInt(message);
                    getConfig().set("recipes." + id + ".slot", targetSlot);
                    saveConfig();
                    player.sendMessage("§a[SKCraft] Слот для " + id + " установлен на " + targetSlot);
                } catch (NumberFormatException e) { player.sendMessage("§cОшибка! Введите число."); }
                openAdminMainGUI(player, 0);
            } else if (action.startsWith("PAGE_")) {
                String id = action.substring(5);
                try {
                    int targetPage = Integer.parseInt(message) - 1;
                    if (targetPage < 0) targetPage = 0;
                    getConfig().set("recipes." + id + ".page", targetPage);
                    saveConfig();
                    player.sendMessage("§a[SKCraft] Страница для " + id + " установлена на " + (targetPage + 1));
                } catch (NumberFormatException e) { player.sendMessage("§cОшибка! Введите число."); }
                openAdminMainGUI(player, 0);
            }
        });
    }

    @EventHandler
    public void onCraft(CraftItemEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        Recipe recipe = event.getRecipe();
        if (recipe instanceof Keyed keyed && keyed.getKey().getNamespace().equals(this.getName().toLowerCase())) {
            String recipeId = keyed.getKey().getKey();
            event.setCancelled(true);
            if (currentlyCrafting.contains(player.getUniqueId())) { player.sendMessage(getMsg("already_crafting")); return; }

            CraftingInventory inv = event.getInventory();
            ItemStack[] matrix = inv.getMatrix();
            for (int i = 0; i < matrix.length; i++) {
                if (matrix[i] != null && matrix[i].getType() != Material.AIR) {
                    if (matrix[i].getAmount() > 1) matrix[i].setAmount(matrix[i].getAmount() - 1);
                    else matrix[i] = null;
                }
            }
            inv.setMatrix(matrix);
            int time = getConfig().getInt("recipes." + recipeId + ".time", 3);
            ItemStack result = getConfig().getItemStack("recipes." + recipeId + ".result");

            currentlyCrafting.add(player.getUniqueId());
            player.closeInventory();
            player.sendMessage(getMsg("craft_start").replace("%time%", String.valueOf(time)));

            new BukkitRunnable() {
                @Override
                public void run() {
                    currentlyCrafting.remove(player.getUniqueId());
                    if (player.isOnline()) {
                        player.sendMessage(getMsg("craft_done"));
                        player.getInventory().addItem(result).values().forEach(item -> player.getWorld().dropItem(player.getLocation(), item));
                    }
                }
            }.runTaskLater(this, time * 20L);
        }
    }

    private void saveRecipeMatrix(Player player, Inventory inv, String id) {
        ItemStack result = inv.getItem(RESULT_SLOT);
        String path = "recipes." + id;
        getConfig().set(path + ".result", (result == null || result.getType() == Material.AIR) ? null : result);
        for (int i = 0; i < 9; i++) getConfig().set(path + ".matrix." + i, inv.getItem(CRAFT_SLOTS.get(i)));
        saveConfig();
        registerRecipe(id);
        player.sendMessage(getMsg("saved").replace("%id%", id));
    }

    private void fillEditorBackground(Inventory inv, boolean addButtons) {
        ItemStack greenGlass = createItem(Material.GREEN_STAINED_GLASS_PANE, " ");
        ItemStack limeGlass = createItem(Material.LIME_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < 45; i++) inv.setItem(i, createItem(Material.GREEN_STAINED_GLASS_PANE, " "));
        for (int i = 0; i <= 8; i++) inv.setItem(i, greenGlass);
        inv.setItem(9, greenGlass); inv.setItem(13, greenGlass); inv.setItem(18, greenGlass);
        inv.setItem(22, greenGlass); inv.setItem(26, greenGlass); inv.setItem(27, greenGlass); inv.setItem(31, greenGlass);
        for (int i = 36; i <= 44; i++) inv.setItem(i, greenGlass);
        int[] limeSlots = {14, 15, 16, 23, 25, 32, 33, 34};
        for (int slot : limeSlots) inv.setItem(slot, limeGlass);
        for (int slot : CRAFT_SLOTS) inv.setItem(slot, null);
        inv.setItem(RESULT_SLOT, null);
        if (addButtons) {
            inv.setItem(SAVE_SLOT, createItem(Material.EMERALD, "&a&lСОХРАНИТЬ"));
            inv.setItem(CANCEL_SLOT, createItem(Material.RED_DYE, "&c&lОТМЕНА"));
        }
    }

    private ItemStack createItem(Material mat, String name) {
        ItemStack item = new ItemStack(mat);
        ItemMeta m = item.getItemMeta();
        if (m != null) { m.setDisplayName(ChatColor.translateAlternateColorCodes('&', name)); item.setItemMeta(m); }
        return item;
    }

    private ItemStack createHead(String base64, String name) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            GameProfile profile = new GameProfile(UUID.randomUUID(), null);
            profile.getProperties().put("textures", new Property("textures", base64));
            try {
                Field field = meta.getClass().getDeclaredField("profile");
                field.setAccessible(true);
                field.set(meta, profile);
            } catch (Exception ignored) {}
            head.setItemMeta(meta);
        }
        return head;
    }
}