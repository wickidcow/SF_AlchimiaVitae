package me.apeiros.alchimiavitae.setup.items.crafters;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.logging.Level;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;

import io.github.thebusybiscuit.slimefun4.api.SlimefunAddon;
import io.github.thebusybiscuit.slimefun4.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun4.core.handlers.BlockBreakHandler;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun4.libraries.dough.protection.Interaction;
import io.github.thebusybiscuit.slimefun4.utils.ChestMenuUtils;
import me.apeiros.alchimiavitae.util.CustomItemStack;

import me.apeiros.alchimiavitae.AlchimiaUtils;
import me.apeiros.alchimiavitae.AlchimiaVitae;
import me.mrCookieSlime.Slimefun.api.item_transport.ItemTransportFlow;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenuPreset;

/**
 * Shared superclass which {@link AlchimiaVitae}'s
 * custom crafters inherit from
 */
abstract class AbstractCrafter<T> extends SlimefunItem {

    public AbstractCrafter(ItemGroup ig, SlimefunItemStack item, RecipeType rt, ItemStack[] recipe) {
        super(ig, item, rt, recipe);
    }

    // Recipe map
    protected RecipeMap<T> recipes = new RecipeMap<T>();

    // {{{ Slot numbers
    protected final int[] IN_SLOTS = { 0, 1, 2, 9, 10, 11, 18, 19, 20 };
    protected final int[] IN_BG_SLOTS = { 3, 12, 21 };
    protected final int[] CRAFT_BTN_SLOTS = { 4, 13, 22 };
    protected final int[] OUT_BG_SLOTS = { 5, 14, 23 };
    protected final int[] OUT_SLOTS = { 6, 7, 8, 15, 16, 17, 24, 25, 26 };
    // }}}

    // {{{ Menu ItemStacks
    protected final ItemStack IN_BG_ITEM = new CustomItemStack(Material.ORANGE_STAINED_GLASS_PANE,
            AlchimiaUtils.format("<gradient:#ff68fc:#ff9a5c>Input</gradient>"));

    protected final ItemStack CRAFT_BTN_ITEM = new CustomItemStack(Material.LIME_STAINED_GLASS_PANE,
            AlchimiaUtils.format("<gradient:#39f792:#5c95ff>Craft</gradient>"), "&aClick to craft");

    protected final ItemStack OUT_BG_ITEM = new CustomItemStack(Material.CYAN_STAINED_GLASS_PANE,
            AlchimiaUtils.format("<gradient:#5cb8ff:#39f7e1>Output</gradient>"));
    // }}}

    // {{{ Abstract methods
    protected abstract void addDefaultRecipes();

    protected abstract void newInstanceEffects(@Nonnull World w, @Nonnull Location l);

    protected abstract void finish(
            @Nonnull World w,
            @Nonnull Location l,
            @Nonnull BlockMenu menu,
            @Nonnull T result);
    // }}}

    /**
     * Settle the entire detached output on the owning server thread immediately
     * after input debit. The particle/sound task that follows is cosmetic only;
     * a restart must not erase a craft already paid for and still waiting to
     * publish its ItemStack.
     *
     * <p>This reduces a delayed-output loss window but does not make arbitrary
     * failed database transactions or power-loss between writes atomic.
     * The real BlockMenu owns stack admission and returns an exact remainder.
     */
    protected final void deliverPreparedOutput(World world, Location anchor, BlockMenu menu, ItemStack result) {
        if (result == null || result.getType().isAir() || result.getAmount() <= 0) {
            throw new IllegalArgumentException("Cannot deliver an empty custom-crafter result");
        }

        ItemStack output = result.clone();
        // A menu that became locked cannot accept output. Drop the exact owned
        // result once rather than lose it after the physical inputs were paid.
        if (menu.locked() || !menu.fits(output, OUT_SLOTS)) {
            world.dropItemNaturally(anchor.clone().add(0, 0.5, 0), output);
            return;
        }
        ItemStack remainder = menu.pushItem(output, OUT_SLOTS);
        if (remainder != null && !remainder.getType().isAir() && remainder.getAmount() > 0) {
            // A callback can consume only part of an otherwise fitting output.
            // Never discard its exact residual quantity.
            world.dropItemNaturally(anchor.clone().add(0, 0.5, 0), remainder);
        }
    }

