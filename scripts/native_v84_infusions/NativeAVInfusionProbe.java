package verification;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.SlimefunBlockData;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import me.apeiros.alchimiavitae.setup.items.crafters.AltarOfInfusion;
import me.apeiros.alchimiavitae.setup.items.crafters.DivineAltar;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenuPreset;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * Native, disposable Paper fixture. Runs the real registered altar's craft
 * handler and persisted BlockMenu; no owner world, connected data or live server.
 * This does not establish hard-crash transaction atomicity or Folia region admission.
 */
public final class NativeAVInfusionProbe extends JavaPlugin {
    private static final String ID = "AV_ALTAR_OF_INFUSION";
    private static final int TOOL = 10;
    private static final int[] INPUT = {0, 1, 2, 9, 10, 11, 18, 19, 20};
    private static final int[] OUTPUT = {6, 7, 8, 15, 16, 17, 24, 25, 26};
    private static final NamespacedKey OWNER = new NamespacedKey("avnativeprobe", "owner");
    private static final long MARKER = 827413L;
    private static final String INFUSION = "DESTRUCTIVE_CRITS";

    private String phase;
    private boolean created;
    private boolean submitted;
    private boolean canonicalValidated;
    private int checks;

    @Override public void onEnable() {
        if (!"disposable".equals(System.getProperty("av.native.probe"))
                || !List.of("seed", "verify", "crash", "recovery").contains(System.getProperty("av.native.phase", ""))) {
            getLogger().severe("Native AV probe requires an explicit disposable four-phase fixture");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        phase = System.getProperty("av.native.phase");
        new BukkitRunnable() {
            int tries;
            @Override public void run() {
                try {
                    require(++tries < 360, "Native infusion owner timed out");
                    if (!Slimefun.getRegistryRuntimeService().getSnapshot().isInitialRegistrationFinalized()) return;
                    require(Bukkit.isPrimaryThread(), "Paper menu probe must run on its owning server thread");
                    var item = registered();
                    if (!canonicalValidated) {
                        verifyCanonicalTransmutations();
                        canonicalValidated = true;
                    }
                    var data = load();
                    if (phase.equals("seed") || phase.equals("crash")) {
                        if (!created) {
                            create(item);
                            created = true;
                            return;
                        }
                        if (data == null || !data.isDataLoaded() || data.getBlockMenu() == null) return;
                        if (!submitted) {
                            seed(data.getBlockMenu(), item);
                            submitted = true;
                            if (phase.equals("crash")) {
                                // Source and output were paid and written in the
                                // same owner callback, not a later visual tick.
                                require(hasInfusedOutput(data.getBlockMenu()),
                                        "Crash fixture has no immediate infusion output");
                                cancel();
                                prepareCrash(data);
                            }
                            return;
                        }
                        if (!hasInfusedOutput(data.getBlockMenu())) return;
                        cancel();
                        completeSeed(data);
                    } else {
                        if (data == null || !data.isDataLoaded() || data.getBlockMenu() == null) return;
                        cancel();
                        verify(data);
                    }
                } catch (Throwable failure) {
                    cancel();
                    fail(failure);
                }
            }
        }.runTaskTimer(this, 40L, 5L);
    }

    private SlimefunItem registered() {
        SlimefunItem item = SlimefunItem.getById(ID);
        require(item instanceof AltarOfInfusion, "Actual registered Altar of Infusion is missing");
        return item;
    }

    private Location location() {
        // Both fixture positions are private disposable world locations. The
        // abrupt-stop test must not reuse the clean-restart machine generation.
        int z = phase.equals("crash") || phase.equals("recovery") ? 196 : 192;
        return new Location(Bukkit.getWorlds().getFirst(), 192, 100, z);
    }

    private SlimefunBlockData load() {
        var pos = location();
        pos.getChunk().addPluginChunkTicket(this);
        var controller = Slimefun.getDatabaseManager().getBlockDataController();
        controller.getChunkData(pos.getChunk());
        var data = controller.getBlockDataFromCache(pos);
        if (data != null && !data.isDataLoaded()) controller.loadBlockData(data);
        return data;
    }

    private void create(SlimefunItem item) {
        var controller = Slimefun.getDatabaseManager().getBlockDataController();
        var pos = location();
        require(controller.getBlockDataFromCache(pos) == null, "Fixture destination already occupied");
        pos.getBlock().setType(item.getItem().getType());
        var data = controller.createBlock(pos, item.getId());
        if (!data.isDataLoaded()) controller.loadBlockData(data);
        checks++;
    }

    /** Private recipe introspection only, without adding or replacing registered items. */
    private ItemStack[] recipe(AltarOfInfusion altar) throws Exception {
        Field recipesField = altar.getClass().getSuperclass().getDeclaredField("recipes");
        recipesField.setAccessible(true);
        Object recipes = recipesField.get(altar);
        Field entriesField = recipes.getClass().getDeclaredField("entries");
        entriesField.setAccessible(true);
        var entries = (List<?>) entriesField.get(recipes);
        for (Object entry : entries) {
            Field output = entry.getClass().getDeclaredField("output");
            Field ingredients = entry.getClass().getDeclaredField("ingredients");
            output.setAccessible(true);
            ingredients.setAccessible(true);
            if (INFUSION.equals(((Enum<?>) output.get(entry)).name())) {
                ItemStack[] expected = (ItemStack[]) ingredients.get(entry);
                require(expected.length == 8, "Infusion recipe must contain exactly eight outer ingredients");
                ItemStack[] registered = new ItemStack[8];
                for (int i = 0; i < expected.length; i++) {
                    ItemStack source = expected[i];
                    require(source != null && source.getAmount() == 1, "Unexpected empty or stacked recipe ingredient");
                    if (source instanceof SlimefunItemStack sf) {
                        SlimefunItem item = SlimefunItem.getById(sf.getItemId());
                        require(item != null, "Unregistered source ingredient: " + sf.getItemId());
                        registered[i] = item.getRecipeOutput();
                        registered[i].setAmount(1);
                        require(SlimefunItem.getByItem(registered[i]) == item,
                                "Real registered ingredient ID not preserved");
                    } else {
                        registered[i] = source.clone();
                    }
                }
                checks += 8;
                return registered;
            }
        }
        throw new IllegalStateException("Default destructive-crit infusion recipe was not registered");
    }

    private void populate(BlockMenu menu, ItemStack[] outer, ItemStack tool) {
        int idx = 0;
        for (int slot : INPUT) {
            menu.replaceExistingItem(slot, slot == TOOL ? tool.clone() : outer[idx++].clone(), false);
        }
    }

    private static boolean empty(ItemStack stack) {
        return stack == null || stack.getType().isAir() || stack.getAmount() <= 0;
    }

    private void require(boolean condition, String error) {
        if (!condition) throw new IllegalStateException(error);
    }

    private Player player() {
        return (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(), new Class<?>[]{Player.class}, (proxy, method, arguments) -> {
                    if (method.getName().equals("getName")) return "DisposableAVNativeProbe";
                    if (method.getName().equals("getUniqueId")) return new UUID(0L, 1L);
                    if (method.getReturnType() == boolean.class) return false;
                    if (method.getReturnType() == int.class) return 0;
                    if (method.getReturnType() == long.class) return 0L;
                    if (method.getReturnType() == float.class) return 0F;
                    if (method.getReturnType() == double.class) return 0D;
                    return null;
                });
    }

    private void craft(AltarOfInfusion altar, BlockMenu menu) throws Exception {
        Method handler = AltarOfInfusion.class.getDeclaredMethod(
                "craft", Block.class, BlockMenu.class, Player.class);
        handler.setAccessible(true);
        handler.invoke(altar, location().getBlock(), menu, player());
    }

    private ItemStack markedTool(int amount) {
        var stack = new ItemStack(Material.DIAMOND_SWORD, amount);
        stack.editMeta(meta -> meta.getPersistentDataContainer().set(OWNER, PersistentDataType.LONG, MARKER));
        return stack;
    }

    /** Exercise the real registered Divine Altar producer, not an AV-local item alias. */
    private void verifyCanonicalTransmutations() throws Exception {
        SlimefunItem registeredAltar = SlimefunItem.getById("AV_DIVINE_ALTAR");
        require(registeredAltar instanceof DivineAltar, "Registered Divine Altar is missing");
        DivineAltar altar = (DivineAltar) registeredAltar;
        require(altar.getDisplayRecipes().size() == 10, "Five canonical Divine Altar guide recipes are missing");
        Map<String, Integer> expected = Map.of(
                "REINFORCED_ALLOY_INGOT", 2,
                "HARDENED_METAL_INGOT", 2,
                "STEEL_INGOT", 8,
                "DAMASCUS_STEEL_INGOT", 8,
                "COMPRESSED_CARBON", 1);
        Field recipesField = altar.getClass().getSuperclass().getDeclaredField("recipes");
        recipesField.setAccessible(true);
        Object recipes = recipesField.get(altar);
        Field entriesField = recipes.getClass().getDeclaredField("entries");
        entriesField.setAccessible(true);
        List<?> entries = (List<?>) entriesField.get(recipes);
        Method craftHandler = altar.getClass().getSuperclass().getDeclaredMethod(
                "craft", Block.class, BlockMenu.class, Player.class);
        craftHandler.setAccessible(true);
        Location pos = location().clone().add(4, 0, 4);
        Block block = pos.getBlock();
        block.setType(altar.getItem().getType());
        BlockMenuPreset preset = BlockMenuPreset.getPreset(altar.getId());
        require(preset != null, "Divine Altar has no registered physical menu preset");
        BlockMenu menu = new BlockMenu(preset, pos);
        Set<String> seen = new HashSet<>();
        for (Object entry : entries) {
            Field outputField = entry.getClass().getDeclaredField("output");
            Field ingredientsField = entry.getClass().getDeclaredField("ingredients");
            outputField.setAccessible(true);
            ingredientsField.setAccessible(true);
            if (!(outputField.get(entry) instanceof SlimefunItemStack output)) continue;
            String id = output.getItemId();
            Integer amount = expected.get(id);
            if (amount == null) continue;
            require(seen.add(id), "Duplicate canonical Divine Altar recipe for " + id);
            require(output.getAmount() == amount, "Wrong registered output count for " + id);
            require(SlimefunItem.getById("AV_" + id) == null, "AV registered a duplicate core item alias for " + id);
            SlimefunItem canonical = SlimefunItem.getById(id);
            require(canonical != null, "No canonical Slimefun registration for " + id);
            ItemStack[] inputs = (ItemStack[]) ingredientsField.get(entry);
            require(inputs.length == INPUT.length, "Expected complete 3x3 Divine recipe for " + id);
            for (int slot : INPUT) menu.replaceExistingItem(slot, null, false);
            for (int slot : OUTPUT) menu.replaceExistingItem(slot, null, false);
            for (int i = 0; i < inputs.length; i++) {
                ItemStack ingredient = inputs[i];
                if (ingredient == null || ingredient.getType().isAir()) continue;
                ItemStack real;
                if (ingredient instanceof SlimefunItemStack sf) {
                    SlimefunItem registered = SlimefunItem.getById(sf.getItemId());
                    require(registered != null, "Missing canonical recipe ingredient: " + sf.getItemId());
                    real = registered.getRecipeOutput();
                    require(real != null && SlimefunItem.getByItem(real) == registered,
                            "Ingredient must be the real registered Slimefun item: " + sf.getItemId());
                    real.setAmount(1);
                } else {
                    real = ingredient.clone();
                }
                require(real.getAmount() == 1, "Unexpected multiple items in a single Divine input slot");
                menu.replaceExistingItem(INPUT[i], real, false);
            }
            craftHandler.invoke(altar, block, menu, player());
            ItemStack found = null;
            for (int slot : OUTPUT) {
                ItemStack actual = menu.getItemInSlot(slot);
                if (!empty(actual)) {
                    require(found == null, "Divine Altar created multiple stacks for " + id);
                    found = actual.clone();
                }
            }
            require(found != null, "Divine Altar did not craft " + id);
            ItemStack reference = canonical.getRecipeOutput();
            require(reference != null && SlimefunItem.getByItem(reference) == canonical,
                    "Canonical Slimefun producer missing its own registered identity for " + id);
            require(found.getAmount() == amount && found.isSimilar(reference)
                    && SlimefunItem.getByItem(found) == canonical,
                    "Actual Divine output differs from Slimefun guide/give/crafted template for " + id);
            for (int slot : INPUT) require(empty(menu.getItemInSlot(slot)),
                    "Divine ingredient reappeared or was not consumed for " + id + " at " + slot);
            // Clicking the same machine again without ingredients cannot mint
            // a second copy, replace the first product or update its native bytes.
            byte[] firstOutput = found.serializeAsBytes();
            craftHandler.invoke(altar, block, menu, player());
            int outputStacks = 0;
            for (int slot : OUTPUT) {
                ItemStack retained = menu.getItemInSlot(slot);
                if (!empty(retained)) {
                    outputStacks++;
                    require(Arrays.equals(firstOutput, retained.serializeAsBytes()),
                            "Repeated Divine click changed the canonical output for " + id);
                }
            }
            require(outputStacks == 1, "Repeated Divine click duplicated a canonical product for " + id);
            checks += INPUT.length + OUTPUT.length + 6;
        }
        require(seen.equals(expected.keySet()), "Incomplete canonical Divine Altar recipe/output coverage");
        checks += 2;
        getLogger().info("PASS 5 canonical Divine Altar native producers: core item IDs, amounts, metadata, and no duplicate AV aliases");
    }
    private void seed(BlockMenu menu, SlimefunItem item) throws Exception {
        var altar = (AltarOfInfusion) item;
        var outer = recipe(altar);
        var stacked = markedTool(2);
        populate(menu, outer, stacked);
        require(menu.getItemInSlot(TOOL).getAmount() == 2,
                "Fixture could not represent a double-count tool; cannot prove rejection");
        ItemStack[] before = new ItemStack[9];
        for (int i = 0; i < INPUT.length; i++) before[i] = menu.getItemInSlot(INPUT[i]).clone();
        craft(altar, menu);
        for (int i = 0; i < INPUT.length; i++) {
            require(before[i].equals(menu.getItemInSlot(INPUT[i])),
                    "Invalid stacked tool consumed or mutated input slot " + INPUT[i]);
            checks++;
        }
        for (int slot : OUTPUT) require(empty(menu.getItemInSlot(slot)),
                "Invalid stacked tool produced output");
        checks += OUTPUT.length;

        ItemStack original = markedTool(1);
        populate(menu, outer, original);
        ItemStack live = menu.getItemInSlot(TOOL);
        ItemStack untouchedSnapshot = live.clone();
        craft(altar, menu);
        // Paper can consume the original CraftItemStack by reducing its amount
        // to zero. Serializing that spent source is invalid; examine its typed
        // marker only, and verify the independent untouched input baseline.
        var consumedMeta = live.getItemMeta();
        require(consumedMeta == null || !consumedMeta.getPersistentDataContainer().has(
                        new NamespacedKey("alchimiavitae", "infusion_destructivecrits")),
                "An infused marker was written onto the consumed source instance");
        require(untouchedSnapshot.getAmount() == 1 && untouchedSnapshot.getItemMeta() != null
                        && untouchedSnapshot.getItemMeta().getPersistentDataContainer().get(
                                OWNER, PersistentDataType.LONG) == MARKER,
                "Original detached tool baseline changed");
        checks += 2;
        for (int slot : INPUT) {
            require(empty(menu.getItemInSlot(slot)), "Craft failed to consume exactly one item in slot " + slot);
            checks++;
        }
        // Delayed visual effects may not hold or duplicate the paid-for result.
        // This assertion MUST be inside the original craft callback, not only
        // after the later scheduled BukkitRunnable has run.
        require(hasInfusedOutput(menu),
                "Paid-for infusion was not delivered before cosmetic animation");
        checks++;
        // No available recipe remains. A second click may not duplicate the output.
        craft(altar, menu);
        for (int slot : INPUT) require(empty(menu.getItemInSlot(slot)),
                "Repeated craft fabricated inputs");
        checks += INPUT.length;
        output(menu);
    }

    private boolean hasInfusedOutput(BlockMenu menu) {
        for (int slot : OUTPUT) {
            ItemStack output = menu.getItemInSlot(slot);
            if (output != null && !output.getType().isAir() && output.getItemMeta() != null
                    && output.getItemMeta().getPersistentDataContainer().has(
                            new NamespacedKey("alchimiavitae", "infusion_destructivecrits"))) {
                return true;
            }
        }
        return false;
    }

    private ItemStack output(BlockMenu menu) {
        ItemStack found = null;
        for (int slot : OUTPUT) {
            ItemStack item = menu.getItemInSlot(slot);
            if (!empty(item)) {
                require(found == null, "Infusion generated multiple output slots");
                found = item.clone();
            }
        }
        require(found != null, "No infused output was delivered");
        require(found.getType() == Material.DIAMOND_SWORD && found.getAmount() == 1,
                "Wrong infused output material or quantity");
        var meta = found.getItemMeta();
        require(meta != null && meta.getPersistentDataContainer().get(OWNER, PersistentDataType.LONG) == MARKER,
                "Infusion lost typed tool-owned PDC value");
        require(meta.getPersistentDataContainer().has(
                new NamespacedKey("alchimiavitae", "infusion_destructivecrits")),
                "Infusion result missing its original typed ability marker");
        checks += 4;
        return found;
    }

    private void completeSeed(SlimefunBlockData data) throws Exception {
        ItemStack result = output(data.getBlockMenu());
        var directory = getDataFolder().toPath();
        Files.createDirectories(directory);
        Files.write(directory.resolve("infused-native.bin"), result.serializeAsBytes());
        Slimefun.getDatabaseManager().getBlockDataController()
                .saveCurrentBlockInventoryAsync(data).get(10, TimeUnit.SECONDS);
        finish("seed");
    }

    private void prepareCrash(SlimefunBlockData data) throws Exception {
        var directory = getDataFolder().toPath();
        Files.createDirectories(directory);
        ItemStack result = output(data.getBlockMenu());
        // This boundary is BEFORE any delayed cosmetic completion. Persist the
        // exact physical menu and await the core's acknowledged write fence.
        Files.write(directory.resolve("crash-native.bin"), result.serializeAsBytes());
        Slimefun.getDatabaseManager().getBlockDataController()
                .saveCurrentBlockInventoryAsync(data).get(10, TimeUnit.SECONDS);
        checks++;
        Files.writeString(directory.resolve("crash-ready.txt"),
                "PASS crash: immediate paid-for output and acknowledged persisted inventory\n"
                        + "assertions: " + checks + "\nfailures: 0\n");
        // Deliberately NO Bukkit.shutdown here. The driver SIGKILLs only the
        // disposable process after it sees this acknowledged write receipt.
    }

    private void verify(SlimefunBlockData data) throws Exception {
        var directory = getDataFolder().toPath();
        String baseline = phase.equals("recovery") ? "crash-native.bin" : "infused-native.bin";
        ItemStack observed = output(data.getBlockMenu());
        require(Arrays.equals(Files.readAllBytes(directory.resolve(baseline)),
                observed.serializeAsBytes()), "Restart altered native infused output bytes");
        checks++;
        for (int slot : INPUT) {
            require(empty(data.getBlockMenu().getItemInSlot(slot)),
                    "Consumed ingredient reappeared on restart in slot " + slot);
            checks++;
        }
        finish(phase);
    }

    private void finish(String name) throws Exception {
        Files.createDirectories(getDataFolder().toPath());
        Files.writeString(getDataFolder().toPath().resolve("results-" + name + ".txt"),
                "PASS " + name + ": native registered AV infusion, stacked-tool refusal, exact ingredient debit, one typed output and safe restart\n"
                + "assertions: " + checks + "\nfailures: 0\n");
        Bukkit.shutdown();
    }

    private void fail(Throwable failure) {
        getLogger().log(Level.SEVERE, "Native AV infusion fixture failed", failure);
        try {
            Files.createDirectories(getDataFolder().toPath());
            Files.writeString(getDataFolder().toPath().resolve("results-" + phase + ".txt"),
                    "FAIL " + phase + ": " + failure + "\nassertions: " + checks + "\nfailures: 1\n");
        } catch (Exception ignored) {}
        Bukkit.shutdown();
    }
}
