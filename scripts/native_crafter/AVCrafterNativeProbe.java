package me.apeiros.alchimiavitae.probe;

import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenuPreset;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Disposable native Paper evidence, not an automated owner/storage migration.
 * Exercises the real registered Divine Altar and real BlockMenu on the owner
 * thread without claiming a persisted machine, player trade or restart.
 */
public final class AVCrafterNativeProbe extends JavaPlugin implements CommandExecutor, Listener {
    private static final int[] INPUT = {0, 1, 2, 9, 10, 11, 18, 19, 20};
    private static final int[] OUTPUT = {6, 7, 8, 15, 16, 17, 24, 25, 26};
    /** Five canonical Slimefun transmutations requested for v84 compatibility. */
    private static final String[] CANONICAL_OUTPUT_IDS = {
        "COMPRESSED_CARBON", "STEEL_INGOT", "DAMASCUS_STEEL_INGOT",
        "HARDENED_METAL_INGOT", "REINFORCED_ALLOY_INGOT"
    };
    private static final int[] CANONICAL_OUTPUT_AMOUNTS = {1, 8, 8, 2, 2};
    private static final Material[] COMPRESSED_RECIPE = {
        Material.COAL, Material.COOKED_BEEF, Material.COAL,
        Material.OAK_LEAVES, Material.COAL_BLOCK, Material.KELP,
        Material.COAL, Material.ROTTEN_FLESH, Material.COAL
    };
    private int assertions;
    private int additionalCanonicalCases;
    private boolean started;
    private World world;
    private BlockMenuPreset preset;
    private SlimefunItem altar;
    private ItemStack canonical;
    private Player actor;
    private Method craftMethod;
    private boolean watchingFallback;
    private Location fallbackCenter;
    private int fallbackEvents;
    private int fallbackQuantity;
    private boolean invalidFallbackEvent;

    @Override
    public void onEnable() {
        Objects.requireNonNull(getCommand("avnativeprobe"), "Missing native probe command").setExecutor(this);
        Bukkit.getPluginManager().registerEvents(this, this);
        getLogger().info("AV_NATIVE_CRAFTER_ENABLED");
    }

