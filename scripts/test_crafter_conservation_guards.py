"""Static regression guards for the reviewed v84 crafter conservation patch.

These protect the code shape against accidental removal; native Bukkit and
restart/owner-lease qualification remain separate requirements.
"""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1] / "src/main/java/me/apeiros/alchimiavitae/setup/items/crafters"


def source(name):
    return (ROOT / name).read_text(encoding="utf-8")


def required(text, fragment):
    if fragment not in text:
        raise AssertionError("Required craft-conservation guard missing: " + fragment)


def verify_delivery(text):
    start = text.index("protected final void deliverCraftOutput(")
    end = text.index("// {{{ Craft", start)
    body = text[start:end]
    required(body, "if (!menu.fits(output, OUT_SLOTS))")
    required(body, "world.dropItemNaturally(location.clone().add(0, 0.5, 0), output);")
    required(body, "return;")
    required(body, "ItemStack remainder = menu.pushItem(output, OUT_SLOTS);")
    required(body, "remainder != null && !remainder.getType().isAir() && remainder.getAmount() > 0")
    required(body, "world.dropItemNaturally(location.clone().add(0, 0.5, 0), remainder);")
    if body.index("menu.pushItem") < body.index("if (!menu.fits"):
        raise AssertionError("Output insertion occurs before admission")
    if body.index("dropItemNaturally(location.clone().add(0, 0.5, 0), remainder)") < body.index("menu.pushItem"):
        raise AssertionError("Remainder dropped before insertion")


def verify_infusion(text):
    start = text.index("protected void craft(")
    end = text.index("protected void finish(", start)
    body = text[start:end]
    for fragment in ("tool.getAmount() != 1", "if (!tool.setItemMeta(meta))",
                     "Infusion.ANY.has(pdc)", "this.finish("):
        required(body, fragment)
    if not body.index("tool.getAmount() != 1") < body.index("ItemMeta meta = tool.getItemMeta()"):
        raise AssertionError("Tool amount checked after metadata read")
    if not body.index("if (!tool.setItemMeta(meta))") < body.index("this.finish("):
        raise AssertionError("Failed metadata application can consume inputs")
    start = text.index("public boolean has(@Nonnull PersistentDataContainer pdc)")
    end = text.index("public void apply(@Nonnull PersistentDataContainer pdc)", start)
    body = text[start:end]
    for fragment in ("if (this == ANY)", "for (Infusion value : values())",
                     "value != ANY && pdc.has(value.key())",
                     "if (this == TOTEM_BATTERY)",
                     "pdc.has(this.key(), PersistentDataType.INTEGER)",
                     "pdc.has(this.key(), PersistentDataType.BYTE)"):
        required(body, fragment)


class CrafterConservationGuards(unittest.TestCase):
    def test_actual_shared_remainder_guard(self):
        verify_delivery(source("AbstractCrafter.java"))

    def test_all_three_crafters_use_shared_delivery(self):
        for name, value in (("DivineAltar.java", "newItem"),
                            ("CosmicCauldron.java", "newItem"),
                            ("AltarOfInfusion.java", "tool")):
            with self.subTest(name=name):
                text = source(name)
                required(text, "deliverCraftOutput(w, l, menu, " + value + ");")
                self.assertNotIn("menu.pushItem(", text)

    def test_actual_infusion_admission(self):
        verify_infusion(source("AltarOfInfusion.java"))

    def test_missing_remainder_drop_is_rejected(self):
        text = source("AbstractCrafter.java")
        with self.assertRaises(AssertionError):
            verify_delivery(text.replace(
                "world.dropItemNaturally(location.clone().add(0, 0.5, 0), remainder);",
                "// regression: remainder lost", 1))

    def test_missing_remainder_capture_is_rejected(self):
        text = source("AbstractCrafter.java")
        with self.assertRaises(AssertionError):
            verify_delivery(text.replace(
                "ItemStack remainder = menu.pushItem(output, OUT_SLOTS);",
                "menu.pushItem(output, OUT_SLOTS);", 1))

    def test_removed_infusion_checks_are_rejected(self):
        text = source("AltarOfInfusion.java")
        for fragment in ("tool.getAmount() != 1", "if (!tool.setItemMeta(meta))",
                         "value != ANY && pdc.has(value.key())"):
            with self.subTest(removed=fragment):
                with self.assertRaises(AssertionError):
                    verify_infusion(text.replace(fragment, "false /* omitted */", 1))


if __name__ == "__main__":
    unittest.main()
