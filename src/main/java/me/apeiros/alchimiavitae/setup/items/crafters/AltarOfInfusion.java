package me.apeiros.alchimiavitae.setup.items.crafters;

import java.util.ArrayList;
import java.util.List;

import net.kyori.adventure.text.Component;

import javax.annotation.Nonnull;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.Configuration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;

import io.github.thebusybiscuit.slimefun4.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun4.implementation.SlimefunItems;
import me.apeiros.alchimiavitae.util.CustomItemStack;

import me.apeiros.alchimiavitae.AlchimiaUtils;
import me.apeiros.alchimiavitae.AlchimiaVitae;
import me.apeiros.alchimiavitae.setup.AlchimiaItems;
import me.apeiros.alchimiavitae.setup.items.crafters.AltarOfInfusion.Infusion;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;

public class AltarOfInfusion extends AbstractCrafter<Infusion> {

    // Slot where the tool is placed
    private static final int TOOL_SLOT = 10;

    public AltarOfInfusion(ItemGroup ig, DivineAltar divineAltar) {
        super(ig, AlchimiaItems.ALTAR_OF_INFUSION, AlchimiaUtils.RecipeTypes.DIVINE_ALTAR, new ItemStack[]{
                AlchimiaItems.EXP_CRYSTAL, SlimefunItems.WITHER_PROOF_GLASS, AlchimiaItems.EXP_CRYSTAL,
                SlimefunItems.REINFORCED_PLATE, new ItemStack(Material.BEACON), SlimefunItems.REINFORCED_PLATE,
                SlimefunItems.BLISTERING_INGOT_3, AlchimiaItems.DIVINE_ALTAR, SlimefunItems.BLISTERING_INGOT_3
        });

        // Add recipe to Divine Altar
        divineAltar.newRecipe(AlchimiaItems.ALTAR_OF_INFUSION, this.getRecipe());
    }

    // {{{ Set up effects
    @Override
    protected void newInstanceEffects(World w, Location l) {
        // End rod particles
        w.spawnParticle(Particle.END_ROD, l, 100, 0.5, 0.5, 0.5);
    }
    // }}}

