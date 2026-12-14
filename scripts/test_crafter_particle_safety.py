#!/usr/bin/env python3
"""Guard against Particle.FLASH API regressions and repeated crafting completion."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
CRAFTERS = ROOT / "src/main/java/me/apeiros/alchimiavitae/setup/items/crafters"
FLASH_COUNTS = {
    "DivineAltar.java": 2,
    "AltarOfInfusion.java": 3,
    "CosmicCauldron.java": 1,
}


class CrafterParticleSafetyTest(unittest.TestCase):
    def test_flash_requires_color_data(self):
        for filename, expected in FLASH_COUNTS.items():
            with self.subTest(crafter=filename):
                source = (CRAFTERS / filename).read_text(encoding="utf-8")
                particles = [line.strip() for line in source.splitlines()
                             if "spawnParticle(Particle.FLASH," in line]
                self.assertEqual(expected, len(particles))
                for args in particles:
                    self.assertTrue(args.endswith(", Color.WHITE);"), args)

    def test_output_settles_before_cosmetic_task_and_cannot_deliver_twice(self):
        shared = (CRAFTERS / "AbstractCrafter.java").read_text(encoding="utf-8")
        self.assertIn("protected final void deliverPreparedOutput(", shared)
        self.assertIn("ItemStack remainder = menu.pushItem(output, OUT_SLOTS)", shared)
        self.assertIn("world.dropItemNaturally(anchor.clone().add(0, 0.5, 0), remainder)", shared)
        for filename in FLASH_COUNTS:
            with self.subTest(crafter=filename):
                source = (CRAFTERS / filename).read_text(encoding="utf-8")
                finish = source.split("protected void finish(", 1)[1]
                self.assertEqual(1, finish.count("deliverPreparedOutput(w, l, menu,"))
                settled, timer = finish.split("scheduleCosmeticEffects(l, task ->", 1)
                self.assertIn("deliverPreparedOutput(w, l, menu,", settled)
                self.assertIn("final int[] layer =", settled)
                self.assertNotIn("new BukkitRunnable()", source)
                self.assertNotIn(".runTaskTimer(", source)
                self.assertIn("task.cancel();", timer)
                self.assertNotIn("deliverPreparedOutput", timer)
                self.assertNotIn("menu.pushItem(", timer)
                self.assertNotIn("world.dropItemNaturally(", timer)
                self.assertNotIn("w.dropItemNaturally(", timer)


class ReleaseSourceSafetyTest(unittest.TestCase):
    def test_master_publication_requires_exact_green_source_and_immutable_asset(self):
        workflow = (ROOT / ".github/workflows/build-and-release.yml").read_text(encoding="utf-8")
        release = workflow.split(
            "name: Publish a distinct immutable release from verified master", 1
        )[1]
        required = (
            "github.event_name == 'push'",
            "github.ref == 'refs/heads/master'",
            "startsWith(github.ref, 'refs/tags/v')",
            'TAG="v${LEGACY_ARTIFACT_VERSION}"',
            'test "$GITHUB_REF_NAME" = "$TAG"',
            'git fetch --no-tags origin "+refs/heads/master:refs/remotes/origin/master"',
            'MASTER_SHA="$(git rev-parse refs/remotes/origin/master)"',
            'CHECKOUT_SHA="$(git rev-parse HEAD)"',
            'test "$CHECKOUT_SHA" = "$MASTER_SHA" && test "$GITHUB_SHA" = "$MASTER_SHA"',
            'if gh release view "$TAG"',
            'git ls-remote --exit-code --tags',
            'gh release create "$TAG" "$JAR"',
            'gh release download "$TAG"',
            'sha256sum -c -',
        )
        for clause in required:
            with self.subTest(clause=clause):
                self.assertIn(clause, release)
        self.assertLess(release.index("CHECKOUT_SHA="), release.index("gh release create"))
        self.assertLess(release.index("if gh release view"), release.index("gh release create"))
        self.assertLess(release.index("git ls-remote --exit-code --tags"),
                        release.index("gh release create"))
        self.assertNotIn("--clobber", release)


if __name__ == "__main__":
    unittest.main()
