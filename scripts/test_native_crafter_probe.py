"""Negative-control tests for fail-closed disposable native AV receipt admission.

A synthetic registered BlockMenu must never be presented as authenticated saved
machine, player shop or interrupted-craft recovery evidence.
"""
import importlib.util
from pathlib import Path
import unittest

HERE = Path(__file__).resolve().parent
NATIVE = HERE / "native_crafter"

spec = importlib.util.spec_from_file_location("av_native_probe", NATIVE / "run_probe.py")
probe = importlib.util.module_from_spec(spec)
spec.loader.exec_module(probe)


class NativeCrafterSourceContractTest(unittest.TestCase):
    def test_completed_log_refuses_errors_even_before_stopping_banner(self):
        for line in (
            "[01:23:45 ERROR]: Original native plugin failure",
            "[01:23:45 SEVERE]: A fatal startup problem",
            "[01:23:45 FATAL]: Unhandled exception",
            "[01:23:45 INFO]: Accessing poi chunk off-main",
            "[01:23:45 INFO]: NoSuchMethodError",
            "[01:23:45 INFO]: AV_NATIVE_CRAFTER_FAIL",
            "[01:23:45 INFO]: Watchdog Thread"
        ):
            with self.subTest(line=line):
                self.assertIsNotNone(probe.BAD.search("Done (3s)!\n" + line + "\nStopping server"),
                                     "A full-log failure was erroneously accepted")
        self.assertIsNone(probe.BAD.search(
            "[01:23:45 INFO]: Done (3s)!\n"
            "[01:24:00 INFO]: AV_NATIVE_CRAFTER_PASS checks=54\n"
            "[01:24:01 INFO]: Stopping server\n"
        ))

    def test_pin_and_scope_contracts_do_not_claim_persistence(self):
        source = (NATIVE / "run_probe.py").read_text(encoding="utf-8")
        workflow = (HERE.parent / ".github/workflows/v84-native-crafter.yml").read_text(encoding="utf-8")
        self.assertEqual("ec48267d9911fbfe3c67f17cb861f9ca3ea03f5befbba5453e89ad01dd781469",
                         probe.CORE_SHA)
        self.assertEqual("2cc315f1c19035d422b677d520cffca2b69c8d11", probe.AV_SOURCE)
        self.assertIn("synthetic_native_loaded_menu_no_persistence", source)
        self.assertIn("generator-settings=", source)
        self.assertIn("minecraft:bedrock", source)
        self.assertIn('"features": False', source)
        self.assertIn('"persistence_qualified": False', source)
        self.assertIn('"production_qualified": False', source)
        self.assertIn('"quickshop_qualified": False', source)
        self.assertIn("--source-commit \"$AV_SOURCE\"", workflow)
        self.assertIn("49184497403", workflow)
        self.assertIn("49207324599", workflow)
        self.assertIn("2279e4e07120679c8847eee24565b37494b8189b7fd9f33767a3757f2f041364",
                      workflow)
        self.assertIn("sha256sum -c -", workflow)
        self.assertIn("16715261182", workflow)
        self.assertIn("984c40a3fee7d695cf8eb81381a2ac4f6d52c6fd3a665242670ce02d72880e48", workflow)
        self.assertIn("actions/artifacts/$AV_ARTIFACT_ID/zip", workflow)
        self.assertIn("unzip -tqq candidate/addon.jar", workflow)
        self.assertNotIn('gh run download "$AV_RUN"', workflow)
        self.assertIn("if: always()", workflow)

    def test_actual_java_callbacks_protect_invalid_and_repeat_cases(self):
        source = (NATIVE / "AVCrafterNativeProbe.java").read_text(encoding="utf-8")
        for fragment in (
            'BlockMenuPreset.getPreset("AV_DIVINE_ALTAR")',
            'SlimefunItem.getById("COMPRESSED_CARBON")',
            'result.getRecipeOutput()',
            'craftMethod.invoke(altar, menu.getBlock(), menu, actor)',
            "Invalid recipe consumed or rewrote input",
            "Invalid recipe generated output",
            "requireEmptyInputs(menu)",
            "Scheduled completion duplicated output",
            "runAdditionalCanonicalCase(1)",
            "SlimefunItem.getById(id)",
            "Incorrect canonical output amount or metadata",
            "Rejected transmutation generated output",
            "Delayed callback duplicated canonical output",
            "@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)",
            "event.getEntity().getItemStack()",
            "if (!stack.isSimilar(canonical) || event.isCancelled()) invalidFallbackEvent = true;",
            "Expected exactly one native fallback ItemSpawnEvent",
            "Native fallback event did not conserve one canonical Slimefun item",
            "Repeated native fallback delivery after cancelled completion",
            'AV_NATIVE_CRAFTER_PASS'
        ):
            with self.subTest(fragment=fragment):
                self.assertIn(fragment, source)

    def test_all_five_registered_transmutation_recipes_and_amounts(self):
        java = (NATIVE / "AVCrafterNativeProbe.java").read_text(encoding="utf-8")
        runner = (NATIVE / "run_probe.py").read_text(encoding="utf-8")
        for id_, amount in (
            ("COMPRESSED_CARBON", 1), ("STEEL_INGOT", 8),
            ("DAMASCUS_STEEL_INGOT", 8), ("HARDENED_METAL_INGOT", 2),
            ("REINFORCED_ALLOY_INGOT", 2),
        ):
            with self.subTest(id=id_):
                self.assertIn('"' + id_ + '"', java)
                self.assertIn('"' + id_ + '=' + str(amount) + '"', runner)
                self.assertIn('"' + id_ + '=' + str(amount) + r'\n"', java)
        for registered_input in (
            "AV_DARKSTEEL", "AV_MYSTERY_METAL", "AV_ILLUMIUM",
            "CARBON", "COMPRESSED_CARBON",
        ):
            self.assertIn('registeredTemplate("' + registered_input + '")', java)
        self.assertIn("CANONICAL_OUTPUT_AMOUNTS = {1, 8, 8, 2, 2}", java)
        self.assertIn("additionalCanonicalCases++", java)
        self.assertIn("canonical_outputs=5", runner)
        self.assertIn("canonical_outputs=5", java)
        self.assertNotIn(r'"\n                + "', java)

    def test_plugin_descriptor_only_loads_on_exact_dependency_names(self):
        descriptor = (NATIVE / "plugin.yml").read_text(encoding="utf-8")
        self.assertIn("depend: [Slimefun, AlchimiaVitae]", descriptor)
        self.assertIn("avnativeprobe:", descriptor)
        self.assertIn("me.apeiros.alchimiavitae.probe.AVCrafterNativeProbe", descriptor)


if __name__ == "__main__":
    unittest.main()