    // {{{ Set up recipes
    // {{{ Add all recipes
    @Override
    protected void addDefaultRecipes() {
        // {{{ Prepare
        // Get plugin instance and config
        AlchimiaVitae instance = AlchimiaVitae.i();
        Configuration cfg = instance.getConfig();

        // Get config values
        boolean destructiveCritsEnabled = cfg.getBoolean("options.infusions.infusion-destructivecrits");
        boolean phantomCritsEnabled     = cfg.getBoolean("options.infusions.infusion-phantomcrits");
        boolean trueAimEnabled          = cfg.getBoolean("options.infusions.infusion-trueaim");
        boolean forcefulEnabled         = cfg.getBoolean("options.infusions.infusion-forceful");
        boolean volatileEnabled         = cfg.getBoolean("options.infusions.infusion-volatile");
        boolean healingEnabled          = cfg.getBoolean("options.infusions.infusion-healing");
        boolean autoReplantEnabled      = cfg.getBoolean("options.infusions.infusion-autoreplant");
        boolean totemStorageEnabled     = cfg.getBoolean("options.infusions.infusion-totemstorage");
        boolean knockbackEnabled        = cfg.getBoolean("options.infusions.infusion-knockback");

        // Create placeholder items
        CustomItemStack validMelee      = new CustomItemStack(Material.DIAMOND_SWORD, "&a&oA gold, iron, diamond,", "&a&oor netherite axe or sword");
        CustomItemStack validRanged     = new CustomItemStack(Material.BOW, "&a&oA bow or crossbow");
        CustomItemStack validHoe        = new CustomItemStack(Material.DIAMOND_HOE, "&a&oA gold, iron, diamond,", "&a&oor netherite hoe");
        CustomItemStack validChestplate = new CustomItemStack(Material.DIAMOND_CHESTPLATE, "&a&oA gold, iron, diamond, or", "&a&onetherite chestplate");
        CustomItemStack validFishingRod = new CustomItemStack(Material.FISHING_ROD, "&a&oA fishing rod");

        // Get ItemGroup and RecipeType
        ItemGroup ig = AlchimiaUtils.ItemGroups.INFUSIONS;
        RecipeType rt = AlchimiaUtils.RecipeTypes.INFUSION_ALTAR;
        // }}}

        // {{{ Melee weapons
        if (destructiveCritsEnabled) {
            this.newRecipe(ig, rt,
                // Out
                Infusion.DESTRUCTIVE_CRITS,

                // In
                new ItemStack[] {
                        new ItemStack(Material.TNT), SlimefunItems.EXPLOSIVE_PICKAXE, new ItemStack(Material.STONECUTTER),
                        AlchimiaItems.DARKSTEEL, validMelee, SlimefunItems.WITHER_PROOF_OBSIDIAN,
                        new ItemStack(Material.REDSTONE_BLOCK), SlimefunItems.WITHER_PROOF_OBSIDIAN, new ItemStack(Material.TNT)
                }
            );
        }

        if (phantomCritsEnabled) {
            this.newRecipe(ig, rt,
                Infusion.PHANTOM_CRITS,

                new ItemStack[] {
                    new ItemStack(Material.PHANTOM_MEMBRANE), SlimefunItems.MAGICAL_GLASS, new ItemStack(Material.PHANTOM_MEMBRANE),
                    AlchimiaItems.DARKSTEEL, validMelee, SlimefunItems.HARDENED_GLASS,
                    new ItemStack(Material.PHANTOM_MEMBRANE), AlchimiaItems.CONDENSED_SOUL, new ItemStack(Material.PHANTOM_MEMBRANE)
                }
            );
        }
        // }}}

        // {{{ Ranged weapons
        if (forcefulEnabled) {
            this.newRecipe(ig, rt,
                Infusion.FORCEFUL,

                new ItemStack[] {
                    SlimefunItems.ELECTRO_MAGNET, new ItemStack(Material.PISTON), SlimefunItems.STAFF_WIND,
                    SlimefunItems.INFUSED_MAGNET, validRanged, SlimefunItems.STEEL_THRUSTER,
                    SlimefunItems.ELECTRO_MAGNET, new ItemStack(Material.PISTON), SlimefunItems.TALISMAN_TRAVELLER
                }
            );
        }

        if (healingEnabled) {
            this.newRecipe(ig, rt,
                Infusion.HEALING,

                new ItemStack[] {
                    AlchimiaItems.BENEVOLENT_BREW, SlimefunItems.MEDICINE, SlimefunItems.VITAMINS,
                    AlchimiaItems.ILLUMIUM, validRanged, new ItemStack(Material.TOTEM_OF_UNDYING),
                    new ItemStack(Material.ENCHANTED_GOLDEN_APPLE), SlimefunItems.MEDICINE, SlimefunItems.MAGIC_SUGAR
                }
            );
        }

        if (trueAimEnabled) {
            this.newRecipe(ig, rt,
                Infusion.TRUE_AIM,

                new ItemStack[] {
                    SlimefunItems.SYNTHETIC_SHULKER_SHELL, SlimefunItems.INFUSED_MAGNET, SlimefunItems.STAFF_WIND,
                    AlchimiaItems.DARKSTEEL, validRanged, AlchimiaItems.EXP_CRYSTAL,
                    new ItemStack(Material.SHULKER_BOX), SlimefunItems.INFUSED_ELYTRA, SlimefunItems.STEEL_THRUSTER
                }
            );
        }

        if (volatileEnabled) {
            this.newRecipe(ig, rt,
                Infusion.VOLATILITY,

                new ItemStack[] {
                    new ItemStack(Material.BLAZE_ROD), SlimefunItems.STAFF_FIRE, SlimefunItems.TALISMAN_FIRE,
                    AlchimiaItems.DARKSTEEL, validRanged, SlimefunItems.LAVA_GENERATOR_2,
                    new ItemStack(Material.TNT), SlimefunItems.SYNTHETIC_DIAMOND, SlimefunItems.LAVA_CRYSTAL
                }
            );
        }
        // }}}

        // {{{ Chestplate
        if (totemStorageEnabled) {
            this.newRecipe(ig, rt,
                Infusion.TOTEM_BATTERY,

                new ItemStack[] {
                    SlimefunItems.NECROTIC_SKULL, AlchimiaItems.CONDENSED_SOUL, AlchimiaItems.BENEVOLENT_BREW,
                    AlchimiaItems.ILLUMIUM, validChestplate, AlchimiaItems.EXP_CRYSTAL,
                    SlimefunItems.ESSENCE_OF_AFTERLIFE, SlimefunItems.ENERGIZED_CAPACITOR, SlimefunItems.ESSENCE_OF_AFTERLIFE
                }
            );
        }
        // }}}

        // {{{ Fishing rod
        if (knockbackEnabled) {
            this.newRecipe(ig, rt,
                Infusion.KNOCKBACK,

                new ItemStack[] {
                    SlimefunItems.TALISMAN_WHIRLWIND, new ItemStack(Material.STICKY_PISTON), AlchimiaItems.EXP_CRYSTAL,
                    SlimefunItems.GRANDPAS_WALKING_STICK, validFishingRod, new ItemStack(Material.STICKY_PISTON),
                    new ItemStack(Material.SLIME_BALL), SlimefunItems.GRANDPAS_WALKING_STICK, SlimefunItems.TALISMAN_WHIRLWIND
                }
            );
        }
        // }}}

        // {{{ Hoe
        if (autoReplantEnabled) {
            this.newRecipe(ig, rt,
                Infusion.AUTO_REPLANT,

                new ItemStack[] {
                    new ItemStack(Material.COMPOSTER), AlchimiaItems.LIGHT_ESSENCE, new ItemStack(Material.WATER_BUCKET),
                    AlchimiaItems.ILLUMIUM, validHoe, SlimefunItems.FLUID_PUMP,
                    new ItemStack(Material.BONE_BLOCK), AlchimiaItems.LIGHT_MAGIC_PLANT, new ItemStack(Material.GRINDSTONE)
                }
            );
        }
        // }}}
    }
    // }}}

