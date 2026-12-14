package me.apeiros.alchimiavitae.setup.items.potions;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

import io.github.thebusybiscuit.slimefun4.api.items.ItemGroup;

import me.apeiros.alchimiavitae.AlchimiaUtils;
import me.apeiros.alchimiavitae.AlchimiaVitae;
import me.apeiros.alchimiavitae.setup.AlchimiaItems;
import me.apeiros.alchimiavitae.setup.items.crafters.CosmicCauldron;

public class PotionOfOsmosis extends AbstractListenerPotion {

    public PotionOfOsmosis(ItemGroup ig, CosmicCauldron cauldron) {
        super(ig, AlchimiaItems.POTION_OF_OSMOSIS, AlchimiaUtils.RecipeTypes.COSMIC_CAULDRON, new ItemStack[] {
                AlchimiaItems.EXP_CRYSTAL, new ItemStack(Material.NETHERITE_SCRAP), AlchimiaItems.EXP_CRYSTAL,
                AlchimiaItems.DARK_ESSENCE, new ItemStack(Material.HONEY_BOTTLE), AlchimiaItems.LIGHT_ESSENCE,
                AlchimiaItems.DARKSTEEL, new ItemStack(Material.DRAGON_BREATH), AlchimiaItems.ILLUMIUM
        }, cauldron);
    }

    // {{{ Handle potion drink
    @EventHandler(ignoreCancelled = true)
    public void onDrink(PlayerItemConsumeEvent e) {
        ItemStack potion = e.getItem();

        // Make sure the potion is similar to this one
        if (!this.isSimilar(potion))
            return;

        // Cancel the event to prevent the potion from being consumed normally
        e.setCancelled(true);

        Player p = e.getPlayer();
        Collection<PotionEffect> effects = List.copyOf(p.getActivePotionEffects());

        // Make sure the player has effects
        if (effects.isEmpty()) {
            p.sendMessage(AlchimiaUtils.format("<red>There are no effects to absorb!"));
            return;
        }

        // Make a new potion
        ItemStack newPotion = AlchimiaUtils.makePotion(
                "AV_CORUSCATING_POTION",
                AlchimiaUtils.format("<gradient:#6fe3e1:#53e6a6>Coruscating Potion</gradient>"),
                Color.FUCHSIA, effects, false,
                "&aCreated from a",
                AlchimiaUtils.format("<gradient:#6274e7:#8752a3>Potion of Osmosis</gradient>"),
                "", AlchimiaUtils.itemType("Potion"));


        // Prepare output first, then consume exactly ONE potion from the hand
        // that originated this event. Never consume a different matching stack.
        if (newPotion == null || newPotion.getType().isAir() || newPotion.getAmount() <= 0) {
            return;
        }
        EquipmentSlot hand = e.getHand();
        if (hand != EquipmentSlot.HAND && hand != EquipmentSlot.OFF_HAND) {
            return;
        }
        ItemStack held = hand == EquipmentSlot.HAND
                ? p.getInventory().getItemInMainHand()
                : p.getInventory().getItemInOffHand();
        if (held == null || held.getType().isAir() || held.getAmount() <= 0 || !this.isSimilar(held)) {
            return;
        }
        ItemStack original = held.clone();
        ItemStack remainder = original.getAmount() == 1 ? new ItemStack(Material.AIR) : original.clone();
        if (original.getAmount() > 1) {
            remainder.setAmount(original.getAmount() - 1);
        }
        ItemStack current = hand == EquipmentSlot.HAND
                ? p.getInventory().getItemInMainHand()
                : p.getInventory().getItemInOffHand();
        if (!original.equals(current)) {
            return;
        }
        if (hand == EquipmentSlot.HAND) {
            p.getInventory().setItemInMainHand(remainder);
        } else {
            p.getInventory().setItemInOffHand(remainder);
        }
        for (PotionEffect effect : effects) {
            p.removePotionEffect(effect.getType());
        }
        // Deliver NOW on the player owner's consume callback. Partial insert
        // remainders are exact: dropping the entire result would duplicate it.
        Map<Integer, ItemStack> leftovers = p.getInventory().addItem(newPotion.clone());
        for (ItemStack left : leftovers.values()) {
            if (left != null && !left.getType().isAir() && left.getAmount() > 0) {
                p.getWorld().dropItemNaturally(p.getLocation(), left);
            }
        }

        // {{{ Finish
        final int[] layer = {2};
        try {
            p.getScheduler().runAtFixedRate(AlchimiaVitae.i(), task -> {
                World w = p.getWorld();
                Location l = p.getLocation();

                if (layer[0] == 2) {
                    // Effects
                    w.playSound(l, Sound.BLOCK_BREWING_STAND_BREW, 1, 1);

                    // Decrease layer
                    layer[0]--;
                } else if (layer[0] == 1) {
                    // Effects
                    w.playSound(l, Sound.BLOCK_BEACON_ACTIVATE, 1, 1);

                    // Decrease layer
                    layer[0]--;
                } else {
                    // Effects
                    w.playSound(l, Sound.ITEM_BOTTLE_FILL_DRAGONBREATH, 1, 1);
                    w.playSound(l, Sound.ITEM_BOTTLE_FILL, 1, 1);
                    w.playSound(l, Sound.ITEM_TOTEM_USE, 0.6F, 1);
                    w.spawnParticle(Particle.END_ROD, l, 60, 1, 1, 1);

                    // Payout was already settled before visual scheduling.
                    task.cancel();
                }
            }, null, 1L, 30L);
        } catch (RuntimeException failure) {
            // Failure to play sounds cannot refund/replay the paid-for potion.
            AlchimiaVitae.i().getLogger().log(Level.WARNING,
                    "Skipped visual-only Osmosis effects after delivering the potion", failure);
        }
        // }}}
    }
    // }}}

}