    /**
     * Use the world region that owns this altar for visual-only effects.
     * The output has already been settled in the preceding craft callback.
     * Scheduling failure during shutdown cannot cause a second output.
     */
    protected final void scheduleCosmeticEffects(Location anchor, Consumer<ScheduledTask> effect) {
        try {
            Bukkit.getRegionScheduler().runAtFixedRate(AlchimiaVitae.i(), anchor.clone(), effect, 1L, 30L);
        } catch (RuntimeException failure) {
            AlchimiaVitae.i().getLogger().log(Level.WARNING,
                    "AlchimiaVitae skipped visual-only altar effects after delivering the crafted output", failure);
        }
    }
    // {{{ Our own implemented methods
    /**
     * Add a new recipe
     *
     * @param output Crafting output
     * @param input Recipe used to craft the output
     */
    public void newRecipe(@Nonnull T output, @Nonnull ItemStack... input) {
        // Add the recipe to the map
        this.recipes.put(output, input);
    }

    /**
     * Add a new recipe and register it as a {@link SlimefunItem}
     *
     * @param ig {@link ItemGroup} to use for registration
     * @param rt {@link RecipeType} to use for registration
     * @param output Crafting output
     * @param input Recipe used to craft the output
     */
    public void newRecipe(@Nonnull ItemGroup ig, @Nonnull RecipeType rt, @Nonnull T output, @Nonnull ItemStack... input) {
        // Because this method is overriden by the Altar of Infusion, we can safely assume that the output is a SlimefunItemStack
        if (!(output instanceof SlimefunItemStack))
            return;

        SlimefunItemStack stack = (SlimefunItemStack) output;
        int amount = stack.getAmount();

        // Add the recipe to the Divine Altar's internal recipe map.
        this.newRecipe(output, input);

        // Core Slimefun (or another addon's) items already have a canonical ID.
        // Never register an AV_ alias for them: doing so makes the guide and
        // /sf give offer a different item identity from the altar's real output.
        // The altar must deliver the registered item's original stack.
        if (!stack.getItemId().startsWith("AV_")) {
            return;
        }

        // If ItemGroup is null, don't register the item
        if (ig == null)
            return;

        // Modify the ID for double registration
        String id = "AV_" + stack.getItemId();
        SlimefunItemStack registeredStack = new SlimefunItemStack(id, stack);
        registeredStack = new SlimefunItemStack(registeredStack, 1);

        // Register item
        new SlimefunItem(ig, registeredStack, rt, input, new CustomItemStack(registeredStack, amount)).register(AlchimiaVitae.i());
    }
    // }}}

    // {{{ Block setup
    protected void setup(@Nonnull BlockMenuPreset preset) {
        // Input background
        for (int slot : IN_BG_SLOTS) {
            preset.addItem(slot, IN_BG_ITEM, ChestMenuUtils.getEmptyClickHandler());
        }

        // Input slots
        for (int slot : IN_SLOTS) {
            preset.addMenuClickHandler(slot, (player, i, itemStack, clickAction) -> i == slot || i > 26);
        }

        // Output background
        for (int slot : OUT_BG_SLOTS) {
            preset.addItem(slot, OUT_BG_ITEM, ChestMenuUtils.getEmptyClickHandler());
        }

        // Output slots
        for (int slot : OUT_SLOTS) {
            preset.addMenuClickHandler(slot, (player, i, itemStack, clickAction) -> i == slot || i > 26);
        }

        // Craft button
        for (int slot : CRAFT_BTN_SLOTS) {
            preset.addItem(slot, CRAFT_BTN_ITEM);
        }
    }
    // }}}

    // {{{ Called after a BlockMenu is created from BlockMenuPreset
    protected void onNewInstance(@Nonnull BlockMenu menu, @Nonnull Block b) {
        // Effects
        this.newInstanceEffects(b.getWorld(), b.getLocation().add(0.5, 0.5, 0.5));

        // Add click handler to craft button
        for (int slot : CRAFT_BTN_SLOTS) {
            menu.addMenuClickHandler(slot, (player, i, itemStack, clickAction) -> {
                // Craft item
                craft(b, menu, player);
                return false;
            });
        }
    }
    // }}}

    // {{{ Called when the block is broken
    protected void onBreak(@Nonnull BlockBreakEvent e, @Nonnull BlockMenu menu) {
        Location l = menu.getLocation().add(0.5, 0.5, 0.5);

        // Drop menu items
        menu.dropItems(l, IN_SLOTS);
        menu.dropItems(l, OUT_SLOTS);

        // Play sound
        e.getBlock().getWorld().playSound(l, Sound.BLOCK_BEACON_DEACTIVATE, 1F, 1F);
    }
    // }}}