    // {{{ Add a new recipe
    @Override
    public void newRecipe(@Nonnull ItemGroup ig, @Nonnull RecipeType rt, @Nonnull Infusion output, @Nonnull ItemStack... input) {
        ItemStack[] newInput = new ItemStack[8];

        // Add outer items (items excluding middle slot) to new recipe
        int i = 0;
        int newI = 0;
        for (ItemStack stack : input) {
            // 0 1 2
            // 3 4 5
            // 6 7 8
            // Exclude middle item
            if (i != 4) {
                newInput[newI] = stack;
                newI++;
            }

            i++;
        }

        // Add the recipe to the map
        this.recipes.put(output, newInput);

        // Register guide item
        new SlimefunItem(ig, output.guideItem(), rt, input).register(AlchimiaVitae.i());
    }
    // }}}
    // }}}

    // {{{ Begin crafting
    @Override
    protected void craft(@Nonnull Block b, @Nonnull BlockMenu menu, @Nonnull Player p) {
        // {{{ Getting input
        ItemStack[] input = new ItemStack[8];

        int index = 0;
        for (int i : IN_SLOTS) {
            if (i != TOOL_SLOT) {
                input[index] = menu.getItemInSlot(i);
                index++;
            }
        }

        // Get expected infusion
        Infusion infusion = this.recipes.get(input);

        // Make sure the recipe is valid
        if (infusion == null) {
            p.sendMessage(AlchimiaUtils.format("<red>That recipe is invalid!"));
            return;
        }
        // }}}

        // {{{ Checks
        // Get the tool
        ItemStack tool = menu.getItemInSlot(TOOL_SLOT);

        // Make sure there is a tool
        // Infusion consumes one tool but creates one infused output. Never capture a
        // stacked input as a single output, or carry unrelated stack contents forward.
        if (tool == null || tool.getType().isAir() || tool.getAmount() != 1) {
            p.sendMessage(AlchimiaUtils.format("<red>There is nothing to infuse!"));
            return;
        }

        ItemMeta meta = tool.getItemMeta();
        if (meta == null) {
            p.sendMessage(AlchimiaUtils.format("<red>There is nothing to infuse!"));
            return;
        }

        // Make sure the tool is valid
        if (!Infusion.ANY.canApply(tool)) {
            p.sendMessage(AlchimiaUtils.format("<red>You cannot infuse that item!"));
            return;
        }

        PersistentDataContainer pdc = meta.getPersistentDataContainer();

        // Make sure the tool is not already infused
        if (Infusion.ANY.has(pdc)) {
            p.sendMessage(AlchimiaUtils.format("<red>This item already has an infusion!"));
            return;
        }

        // Make sure the infusion is applicable to the tool
        if (!infusion.canApply(tool)) {
            p.sendMessage(AlchimiaUtils.format("<red>You cannot apply that infusion to this item!"));
            return;
        }
        // }}}

        // Never mutate the original slot before every ingredient is admitted.
        // finish() prepares a detached output, then commits the physical inputs.
        // Finish crafting
        this.finish(b.getWorld(), b.getLocation().add(0.5, 0.5, 0.5), menu, infusion);
    }
    // }}}

