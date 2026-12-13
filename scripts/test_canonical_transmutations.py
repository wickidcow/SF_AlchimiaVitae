"""Static safeguards for the AV canonical transmutation contract.

These are source invariants, not evidence of gameplay stacking compatibility.
"""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1] / "src/main/java/me/apeiros/alchimiavitae"
ALTAR = (ROOT / "setup/items/crafters/DivineAltar.java").read_text(encoding="utf-8")
CRAFTER = (ROOT / "setup/items/crafters/AbstractCrafter.java").read_text(encoding="utf-8")
SETUP = (ROOT / "setup/Setup.java").read_text(encoding="utf-8")

class CanonicalTransmutationContract(unittest.TestCase):
    def test_core_results_and_amounts(self):
        for item_id, count in (
            ("REINFORCED_ALLOY_INGOT", 2), ("HARDENED_METAL_INGOT", 2),
            ("STEEL_INGOT", 8), ("DAMASCUS_STEEL_INGOT", 8)
        ):
            self.assertIn(f"new SlimefunItemStack(SlimefunItems.{item_id}, {count})", ALTAR)
        self.assertIn("SlimefunItems.COMPRESSED_CARBON,", ALTAR)
        self.assertEqual(ALTAR.count("this.registerTransmutation(ig, rt,"), 5)

    def test_canonical_template_and_guide(self):
        self.assertIn('if (!stack.getItemId().startsWith("AV_"))', CRAFTER)
        self.assertIn("canonical.getRecipeOutput()", ALTAR)
        self.assertIn("result.setAmount(item.getAmount())", ALTAR)
        self.assertIn("implements RecipeDisplayItem", ALTAR)
        self.assertIn("getDisplayRecipes()", ALTAR)

    def test_recipe_id_matching(self):
        self.assertNotIn("Arrays.hashCode(input)", CRAFTER)
        self.assertIn("required.getItemId().equals(registered.getId())", CRAFTER)
        self.assertIn("!ingredient.isSimilar(supplied)", CRAFTER)
        self.assertIn("supplied.getAmount() < 1", CRAFTER)

    def test_illumium_darksteel_core_steel(self):
        self.assertIn("SlimefunItems.STEEL_INGOT, AlchimiaItems.LIGHT_ESSENCE", SETUP)
        self.assertIn("SlimefunItems.STEEL_INGOT, AlchimiaItems.DARK_ESSENCE", SETUP)

if __name__ == "__main__":
    unittest.main()
