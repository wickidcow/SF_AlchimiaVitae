package me.apeiros.alchimiavitae.setup.items.crafters;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.Configuration;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nonnull;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;

import io.github.thebusybiscuit.slimefun4.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.core.attributes.RecipeDisplayItem;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun4.implementation.SlimefunItems;

import me.apeiros.alchimiavitae.AlchimiaUtils;
import me.apeiros.alchimiavitae.AlchimiaVitae;
import me.apeiros.alchimiavitae.setup.AlchimiaItems;
import me.apeiros.alchimiavitae.util.CustomItemStack;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;

/**
 * Divine Altar
 */
public class DivineAltar extends AbstractCrafter<SlimefunItemStack> implements RecipeDisplayItem {

    private final List<ItemStack> displayRecipes = new ArrayList<>();

    public DivineAltar(ItemGroup ig) {
        super(ig, AlchimiaItems.DIVINE_ALTAR, RecipeType.ANCIENT_ALTAR, new ItemStack[] {
                AlchimiaItems.EXP_CRYSTAL, SlimefunItems.ELECTRO_MAGNET, AlchimiaItems.EXP_CRYSTAL,
                SlimefunItems.BLISTERING_INGOT_3, SlimefunItems.ANCIENT_ALTAR, SlimefunItems.BLISTERING_INGOT_3,
                SlimefunItems.ANCIENT_PEDESTAL, SlimefunItems.HEATED_PRESSURE_CHAMBER, SlimefunItems.ANCIENT_PEDESTAL
        });
    }

    // {{{ Set up effects
    @Override
    protected void newInstanceEffects(World w, Location l) {
        // Play effects
        w.spawnParticle(Particle.REVERSE_PORTAL, l, 100, 0.5, 0.5, 0.5);
        w.playSound(l, Sound.BLOCK_BEACON_ACTIVATE, 1F, 1F);
    }
    // }}}

    // {{{ Default recipes
    @Override
    protected void addDefaultRecipes() {
        // {{{ Prepare
        // Get plugin instance and config
        AlchimiaVitae instance = AlchimiaVitae.i();
        Configuration cfg = instance.getConfig();

        // Get config values
        boolean reinforcedTransmutation       = cfg.getBoolean("options.transmutations.reinforced-transmutation");
        boolean hardenedTransmutation         = cfg.getBoolean("options.transmutations.hardened-transmutation");
        boolean steelTransmutation            = cfg.getBoolean("options.transmutations.steel-transmutation");
        boolean damascusTransmutation         = cfg.getBoolean("options.transmutations.damascus-transmutation");
        boolean compressedCarbonTransmutation = cfg.getBoolean("options.transmutations.compressed-carbon-transmutation");

        // Get ItemGroup and RecipeType
        ItemGroup ig = AlchimiaUtils.ItemGroups.ALTAR_RECIPES;
        RecipeType rt = AlchimiaUtils.RecipeTypes.DIVINE_ALTAR;
        // }}}

        // {{{ Reinforced Alloy Ingot
        if (reinforcedTransmutation) {
            this.registerTransmutation(ig, rt,
                // Out
                new SlimefunItemStack(SlimefunItems.REINFORCED_ALLOY_INGOT, 2),

                // In
                null, SlimefunItems.DAMASCUS_STEEL_INGOT, null,
                AlchimiaItems.DARKSTEEL, AlchimiaItems.MYSTERY_METAL, AlchimiaItems.ILLUMIUM,
                null, SlimefunItems.DAMASCUS_STEEL_INGOT, null
            );
        }
        // }}}

        // {{{ Hardened Metal
        if (hardenedTransmutation) {
            this.registerTransmutation(ig, rt,
                new SlimefunItemStack(SlimefunItems.HARDENED_METAL_INGOT, 2),

                null, SlimefunItems.STEEL_INGOT, null,
                AlchimiaItems.DARKSTEEL, AlchimiaItems.MYSTERY_METAL, AlchimiaItems.ILLUMIUM,
                null, SlimefunItems.STEEL_INGOT, null
            );
        }
        // }}}

        // {{{ Steel Ingot
        if (steelTransmutation) {
            this.registerTransmutation(ig, rt,
                new SlimefunItemStack(SlimefunItems.STEEL_INGOT, 8),

                null, new ItemStack(Material.IRON_BLOCK), null,
                AlchimiaItems.DARKSTEEL, AlchimiaItems.MYSTERY_METAL, AlchimiaItems.ILLUMIUM,
                null, SlimefunItems.CARBON, null
            );
        }
        // }}}

        // {{{ Damascus Steel Ingot
        if (damascusTransmutation) {
            this.registerTransmutation(ig, rt,
                new SlimefunItemStack(SlimefunItems.DAMASCUS_STEEL_INGOT, 8),

                null, new ItemStack(Material.IRON_BLOCK), null,
                AlchimiaItems.DARKSTEEL, AlchimiaItems.MYSTERY_METAL, AlchimiaItems.ILLUMIUM,
                null, SlimefunItems.COMPRESSED_CARBON, null
            );
        }
        // }}}

        // {{{ Compressed Carbon
        if (compressedCarbonTransmutation) {
            this.registerTransmutation(ig, rt,
                SlimefunItems.COMPRESSED_CARBON,

                new ItemStack(Material.COAL), new ItemStack(Material.COOKED_BEEF), new ItemStack(Material.COAL),
                new ItemStack(Material.OAK_LEAVES), new ItemStack(Material.COAL_BLOCK), new ItemStack(Material.KELP),
                new ItemStack(Material.COAL), new ItemStack(Material.ROTTEN_FLESH), new ItemStack(Material.COAL)
            );
        }
        // }}}
    }
    // }}}

