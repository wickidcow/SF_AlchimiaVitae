"""Fail-closed provenance guards for the disposable Paper 26.4 ALPHA native lane.

This is a source-policy test; the actual launcher, client compatibility and
in-game recipe behavior are verified only by a real native run.
"""
from pathlib import Path
import unittest

WORKFLOW = Path(__file__).resolve().parents[1] / ".github/workflows/v84-native-paper264-alpha.yml"


def check_contract(text):
    mandatory = (
        "AV native Paper 26.4 build 67 ALPHA",
        "ad51e20a08f65ba808db3a7d22e39c780a6e26c948232262a23ffcd7715e7215",
        "ec48267d9911fbfe3c67f17cb861f9ca3ea03f5befbba5453e89ad01dd781469",
        "984c40a3fee7d695cf8eb81381a2ac4f6d52c6fd3a665242670ce02d72880e48",
        "16715261182",
        "2cc315f1c19035d422b677d520cffca2b69c8d11",
        "49207324599",
        "49184497403",
        "https://fill.papermc.io/v3/projects/paper/versions/26.4/builds",
        "if len(match) != 1:",
        "row.get('channel') != 'ALPHA'",
        "source.get('checksums', {}).get('sha256') != sha",
        "source.get('size') != 55685719",
        "parsed.scheme != 'https'",
        "parsed.hostname not in ('fill-data.papermc.io', 'fill.papermc.io')",
        "sha256sum -c -",
        "DISPOSABLE_AV_NATIVE_EXPERIMENTAL_ONLY",
        "assertions>=252",
        'index("compressed_carbon_1")',
        'index("steel_ingot_8")',
        'index("damascus_steel_ingot_8")',
        'index("hardened_metal_ingot_2")',
        'index("reinforced_alloy_ingot_2")',
        "persistence_qualified==false",
        "production_qualified==false",
        "quickshop_qualified==false",
        "Starting minecraft server version 26.4",
        "av-native-core-v84-paper264-alpha",
    )
    for clause in mandatory:
        if clause not in text:
            raise AssertionError("Required ALPHA/native-only guard missing: " + clause)
    if "gh release create" in text or "--clobber" in text:
        raise AssertionError("An experimental test must not publish a release")


class Paper264AlphaContractTest(unittest.TestCase):
    def test_exact_native_contract(self):
        check_contract(WORKFLOW.read_text(encoding="utf-8"))

    def test_missing_safety_guards_fail_closed(self):
        text = WORKFLOW.read_text(encoding="utf-8")
        mutants = (
            ("row.get('channel') != 'ALPHA'", "False"),
            ("source.get('checksums', {}).get('sha256') != sha", "False"),
            ("source.get('size') != 55685719", "False"),
            ("assertions>=252", "assertions>0"),
            ("persistence_qualified==false", "persistence_qualified==true"),
            ("DISPOSABLE_AV_NATIVE_EXPERIMENTAL_ONLY", "READY_FOR_PRODUCTION"),
        )
        for original, replacement in mutants:
            with self.subTest(removed=original):
                self.assertIn(original, text)
                with self.assertRaises(AssertionError):
                    check_contract(text.replace(original, replacement, 1))


if __name__ == "__main__":
    unittest.main()