    // {{{ Craft
    protected void craft(@Nonnull Block b, @Nonnull BlockMenu menu, @Nonnull Player p) {
        // Get expected output
        ItemStack[] input = new ItemStack[9];

        int index = 0;
        for (int i : IN_SLOTS) {
            input[index] = menu.getItemInSlot(i);
            index++;
        }

        T item = this.recipes.get(input);

        // Invalid recipe
        if (item == null) {
            p.sendMessage(AlchimiaUtils.format("<red>That recipe is invalid!"));
            return;
        }

        // Consume items
        for (int slot : IN_SLOTS) {
            if (menu.getItemInSlot(slot) != null) {
                menu.consumeItem(slot, 1);
            }
        }

        // Finish crafting
        this.finish(b.getWorld(), b.getLocation().add(0.5, 0.5, 0.5), menu, item);
    }
    // }}}

    @Override
    public void preRegister() {
        addItemHandler(new BlockBreakHandler(false, false) {
            @Override
            public void onPlayerBreak(@Nonnull BlockBreakEvent e, @Nonnull ItemStack item, @Nonnull List<ItemStack> drops) {
                var controller = Slimefun.getDatabaseManager().getBlockDataController();
                var blockData = controller.getBlockData(e.getBlock().getLocation());

                if (blockData != null) {
                    if (!blockData.isDataLoaded()) {
                        controller.loadBlockData(blockData);
                    }

                    BlockMenu menu = blockData.getBlockMenu();
                    if (menu != null) {
                        onBreak(e, menu);
                    }
                }
            }
        });

        new BlockMenuPreset(getId(), getItemName()) {
            @Override
            public void init() {
                setup(this);
            }

            @Override
            public void newInstance(@Nonnull BlockMenu menu, @Nonnull Block b) {
                onNewInstance(menu, b);
            }

            @Override
            public boolean canOpen(@Nonnull Block b, @Nonnull Player p) {
                return p.hasPermission("slimefun.inventory.bypass") || Slimefun.getProtectionManager().hasPermission(p, b.getLocation(), Interaction.INTERACT_BLOCK);
            }

            @Override
            public int[] getSlotsAccessedByItemTransport(ItemTransportFlow flow) {
                return flow == ItemTransportFlow.INSERT ? IN_SLOTS : OUT_SLOTS;
            }
        };
    }

    // {{{ Register
    @Override
    public void register(SlimefunAddon instance) {
        super.register(instance);

        // Add default recipes
        this.addDefaultRecipes();
    }
    // }}}

}

// {{{ RecipeMap class
/**
 * Exact, slot-by-slot recipes. Compare the registered Slimefun identity rather
 * than the display lore/model, so repaired/older stacks of the *same* item ID
 * still work. A legacy AV_ alias is never interchangeable with a core item.
 */
class RecipeMap<T> {

    private final List<RecipeEntry<T>> entries = new ArrayList<>();

    public void put(@Nonnull T output, @Nonnull ItemStack... input) {
        if (input.length != 9 && input.length != 8) {
            throw new IllegalArgumentException("Expected 8 or 9 crafting slots");
        }

        for (ItemStack expected : input) {
            // Current custom crafters consume exactly one ingredient per slot.
            if (expected != null && expected.getAmount() != 1) {
                throw new IllegalArgumentException("Custom crafter recipes require one item per occupied slot");
            }
        }

        entries.add(new RecipeEntry<>(input.clone(), output));
    }

    @Nullable
    public T get(ItemStack... input) {
        for (RecipeEntry<T> entry : entries) {
            if (matches(entry.ingredients, input)) {
                return entry.output;
            }
        }
        return null;
    }

    private boolean matches(ItemStack[] expected, ItemStack[] actual) {
        if (expected.length != actual.length) {
            return false;
        }

        for (int i = 0; i < expected.length; i++) {
            ItemStack ingredient = expected[i];
            ItemStack supplied = actual[i];

            if (ingredient == null || ingredient.getType().isAir()) {
                if (supplied != null && !supplied.getType().isAir()) {
                    return false;
                }
                continue;
            }

            if (supplied == null || supplied.getType() != ingredient.getType() || supplied.getAmount() < 1) {
                return false;
            }

            if (ingredient instanceof SlimefunItemStack required) {
                SlimefunItem registered = SlimefunItem.getByItem(supplied);
                if (registered == null || !required.getItemId().equals(registered.getId())) {
                    return false;
                }
            } else {
                // Plain vanilla/custom ingredients may not be replaced by
                // unrelated Slimefun items sharing the underlying material.
                if (SlimefunItem.getByItem(supplied) != null || !ingredient.isSimilar(supplied)) {
                    return false;
                }
            }
        }

        return true;
    }

    private static final class RecipeEntry<T> {
        private final ItemStack[] ingredients;
        private final T output;

        private RecipeEntry(ItemStack[] ingredients, T output) {
            this.ingredients = ingredients;
            this.output = output;
        }
    }
}
// }}}