    /**
     * Present recipes in the Divine Altar guide without creating duplicate
     * Slimefun item registrations for its canonical outputs.
     */
    private void registerTransmutation(ItemGroup group, RecipeType type, SlimefunItemStack output, ItemStack... input) {
        if (input.length != 9) {
            throw new IllegalArgumentException("Divine Altar recipes require a 3x3 grid");
        }

        super.newRecipe(group, type, output, input);
        displayRecipes.add(new CustomItemStack(Material.KNOWLEDGE_BOOK,
                "&6Divine Altar: " + output.getItemId().replace('_', ' '),
                "&7Place in the 3x3 grid:",
                "&7Top: " + rowDescription(input, 0),
                "&7Middle: " + rowDescription(input, 3),
                "&7Bottom: " + rowDescription(input, 6),
                "&8Guide display only"));
        displayRecipes.add(output.clone());
    }

    private static String rowDescription(ItemStack[] input, int start) {
        return describe(input[start]) + " | "
                + describe(input[start + 1]) + " | "
                + describe(input[start + 2]);
    }

    private static String describe(ItemStack ingredient) {
        if (ingredient == null || ingredient.getType().isAir()) {
            return "-";
        }

        if (ingredient instanceof SlimefunItemStack slimefun) {
            return slimefun.getItemId().replace('_', ' ');
        }

        return ingredient.getType().name().replace('_', ' ');
    }

    @Nonnull
    @Override
    public List<ItemStack> getDisplayRecipes() {
        return List.copyOf(displayRecipes);
    }

    // {{{ Finish crafting
    @Override
    protected void finish(World w, Location l, BlockMenu menu, SlimefunItemStack item) {
        // A core item's registered crafting template is the canonical
        // metadata source (identity, texture, model and lore).
        SlimefunItem canonical = SlimefunItem.getById(item.getItemId());
        ItemStack result = canonical != null ? canonical.getRecipeOutput() : item.clone();
        result.setAmount(item.getAmount());

        // Schedule task
        new BukkitRunnable() {
            private int layer = 4;

            @Override
            public void run() {
                if (layer == 4) {
                    // Pre-craft
                    w.playSound(l, Sound.ENTITY_ILLUSIONER_PREPARE_MIRROR, 1, 1);
                    w.playSound(l, Sound.ITEM_LODESTONE_COMPASS_LOCK, 1.5F, 1);

                    // Decrease layer
                    layer--;
                } else if (layer > 0) {
                    // Pre-craft
                    w.playSound(l, Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1, 1);
                    w.playSound(l, Sound.ITEM_LODESTONE_COMPASS_LOCK, 1.5F, 1);
                    w.spawnParticle(Particle.FLASH, l, 2, 0.1, 0.1, 0.1, Color.WHITE);

                    // Decrease layer
                    layer--;
                } else {
                    // Cancel before delivering output: a failed visual effect must never rerun completion.
                    this.cancel();

                    // Output the item
                    ItemStack newItem = result.clone();

                    if (menu.fits(newItem, OUT_SLOTS)) {
                        menu.pushItem(newItem, OUT_SLOTS);
                    } else {
                        // Drop if it doesn't fit
                        w.dropItemNaturally(l.add(0, 0.5, 0), newItem);
                    }

                    // Post-craft
                    w.strikeLightningEffect(l.add(0, 0.5, 0));
                    w.playSound(l, Sound.ITEM_TRIDENT_THUNDER, 1, 1);
                    w.playSound(l, Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1, 1);
                    w.spawnParticle(Particle.FLASH, l, 5, 0.1, 0.1, 0.1, Color.WHITE);
                    w.spawnParticle(Particle.REVERSE_PORTAL, l, 300, 2, 2, 2);

                }
            }
        }.runTaskTimer(AlchimiaVitae.i(), 0, 30);
    }
    // }}}

}
