#!/usr/bin/env python3
"""Fail-closed admission guards for the real AltarOfInfusion source.

These are source regression controls, not native server/restart evidence.
"""
from pathlib import Path
import unittest

SOURCE = Path(__file__).resolve().parents[1] / (
    "src/main/java/me/apeiros/alchimiavitae/setup/items/crafters/AltarOfInfusion.java"
)


def admission_is_safe(source: str) -> bool:
    try:
        craft = source.split("protected void craft(@Nonnull Block b,", 1)[1].split(
            "protected void finish(", 1
        )[0]
        check = craft.index("tool == null || tool.getType().isAir() || tool.getAmount() != 1")
        meta = craft.index("ItemMeta meta = tool.getItemMeta()")
        pdc_check = craft.index("if (Infusion.ANY.has(pdc))")
        apply = craft.index("infusion.apply(pdc)")
        saved = craft.index("if (!tool.setItemMeta(meta))")
        finish = craft.index("this.finish(")
        if not (check < meta < pdc_check < apply < saved < finish):
            return False
        failed_write = craft[saved:finish]
        if "return;" not in failed_write or "p.sendMessage(" not in failed_write:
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
    def test_actual_source_enforces_all_three_guards(self):
        self.assertTrue(admission_is_safe(SOURCE.read_text(encoding="utf-8")))

    def test_mutations_are_rejected_independently(self):
        source = SOURCE.read_text(encoding="utf-8")
        mutations = (
            (" || tool.getAmount() != 1", ""),
            ("if (!tool.setItemMeta(meta))", "if (false)"),
            ("pdc.has(infusion.key())", "pdc.has(this.key())"),
            ("infusion != ANY && ", ""),
            ("for (Infusion infusion : values())", "for (Infusion infusion : new Infusion[0])"),
        )
        for before, after in mutations:
            with self.subTest(mutant=before):
                self.assertIn(before, source)
                self.assertFalse(admission_is_safe(source.replace(before, after, 1)))


if __name__ == "__main__":
    unittest.main()
