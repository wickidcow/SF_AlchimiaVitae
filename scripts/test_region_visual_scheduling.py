#!/usr/bin/env python3
"""Fail closed if altar effects leave their owning Paper/Folia world region.

The craft output must already be settled before visual scheduling and cannot
be duplicated from a timer callback. This is source protection, not Folia native
gameplay proof.
"""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
CRAFTERS = ROOT / "src/main/java/me/apeiros/alchimiavitae/setup/items/crafters"
NAMES = ("DivineAltar.java", "CosmicCauldron.java", "AltarOfInfusion.java")


def contract(shared, sources):
    if shared.count("Bukkit.getRegionScheduler().runAtFixedRate(") != 1:
        return False
    if "AlchimiaVitae.i(), anchor.clone(), effect, 1L, 30L" not in shared:
        return False
    if "catch (RuntimeException failure)" not in shared:
        return False
    if shared.count("void scheduleCosmeticEffects(") != 1:
        return False
    for name, source in sources.items():
        if source.count("scheduleCosmeticEffects(l, task ->") != 1:
            return False
        if source.count("deliverPreparedOutput(w, l, menu,") != 1:
            return False
        if "BukkitRunnable" in source or ".runTaskTimer(" in source:
            return False
        if source.count("task.cancel();") != 1:
            return False
        if "final int[] layer = {" not in source:
            return False
        if "layer[0]--;" not in source:
            return False
        finish = source.split("protected void finish(", 1)[-1]
        first = finish.index("deliverPreparedOutput(w, l, menu,")
        visual = finish.index("scheduleCosmeticEffects(l, task ->")
        if not first < visual:
            return False
        delayed = finish[visual:]
        if any(x in delayed for x in ("deliverPreparedOutput(", "menu.pushItem(", "menu.consumeItem(")):
            return False
        if name in ("AltarOfInfusion.java", "DivineAltar.java"):
            if "w.strikeLightningEffect(l.clone().add(0, 0.5, 0))" not in delayed:
                return False
    return True


class FoliaVisualSafetyTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.shared = (CRAFTERS / "AbstractCrafter.java").read_text(encoding="utf-8")
        cls.sources = {name: (CRAFTERS / name).read_text(encoding="utf-8") for name in NAMES}

    def test_cosmetic_effects_are_region_owned_and_separate_from_payout(self):
        self.assertTrue(contract(self.shared, self.sources))

    def test_scheduler_mutation_and_repeated_payout_are_refused(self):
        mutations = (
            ("Bukkit.getRegionScheduler().runAtFixedRate(", "Bukkit.getScheduler().runTaskTimer("),
            ("anchor.clone(), effect, 1L, 30L", "anchor, effect, 1L, 30L"),
            ("effect, 1L, 30L", "effect, 0L, 30L"),
            ("catch (RuntimeException failure)", "if (false)"),
        )
        for before, after in mutations:
            with self.subTest(mutant=before):
                self.assertIn(before, self.shared)
                self.assertFalse(contract(self.shared.replace(before, after, 1), self.sources))
        for name, source in self.sources.items():
            for before, after in (
                ("task.cancel();", "/* no cancellation */"),
                ("scheduleCosmeticEffects(l, task ->", "new BukkitRunnable() {"),
                ("deliverPreparedOutput(w, l, menu,", "/* output omitted */ ("),
            ):
                with self.subTest(crafter=name, mutated=before):
                    self.assertIn(before, source)
                    changed = {**self.sources, name: source.replace(before, after, 1)}
                    self.assertFalse(contract(self.shared, changed))


if __name__ == "__main__":
    unittest.main()
