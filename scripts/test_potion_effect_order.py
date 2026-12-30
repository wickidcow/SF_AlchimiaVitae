"""The effect list is part of a saved potion's native identity."""
from pathlib import Path
import re
import unittest


class PotionEffectOrder(unittest.TestCase):
    def test_potions_keep_declared_effect_order(self):
        root = Path(__file__).resolve().parents[1] / "src/main/java/me/apeiros/alchimiavitae"
        items = (root / "setup/AlchimiaItems.java").read_text(encoding="utf-8")
        utils = (root / "AlchimiaUtils.java").read_text(encoding="utf-8")
        self.assertIn("potEffectsMap = new LinkedHashMap<>()", items)
        brew, splash = items.split("potEffectsMap.clear();")
        effects = r"potEffectsMap\.put\(PotionEffectType\.(\w+),"
        self.assertEqual(re.findall(effects, brew), [
            "RESISTANCE", "HASTE", "REGENERATION", "SPEED", "JUMP_BOOST"
        ])
        self.assertEqual(re.findall(effects, splash), [
            "WEAKNESS", "SLOWNESS", "POISON", "BLINDNESS", "HUNGER"
        ])
        self.assertIn("e : effects.entrySet()", utils)
        self.assertIn("potionMeta.addCustomEffect(e, true)", utils)
