#!/usr/bin/env python3
"""Fail-closed admission and detached-tool custody for actual AltarOfInfusion source.

This is a source regression gate. Native Paper menu/callback, restart, or Folia
owner tests are separate mandatory release evidence.
"""
from pathlib import Path
import unittest

SOURCE = Path(__file__).resolve().parents[1] / (
    "src/main/java/me/apeiros/alchimiavitae/setup/items/crafters/AltarOfInfusion.java"
)


def admission_is_safe(source: str) -> bool:
    try:
        craft = source.split("protected void craft(@Nonnull Block b,", 1)[1].split(
            "private static ItemStack prepareInfusedCopy(", 1
        )[0]
        prepare = source.split("private static ItemStack prepareInfusedCopy(", 1)[1].split(
            "protected void finish(", 1
        )[0]
        finish = source.split("protected void finish(", 1)[1].split(
            "// {{{ Infusions", 1
        )[0]
        check = craft.index("tool == null || tool.getType().isAir() || tool.getAmount() != 1")
        meta = craft.index("ItemMeta meta = tool.getItemMeta()")
        pdc_check = craft.index("if (Infusion.ANY.has(pdc))")
        admitted = craft.index("this.finish(")
        if not check < meta < pdc_check < admitted:
            return False
        # Source never gains its infused PDC/lore until after physical consumption.
        if any(s in craft for s in ("infusion.apply(pdc)", "tool.setItemMeta(meta)", "menu.consumeItem(")):
            return False
        clone = prepare.index("ItemStack tool = source.clone()")
        pdc = prepare.index("PersistentDataContainer pdc = meta.getPersistentDataContainer()")
        recheck = prepare.index("if (Infusion.ANY.has(pdc))")
        apply = prepare.index("infusion.apply(pdc)")
        save = prepare.index("return tool.setItemMeta(meta) ? tool : null")
        if not clone < pdc < recheck < apply < save:
            return False
        prep_start = finish.index("ItemStack originalSnapshot = original.clone()")
        prep = finish.index("prepareInfusedCopy(originalSnapshot, infusion)")
        check_owner = finish.index("originalSnapshot.equals(ingredient)")
        check_recipe = finish.index("this.recipes.get(currentRecipe) != infusion")
        consume = finish.index("menu.consumeItem(slot, 1)")
        schedule = finish.index("scheduleCosmeticEffects(l, task ->")
        if not prep_start < prep < check_owner < check_recipe < consume < schedule:
            return False
        if "for (int slot : IN_SLOTS)" not in finish[:schedule]:
            return False
        # The infused result must settle before cosmetic scheduling,
        # and the delayed body may never enqueue another copy.
        publish = finish.index("deliverPreparedOutput(w, l, menu, tool)")
        if not consume < publish < schedule or finish[schedule:].count("deliverPreparedOutput") != 0:
            return False
        shared = (SOURCE.parent / "AbstractCrafter.java").read_text(encoding="utf-8")
        if ("ItemStack remainder = menu.pushItem(output, OUT_SLOTS)" not in shared
                or "world.dropItemNaturally(anchor.clone().add(0, 0.5, 0), remainder)" not in shared
                or "menu.locked() || !menu.fits(output, OUT_SLOTS)" not in shared):
            return False
        infusions = source.split("public boolean has(@Nonnull PersistentDataContainer pdc)", 1)[1].split(
            "public void apply(@Nonnull PersistentDataContainer pdc)", 1
        )[0]
        marker = infusions.index("if (this == ANY)")
        all_keys = infusions.index("for (Infusion infusion : values())")
        exists = infusions.index("infusion != ANY && pdc.has(infusion.key())")
        typed = infusions.index("if (this == TOTEM_BATTERY)")
        return marker < all_keys < exists < typed and "return true;" in infusions[exists:typed] and (
            "return false;" in infusions[exists:typed]
        )
    except (ValueError, IndexError):
        return False


class InfusionAdmissionTest(unittest.TestCase):
    def test_actual_source_enforces_all_guards(self):
        self.assertTrue(admission_is_safe(SOURCE.read_text(encoding="utf-8")))

    def test_mutations_are_rejected_independently(self):
        source = SOURCE.read_text(encoding="utf-8")
        mutations = (
            (" || tool.getAmount() != 1", ""),
            ("ItemStack tool = source.clone()", "ItemStack tool = source"),
            ("if (Infusion.ANY.has(pdc))", "if (false)"),
            ("return tool.setItemMeta(meta) ? tool : null", "return tool"),
            ("originalSnapshot.equals(ingredient)", "true"),
            ("this.recipes.get(currentRecipe) != infusion", "false"),
            ("menu.consumeItem(slot, 1)", "/* skipped */"),
            ("deliverPreparedOutput(w, l, menu, tool)", "/* intentionally skipped payout */"),
            ("pdc.has(infusion.key())", "pdc.has(this.key())"),
            ("infusion != ANY && ", ""),
            ("for (Infusion infusion : values())", "for (Infusion infusion : new Infusion[0])"),
        )
        for before, after in mutations:
            with self.subTest(mutant=before):
                self.assertIn(before, source)
                self.assertFalse(admission_is_safe(source.replace(before, after, 1)))

    def test_prior_in_place_mutation_is_rejected(self):
        source = SOURCE.read_text(encoding="utf-8")
        old = "        // Never mutate the original slot before every ingredient is admitted."
        unsafe = source.replace(old, "        tool.setItemMeta(meta);", 1)
        self.assertIn("tool.setItemMeta(meta)", unsafe)
        self.assertFalse(admission_is_safe(unsafe))


if __name__ == "__main__":
    unittest.main()