    // {{{ Finish crafting
    /**
     * Only the returned clone may receive an infusion marker or lore. A menu
     * getter may hand us a live Inventory ItemStack; mutating it before a
     * successful consume can leave the original infused or create two outputs.
     */
    private static ItemStack prepareInfusedCopy(ItemStack source, Infusion infusion) {
        if (source == null || source.getType().isAir() || source.getAmount() != 1 || !infusion.canApply(source)) {
            return null;
        }

        ItemStack tool = source.clone();
        ItemMeta meta = tool.getItemMeta();
        if (meta == null) {
            return null;
        }
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        if (Infusion.ANY.has(pdc)) {
            return null;
        }
        infusion.apply(pdc);

        List<Component> lore = meta.lore() != null ? new ArrayList<>(meta.lore()) : new ArrayList<>();
        lore.add(Component.empty());
        lore.add(AlchimiaUtils.legacyComponent(AlchimiaUtils.format("<gray>Infusion:")));
        lore.add(AlchimiaUtils.legacyComponent(AlchimiaUtils.format("<dark_gray>› " + infusion.lore())));
        meta.lore(lore);
        return tool.setItemMeta(meta) ? tool : null;
    }

    @Override
    protected void finish(World w, Location l, BlockMenu menu, Infusion infusion) {
        // Capture the untouched source before preparing a detached copy.
        ItemStack original = menu.getItemInSlot(TOOL_SLOT);
        if (original == null || original.getType().isAir() || original.getAmount() != 1) {
            return;
        }
        ItemStack originalSnapshot = original.clone();
        ItemStack tool = prepareInfusedCopy(originalSnapshot, infusion);
        if (tool == null) {
            return;
        }

        // A menu/craft callback may have changed a slot during preparation.
        // Recheck the exact source and all eight ingredient identities before
        // consuming anything. This does not claim a durable multi-slot transaction.
        ItemStack[] currentRecipe = new ItemStack[8];
        int index = 0;
        for (int slot : IN_SLOTS) {
            ItemStack ingredient = menu.getItemInSlot(slot);
            if (ingredient == null || ingredient.getType().isAir() || ingredient.getAmount() <= 0) {
                return;
            }
            if (slot == TOOL_SLOT) {
                if (!originalSnapshot.equals(ingredient)) {
                    return;
                }
            } else {
                currentRecipe[index++] = ingredient;
            }
        }
        if (this.recipes.get(currentRecipe) != infusion) {
            return;
        }

        // Existing consumption order and exact quantities are unchanged.
        for (int slot : IN_SLOTS) {
            menu.consumeItem(slot, 1);
        }

        // Schedule task
        new BukkitRunnable() {
            private int layer = 3;

            @Override
            public void run() {
                if (layer == 3) {
                    // Pre-craft
                    w.playSound(l, Sound.ENTITY_ILLUSIONER_PREPARE_MIRROR, 1, 1);
                    w.playSound(l, Sound.BLOCK_BEACON_POWER_SELECT, 1.5F, 1);
                    w.spawnParticle(Particle.FLASH, l, 2, 0.1, 0.1, 0.1, Color.WHITE);

                    // Decrease layer
                    layer--;
                } else if (layer == 2) {
                    // Pre-craft
                    w.playSound(l, Sound.ENTITY_ILLUSIONER_CAST_SPELL, 1, 1);
                    w.playSound(l, Sound.BLOCK_CONDUIT_ATTACK_TARGET, 0.5F, 1);
                    w.playSound(l, Sound.ENTITY_ILLUSIONER_PREPARE_BLINDNESS, 1, 1);
                    w.playSound(l, Sound.ITEM_TOTEM_USE, 0.1F, 1);
                    w.playSound(l, Sound.BLOCK_BEACON_POWER_SELECT, 0.3F, 1);
                    w.playSound(l, Sound.BLOCK_LODESTONE_PLACE, 1.5F, 1);
                    w.spawnParticle(Particle.FLASH, l, 2, 0.1, 0.1, 0.1, Color.WHITE);

                    // Decrease layer
                    layer--;
                } else if (layer == 1) {
                    // Pre-craft
                    w.playSound(l, Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1, 1);
                    w.playSound(l, Sound.BLOCK_CONDUIT_ATTACK_TARGET, 1.5F, 1);
                    w.playSound(l, Sound.ITEM_LODESTONE_COMPASS_LOCK, 1.5F, 1);
                    w.playSound(l, Sound.BLOCK_BEACON_POWER_SELECT, 0.3F, 1);
                    w.playSound(l, Sound.ITEM_TOTEM_USE, 0.3F, 1);
                    w.spawnParticle(Particle.FLASH, l, 2, 0.1, 0.1, 0.1, Color.WHITE);

                    // Decrease layer
                    layer--;
                } else {
                    // Cancel before delivering output: a failed visual effect must never rerun completion.
                    this.cancel();

                    // Output the item. If an insertion only partially succeeds,
                    // preserve its exact remainder instead of discarding it.
                    if (menu.fits(tool, OUT_SLOTS)) {
                        ItemStack remainder = menu.pushItem(tool, OUT_SLOTS);
                        if (remainder != null && !remainder.getType().isAir() && remainder.getAmount() > 0) {
                            w.dropItemNaturally(l.clone().add(0, 0.5, 0), remainder);
                        }
                    } else {
                        // Drop if it doesn't fit, without moving the visual-effects anchor.
                        w.dropItemNaturally(l.clone().add(0, 0.5, 0), tool);
                    }

                    // Post-craft
                    w.strikeLightningEffect(l.add(0, 0.5, 0));
                    w.playSound(l, Sound.ITEM_TRIDENT_THUNDER, 0.5F, 1);
                    w.playSound(l, Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1, 1);
                    w.playSound(l, Sound.BLOCK_BEACON_ACTIVATE, 1, 1);
                    w.playSound(l, Sound.ITEM_TOTEM_USE, 0.5F, 1);
                    w.spawnParticle(Particle.END_ROD, l, 5, 0, 8, 0);
                    w.spawnParticle(Particle.PORTAL, l, 300, 2, 2, 2);

                }
            }
        }.runTaskTimer(AlchimiaVitae.i(), 0, 30);
    }
    // }}}

