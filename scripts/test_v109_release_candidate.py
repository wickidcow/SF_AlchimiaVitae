#!/usr/bin/env python3
"""Enforce unpublished v1.0.9 source/build/publisher version consistency."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[1]
VERSION = "1.0.9"


def compatible(gradle: str, pom: str, workflow: str, plugin: str) -> bool:
    project_versions = re.findall(r'^version = "([^"]+)"$', gradle, flags=re.M)
    maven_versions = re.findall(r"<version>([^<]+)</version>", pom)
    workflow_versions = re.findall(r'^  LEGACY_ARTIFACT_VERSION: "([^"]+)"$', workflow, flags=re.M)
    filenames = re.findall(r'^  OUTPUT_NAME: "([^"]+)"$', workflow, flags=re.M)
    return (
        project_versions == [VERSION]
        and maven_versions[:1] == [VERSION]
        and workflow_versions == [VERSION]
        and filenames == [f"SF_AlchimiaVitae{VERSION}.jar"]
        and f"grep -Fq 'version: {VERSION}'" in workflow
        and "mvn -B org.apache.maven.plugins:maven-install-plugin:3.1.4:install-file" in workflow
        and "mvn -B install:install-file" not in workflow
        and plugin.count("version: " + "$" + "{version}") == 1
        and "if: github.event_name == 'push' && (github.ref == 'refs/heads/master' || startsWith(github.ref, 'refs/tags/v'))" in workflow
        and "CHECKOUT_SHA" in workflow and "MASTER_SHA" in workflow
        and "if gh release view" in workflow
        and "gh release create" in workflow and "gh release download" in workflow
        and "sha256sum -c -" in workflow
    )


class CandidateVersionTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.gradle = (ROOT / "build.gradle.kts").read_text(encoding="utf-8")
        cls.pom = (ROOT / "pom.xml").read_text(encoding="utf-8")
        cls.workflow = (ROOT / ".github/workflows/build-and-release.yml").read_text(encoding="utf-8")
        cls.plugin = (ROOT / "src/main/resources/plugin.yml").read_text(encoding="utf-8")

    def test_proposed_v109_version_is_consistent_without_publishing(self):
        self.assertTrue(compatible(self.gradle, self.pom, self.workflow, self.plugin))

    def test_mismatch_and_weakened_release_controls_are_detected(self):
        baseline = (self.gradle, self.pom, self.workflow, self.plugin)
        mutations = (
            (0, 'version = "1.0.9"', 'version = "1.0.8"'),
            (1, "<version>1.0.9</version>", "<version>1.0.8</version>"),
            (2, 'LEGACY_ARTIFACT_VERSION: "1.0.9"', 'LEGACY_ARTIFACT_VERSION: "1.0.8"'),
            (2, 'OUTPUT_NAME: "SF_AlchimiaVitae1.0.9.jar"', 'OUTPUT_NAME: "SF_AlchimiaVitae1.0.8.jar"'),
            (2, "org.apache.maven.plugins:maven-install-plugin:3.1.4:install-file", "install:install-file"),
            (2, "refs/heads/master", "refs/heads/development"),
            (2, "sha256sum -c -", "echo skipped-check"),
            (3, "version: " + "$" + "{version}", "version: 1.0.8"),
        )
        for index, old, new in mutations:
            with self.subTest(mutation=old):
                modified = list(baseline)
                self.assertIn(old, modified[index])
                modified[index] = modified[index].replace(old, new, 1)
                self.assertFalse(compatible(*modified))


if __name__ == "__main__":
    unittest.main()