    @Override
    public void onDisable() {
        getLogger().info("AV_NATIVE_CRAFTER_DISABLED");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof org.bukkit.command.ConsoleCommandSender) || started || !Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("Native probe must run once from the server console on the primary thread");
        }
        started = true;
        try {
            initialise();
            runNormalCase();
        } catch (Throwable failure) {
            refuse(failure);
        }
        return true;
    }

    private void require(boolean condition, String message) {
        assertions++;
        if (!condition) throw new IllegalStateException(message);
    }

    private void initialise() throws ReflectiveOperationException {
        require(Bukkit.getPluginManager().isPluginEnabled("Slimefun"), "Missing enabled exact core");
        require(Bukkit.getPluginManager().isPluginEnabled("AlchimiaVitae"), "Missing enabled AV candidate");
        require("4.1.84".equals(Bukkit.getPluginManager().getPlugin("Slimefun")
                .getPluginMeta().getVersion()), "Wrong native Slimefun core version");
        require("1.0.8".equals(Bukkit.getPluginManager().getPlugin("AlchimiaVitae")
                .getPluginMeta().getVersion()), "Wrong native AV candidate version");
        world = Bukkit.getWorlds().getFirst();
        altar = SlimefunItem.getById("AV_DIVINE_ALTAR");
        SlimefunItem result = SlimefunItem.getById("COMPRESSED_CARBON");
        require(altar != null && result != null, "Registered Divine Altar or canonical Slimefun result absent");
        preset = BlockMenuPreset.getPreset("AV_DIVINE_ALTAR");
        require(preset != null, "Actual AV machine menu preset absent");
        canonical = Objects.requireNonNull(result.getRecipeOutput(), "No registered compressed carbon recipe output").clone();
        canonical.setAmount(1);
        Class<?> parent = altar.getClass().getSuperclass();
        craftMethod = parent.getDeclaredMethod("craft", Block.class, BlockMenu.class, Player.class);
        craftMethod.setAccessible(true);
        actor = (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(), new Class<?>[]{Player.class}, (proxy, method, args) -> {
                    return switch (method.getName()) {
                        case "getName" -> "AVNativeProbe";
                        case "hashCode" -> System.identityHashCode(proxy);
                        case "equals" -> proxy == args[0];
                        case "toString" -> "AVNativeProbe";
                        default -> {
                            Class<?> type = method.getReturnType();
                            if (type == boolean.class) yield false;
                            if (type == int.class) yield 0;
                            if (type == long.class) yield 0L;
                            if (type == float.class) yield 0.0F;
                            if (type == double.class) yield 0.0D;
                            if (type == short.class) yield (short) 0;
                            if (type == byte.class) yield (byte) 0;
                            if (type == char.class) yield (char) 0;
                            yield null;
                        }
                    };
                });
        require(!canonical.getType().isAir(), "Canonical result is AIR");
    }

    private BlockMenu newMenu(int dx) {
        Location location = new Location(world, 6 + dx, 85, 6);
        // Keep the disposable observation area loaded and supported.
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                world.getBlockAt(location.getBlockX() + x, location.getBlockY() - 1,
                        location.getBlockZ() + z).setType(Material.STONE, false);
            }
        }
        Block block = location.getBlock();
        block.setType(Material.ENCHANTING_TABLE, false);
        return new BlockMenu(preset, block.getLocation());
    }

    private void seedRecipe(BlockMenu menu) {
        for (int i = 0; i < INPUT.length; i++) {
            menu.replaceExistingItem(INPUT[i], new ItemStack(COMPRESSED_RECIPE[i], 1));
        }
    }

    private void craft(BlockMenu menu) throws ReflectiveOperationException {
        try {
            craftMethod.invoke(altar, menu.getBlock(), menu, actor);
        } catch (InvocationTargetException exception) {
            Throwable cause = exception.getCause();
            if (cause instanceof RuntimeException runtime) throw runtime;
            if (cause instanceof Error error) throw error;
            throw exception;
        }
    }

    private void requireEmptyInputs(BlockMenu menu) {
        for (int slot : INPUT) {
            ItemStack item = menu.getItemInSlot(slot);
            require(item == null || item.getType().isAir(), "Input survived exactly-one consumption: " + slot);
        }
    }

    private int resultQuantity(BlockMenu menu) {
        return resultQuantity(menu, canonical);
    }

    private int resultQuantity(BlockMenu menu, ItemStack exactOutput) {
        int quantity = 0;
        for (int slot : OUTPUT) {
            ItemStack item = menu.getItemInSlot(slot);
            if (item == null || item.getType().isAir()) continue;
            require(item.isSimilar(exactOutput),
                    "Native result identity, lore, PDC or model differs from registered template in slot " + slot);
            quantity += item.getAmount();
        }
        return quantity;
    }

    private void runNormalCase() throws ReflectiveOperationException {
        BlockMenu menu = newMenu(0);
        seedRecipe(menu);
        ItemStack invalid = new ItemStack(Material.GRANITE, 1);
        menu.replaceExistingItem(INPUT[4], invalid);
        craft(menu);
        for (int i = 0; i < INPUT.length; i++) {
            ItemStack item = menu.getItemInSlot(INPUT[i]);
            require(item != null && item.getAmount() == 1 && item.getType() ==
                    (i == 4 ? Material.GRANITE : COMPRESSED_RECIPE[i]),
                    "Invalid recipe consumed or rewrote input " + i);
        }
        require(resultQuantity(menu) == 0, "Invalid recipe generated output");
        seedRecipe(menu);
        craft(menu);
        requireEmptyInputs(menu);
        require(resultQuantity(menu) == 0, "Delayed craft delivered output early");
        Bukkit.getScheduler().runTaskLater(this, () -> {
            try {
                require(resultQuantity(menu) == 1, "Divine Altar did not produce exactly one registered output");
                requireEmptyInputs(menu);
                Bukkit.getScheduler().runTaskLater(this, () -> {
                    try {
                        require(resultQuantity(menu) == 1, "Scheduled completion duplicated output");
                        runAdditionalCanonicalCase(1);
                    } catch (Throwable failure) {
                        refuse(failure);
                    }
                }, 40L);
            } catch (Throwable failure) {
                refuse(failure);
            }
        }, 150L);
    }

    private ItemStack registeredTemplate(String id) {
        SlimefunItem registered = SlimefunItem.getById(id);
        require(registered != null, "Missing expected registered Slimefun material: " + id);
        ItemStack template = Objects.requireNonNull(registered.getRecipeOutput(),
                "Registered Slimefun output is missing: " + id).clone();
        template.setAmount(1);
        require(!template.getType().isAir(), "Registered Slimefun material is AIR: " + id);
        return template;
    }

    private ItemStack[] transmutationRecipe(int index) {
        require(index > 0 && index < CANONICAL_OUTPUT_IDS.length, "Invalid native recipe index");
        ItemStack[] recipe = new ItemStack[INPUT.length];
        // DivineAltar.addDefaultRecipes uses either an iron block, Steel
        // or Damascus Steel at the top, and the appropriate distinct core
        // Slimefun item at the bottom. All three center inputs are AV items.
        recipe[1] = switch (index) {
            case 1, 2 -> new ItemStack(Material.IRON_BLOCK, 1);
            case 3 -> registeredTemplate("STEEL_INGOT");
            case 4 -> registeredTemplate("DAMASCUS_STEEL_INGOT");
            default -> throw new IllegalArgumentException("Unexpected recipe index");
        };
        recipe[3] = registeredTemplate("AV_DARKSTEEL");
        recipe[4] = registeredTemplate("AV_MYSTERY_METAL");
        recipe[5] = registeredTemplate("AV_ILLUMIUM");
        recipe[7] = switch (index) {
            case 1 -> registeredTemplate("CARBON");
            case 2 -> registeredTemplate("COMPRESSED_CARBON");
            case 3 -> registeredTemplate("STEEL_INGOT");
            case 4 -> registeredTemplate("DAMASCUS_STEEL_INGOT");
            default -> throw new IllegalArgumentException("Unexpected recipe index");
        };
        return recipe;
    }

    private void runAdditionalCanonicalCase(int index) throws ReflectiveOperationException {
        if (index == CANONICAL_OUTPUT_IDS.length) {
            require(additionalCanonicalCases == CANONICAL_OUTPUT_IDS.length - 1,
                    "All four additional canonical recipes were not verified");
            runFullOutputCase();
            return;
        }
        BlockMenu menu = newMenu(index * 2 + 2);
        ItemStack[] recipe = transmutationRecipe(index);
        for (int i = 0; i < recipe.length; i++) {
            if (recipe[i] != null) menu.replaceExistingItem(INPUT[i], recipe[i].clone());
        }
        // A foreign extra ingredient must not be silently accepted, consumed
        // or converted into a legitimate registered Slimefun output.
        ItemStack invalid = new ItemStack(Material.GRANITE, 1);
        menu.replaceExistingItem(INPUT[0], invalid);
        craft(menu);
        for (int i = 0; i < INPUT.length; i++) {
            ItemStack observed = menu.getItemInSlot(INPUT[i]);
            if (i == 0) {
                require(observed != null && observed.isSimilar(invalid) && observed.getAmount() == 1,
                        "Invalid transmutation consumed an extra ingredient");
            } else if (recipe[i] == null) {
                require(observed == null || observed.getType().isAir(),
                        "Invalid transmutation modified an empty recipe slot");
            } else {
                require(observed != null && observed.isSimilar(recipe[i]) && observed.getAmount() == 1,
                        "Invalid transmutation modified registered input slot " + INPUT[i]);
            }
        }
        ItemStack expected = registeredTemplate(CANONICAL_OUTPUT_IDS[index]);
        require(resultQuantity(menu, expected) == 0, "Rejected transmutation generated output");
        menu.replaceExistingItem(INPUT[0], null);
        craft(menu);
        requireEmptyInputs(menu);
        require(resultQuantity(menu, expected) == 0, "Transmutation generated output before completion");
        Bukkit.getScheduler().runTaskLater(this, () -> {
            try {
                require(resultQuantity(menu, expected) == CANONICAL_OUTPUT_AMOUNTS[index],
                        "Incorrect canonical output amount or metadata: " + CANONICAL_OUTPUT_IDS[index]);
                requireEmptyInputs(menu);
                Bukkit.getScheduler().runTaskLater(this, () -> {
                    try {
                        require(resultQuantity(menu, expected) == CANONICAL_OUTPUT_AMOUNTS[index],
                                "Delayed callback duplicated canonical output: " + CANONICAL_OUTPUT_IDS[index]);
                        additionalCanonicalCases++;
                        runAdditionalCanonicalCase(index + 1);
                    } catch (Throwable failure) {
                        refuse(failure);
                    }
                }, 40L);
            } catch (Throwable failure) {
                refuse(failure);
            }
        }, 150L);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onItemSpawn(ItemSpawnEvent event) {
        if (!watchingFallback || fallbackCenter == null || canonical == null
                || event.getEntity().getWorld() != world) return;
        if (event.getEntity().getLocation().distanceSquared(fallbackCenter) > 25.0D) return;
        // Capture the actual event at delivery rather than later physics.
        fallbackEvents++;
        ItemStack stack = event.getEntity().getItemStack();
        fallbackQuantity += stack.getAmount();
        if (!stack.isSimilar(canonical) || event.isCancelled()) invalidFallbackEvent = true;
    }

    private void runFullOutputCase() throws ReflectiveOperationException {
        BlockMenu menu = newMenu(2);
        seedRecipe(menu);
        for (int slot : OUTPUT) {
            menu.replaceExistingItem(slot, new ItemStack(Material.STONE, 64));
        }
        fallbackCenter = menu.getLocation().clone().add(0.5, 1.0, 0.5);
        fallbackEvents = 0;
        fallbackQuantity = 0;
        invalidFallbackEvent = false;
        watchingFallback = true;
        craft(menu);
        requireEmptyInputs(menu);
        Bukkit.getScheduler().runTaskLater(this, () -> {
            try {
                int added = 0;
                for (int slot : OUTPUT) {
                    ItemStack item = menu.getItemInSlot(slot);
                    require(item != null && item.getType() == Material.STONE && item.getAmount() == 64,
                            "Full-output fallback changed unrelated stone stock");
                    added += item.getAmount();
                }
                require(added == 9 * 64, "Full-output stock count changed");
                require(fallbackEvents == 1,
                        "Expected exactly one native fallback ItemSpawnEvent, observed " + fallbackEvents);
                require(fallbackQuantity == 1 && !invalidFallbackEvent,
                        "Native fallback event did not conserve one canonical Slimefun item");
                requireEmptyInputs(menu);
                Bukkit.getScheduler().runTaskLater(this, () -> {
                    try {
                        require(fallbackEvents == 1 && fallbackQuantity == 1 && !invalidFallbackEvent,
                                "Repeated native fallback delivery after cancelled completion");
                        watchingFallback = false;
                        complete();
                    } catch (Throwable failure) {
                        refuse(failure);
                    }
                }, 40L);
            } catch (Throwable failure) {
                refuse(failure);
            }
        }, 150L);
    }

    private void complete() {
        String receipt = "status=PASS\nscope=synthetic_native_loaded_menu_no_persistence\n"
                + "core=4.1.84\naddon=1.0.8\n"
                + "canonical=COMPRESSED_CARBON\n"\n                + "COMPRESSED_CARBON=1\n"\n                + "canonical_outputs=5\n"\n                + "STEEL_INGOT=8\n"\n                + "DAMASCUS_STEEL_INGOT=8\n"\n                + "HARDENED_METAL_INGOT=2\n"\n                + "REINFORCED_ALLOY_INGOT=2\n"
                + "invalid_recipe_consumed=0\nnormal_result=1\nfallback_result=1\n"
                + "checks=" + assertions + "\n";
        try {
            Files.createDirectories(getDataFolder().toPath());
            Files.writeString(getDataFolder().toPath().resolve("pass.txt"), receipt, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            refuse(exception);
            return;
        }
        getLogger().info("AV_NATIVE_CRAFTER_PASS checks=" + assertions);
    }

    private void refuse(Throwable failure) {
        getLogger().severe("AV_NATIVE_CRAFTER_FAIL " + failure.getClass().getSimpleName() + ": "
                + failure.getMessage());
        failure.printStackTrace();
        try {
            Path folder = getDataFolder().toPath();
            Files.createDirectories(folder);
            Files.writeString(folder.resolve("fail.txt"), failure.toString() + "\n", StandardCharsets.UTF_8);
        } catch (IOException second) {
            getLogger().severe("Could not record native failure: " + second);
        }
    }
}