    // {{{ Infusions
    public enum Infusion {

        // {{{ Enum values
        // {{{ Melee weapons
        DESTRUCTIVE_CRITS(
                "infusion_destructivecrits",
                "<red><bold>Destructive Criticals",

                new SlimefunItemStack("AV_DESTRUCTIVE_CRITS_INFUSION", Material.TNT, "&c&lDestructive Criticals",
                        "&4Grants a small chance to give your opponent",
                        "&4negative status effects on a critical hit,",
                        "&4as well as deal additional damage to armor.")),

        PHANTOM_CRITS (
                "infusion_phantomcrits",
                "<aqua>Phantom Criticals",

                new SlimefunItemStack("AV_PHANTOM_CRITS_INFUSION", Material.PHANTOM_MEMBRANE, "&bPhantom Criticals",
                        "&7Grants a small chance to deal extra damage",
                        "&7on a critical hit, which bypasses armor")),
        // }}}

        // {{{ Ranged weapons
        FORCEFUL(
                "infusion_forceful",
                "<dark_green>Forceful",

                new SlimefunItemStack("AV_FORCEFUL_INFUSION", Material.PISTON, "&2Forceful",
                        "&2Grants the ability to fire arrows that",
                        "&2travel further and deal more damage")),

        HEALING(
                "infusion_healing",
                "<red>Healing",

                new SlimefunItemStack("AV_HEALING_INFUSION", Material.REDSTONE, "&cHealing",
                        "&cGrants the ability to heal hit",
                        "&ctargets instead of harming them")),

        TRUE_AIM(
                "infusion_trueaim",
                "<light_purple>True Aim",

                new SlimefunItemStack("AV_TRUE_AIM_INFUSION", Material.SHULKER_SHELL, "&dTrue Aim",
                        "&5Grants the ability to fire arrows",
                        "&5that are not affected by gravity")),

        VOLATILITY(
                "infusion_volatile",
                "<dark_red><bold>Volatility",

                new SlimefunItemStack("AV_VOLATILE_INFUSION", Material.FIRE_CHARGE, "&4&lVolatility",
                        "&cGrants the ability to shoot fireballs")),
        // }}}

        // {{{ Chestplate
        TOTEM_BATTERY(
                "infusion_totemstorage",
                "<gold><bold>Battery of Totems",

                new SlimefunItemStack("AV_TOTEM_BATTERY_INFUSION", Material.TOTEM_OF_UNDYING, "&6&lTotem Battery",
                        "&6Stores up to 8 Totems of Undying which will resurrect you",
                        "&eStore a totem by &7&lShift-Right-Clicking &ewhile holding",
                        "&eone and while an infused chestplate is worn")),
        // }}}

