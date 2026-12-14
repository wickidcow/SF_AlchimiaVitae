#!/usr/bin/env python3
"""Exact-hand Osmosis payment and player-owner visual source-contract tests.

These are source invariants, not native Folia or abrupt-crash evidence.
"""
from pathlib import Path
import unittest

SOURCE = (Path(__file__).resolve().parents[1] /
          "src/main/java/me/apeiros/alchimiavitae/setup/items/potions/PotionOfOsmosis.java")


def safe(source: str) -> bool:
    try:
        code = source.split("public void onDrink(", 1)[1]
        checked = code.index("if (!this.isSimilar(potion))")
        cancelled = code.index("e.setCancelled(true)")
        effects = code.index("List.copyOf(p.getActivePotionEffects())")
        prepared = code.index("ItemStack newPotion = AlchimiaUtils.makePotion(")
        origin = code.index("EquipmentSlot hand = e.getHand()")
        original = code.index("ItemStack original = held.clone()")
        still_owned = code.index("if (!original.equals(current))")
        debit_main = code.index("p.getInventory().setItemInMainHand(remainder)")
        debit_off = code.index("p.getInventory().setItemInOffHand(remainder)")
        clear_effects = code.index("p.removePotionEffect(effect.getType())")
        payout = code.index("p.getInventory().addItem(newPotion.clone())")
        drop = code.index("p.getWorld().dropItemNaturally(p.getLocation(), left)")
        schedule = code.index("p.getScheduler().runAtFixedRate(AlchimiaVitae.i(), task ->")
        ending = code.index("task.cancel()")
        if not (checked < cancelled < effects < prepared < origin < original <
                still_owned < debit_main < debit_off < clear_effects < payout < drop < schedule < ending):
            return False
        if not all(x in code[:schedule] for x in (
                "EquipmentSlot.HAND && hand != EquipmentSlot.OFF_HAND",
                "held.getAmount() <= 0 || !this.isSimilar(held)",
                "original.getAmount() == 1 ? new ItemStack(Material.AIR) : original.clone()",
                "remainder.setAmount(original.getAmount() - 1)",
                "Map<Integer, ItemStack> leftovers",
                "for (ItemStack left : leftovers.values())",
                "left.getAmount() > 0")):
            return False
        if "}, null, 1L, 30L)" not in code[schedule:] or "catch (RuntimeException failure)" not in code[schedule:]:
            return False
        if any(x in code for x in ("BukkitRunnable", ".runTaskTimer(", "removeItem(potion)")):
            return False
        delayed = code[schedule:]
        if any(x in delayed for x in ("p.getInventory().addItem(", "removePotionEffect(", "setItemInMainHand(", "setItemInOffHand(")):
            return False
        return True
    except (ValueError, IndexError):
        return False


class OsmosisOwnerCustodyTest(unittest.TestCase):
    def test_real_java_source_separates_payment_from_visuals(self):
        self.assertTrue(safe(SOURCE.read_text(encoding="utf-8")))

    def test_mutations_cannot_weaken_owner_payment_or_delivery(self):
        source = SOURCE.read_text(encoding="utf-8")
        mutations = (
            ("e.getHand()", "EquipmentSlot.HAND"),
            ("EquipmentSlot.HAND && hand != EquipmentSlot.OFF_HAND", "EquipmentSlot.HAND"),
            ("!original.equals(current)", "false"),
            ("new ItemStack(Material.AIR)", "original.clone()"),
            ("original.getAmount() - 1", "original.getAmount()"),
            ("p.getInventory().setItemInOffHand(remainder)", "/* no offhand debit */"),
            ("p.removePotionEffect(effect.getType())", "/* effects unchanged */"),
            ("p.getInventory().addItem(newPotion.clone())", "/* no payout */"),
            ("p.getWorld().dropItemNaturally(p.getLocation(), left)", "/* discard remainder */"),
            ("p.getScheduler().runAtFixedRate(AlchimiaVitae.i(), task ->", "Bukkit.getScheduler().runTaskTimer("),
            ("}, null, 1L, 30L)", "}, null, 0L, 30L)"),
            ("task.cancel()", "/* effects never stop */"),
        )
        for old, new in mutations:
            with self.subTest(mutant=old):
                self.assertIn(old, source)
                self.assertFalse(safe(source.replace(old, new, 1)))


if __name__ == "__main__":
    unittest.main()