        // {{{ Fishing rod
        KNOCKBACK(
                "infusion_knockback",
                "<green>Knockback",

                new SlimefunItemStack("AV_KNOCKBACK_INFUSION", Material.SLIME_BALL, "&aKnockback",
                        "&aPushes targets away instead",
                        "&aof pulling them towards you")),
        // }}}

        // {{{ Hoe
        AUTO_REPLANT(
                "infusion_autoreplant",
                "<green>Automatic Re-plant",

                new SlimefunItemStack("AV_AUTO_REPLANT_INFUSION", Material.WHEAT, "&aAutomatic Re-plant",
                        "&2Grants the ability to automatically replant",
                        "&2fully grown crops when harvesting them")),
        // }}}

        // Dummy value for checking if an item is infusable in general
        ANY("infusion_dummy_any", "", null);
        // }}}

        // {{{ Fields & constructors
        private final NamespacedKey key;
        private final String lore;
        private final SlimefunItemStack guideItem;

        Infusion(String key, String lore, SlimefunItemStack guideItem) {
            this.key = AlchimiaUtils.createKey(key);
            this.lore = lore;
            this.guideItem = guideItem;
        }

        // Get the key
        public NamespacedKey key() {
            return this.key;
        }

        // Get the lore
        public String lore() {
            return this.lore;
        }

        // Get the guide item
        public SlimefunItemStack guideItem() {
            return this.guideItem;
        }
        // }}}

        // {{{ Check if an infusion can be applied to a tool
        public boolean canApply(@Nonnull ItemStack tool) {
            Material mat = tool.getType();

            return switch (mat) {
                // Melee weapons
                case GOLDEN_AXE,
                     IRON_AXE,
                     DIAMOND_AXE,
                     NETHERITE_AXE,
                     GOLDEN_SWORD,
                     IRON_SWORD,
                     DIAMOND_SWORD,
                     NETHERITE_SWORD -> AlchimiaUtils.equalsAny(this, ANY, DESTRUCTIVE_CRITS, PHANTOM_CRITS);

                // Ranged weapons
                case BOW, CROSSBOW -> AlchimiaUtils.equalsAny(this, ANY, FORCEFUL, HEALING, TRUE_AIM, VOLATILITY);

                // Chestplates
                case GOLDEN_CHESTPLATE,
                     IRON_CHESTPLATE,
                     DIAMOND_CHESTPLATE,
                     NETHERITE_CHESTPLATE -> AlchimiaUtils.equalsAny(this, ANY, TOTEM_BATTERY);

                // Fishing rod
                case FISHING_ROD -> AlchimiaUtils.equalsAny(this, ANY, KNOCKBACK);

                // Hoes
                case GOLDEN_HOE,
                     IRON_HOE,
                     DIAMOND_HOE,
                     NETHERITE_HOE -> AlchimiaUtils.equalsAny(this, ANY, AUTO_REPLANT);

                default -> false;
            };
        }
        // }}}

        // {{{ Check and apply infusions
        public boolean has(@Nonnull PersistentDataContainer pdc) {
            if (this == ANY) {
                // ANY is a query, never an infusion marker. Refuse all registered
                // infusion keys, even when old plugins stored an unexpected type.
                for (Infusion infusion : values()) {
                    if (infusion != ANY && pdc.has(infusion.key())) {
                        return true;
                    }
                }
                return false;
            }
            if (this == TOTEM_BATTERY) {
                if (pdc.has(this.key(), PersistentDataType.INTEGER)) return true;
            } else {
                if (pdc.has(this.key(), PersistentDataType.BYTE)) return true;
            }

            return false;
        }

        public void apply(@Nonnull PersistentDataContainer pdc) {
            if (this == TOTEM_BATTERY) {
                pdc.set(this.key(), PersistentDataType.INTEGER, 0);
            } else {
                pdc.set(this.key(), PersistentDataType.BYTE, (byte) 1);
            }
        }
        // }}}

        // {{{ Battery of Totems-specific methods
        // Get the number of totems stored
        public int getTotems(@Nonnull PersistentDataContainer pdc) {
            // Make sure the infusion is the Battery of Totems
            if (this != TOTEM_BATTERY)
                return -1;

            Integer totems = pdc.get(this.key(), PersistentDataType.INTEGER);
            return totems != null ? totems : 0;
        }

        // Set the number of totems stored
        public void setTotems(@Nonnull PersistentDataContainer pdc, int n) {
            // Make sure the infusion is the Battery of Totems
            if (this != TOTEM_BATTERY)
                return;

            pdc.set(this.key(), PersistentDataType.INTEGER, n);
        }
        // }}}

    }
    // }}}

}
