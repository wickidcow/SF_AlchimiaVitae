"""Compile actual AV crafter and infusion method bodies with JDK stand-ins.

These executable controls are NOT a native Bukkit, recovery, or Folia test.
"""
import pathlib
import shutil
import subprocess
import tempfile
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]
CRAFTERS = ROOT / "src/main/java/me/apeiros/alchimiavitae/setup/items/crafters"


def method_body(filename, declaration):
    text = (CRAFTERS / filename).read_text(encoding="utf-8")
    if text.count(declaration) != 1:
        raise AssertionError("Ambiguous production method: " + declaration)
    start = text.index(declaration)
    brace = text.index("{", start)
    depth = 0
    for end in range(brace, len(text)):
        if text[end] == "{":
            depth += 1
        elif text[end] == "}":
            depth -= 1
            if depth == 0:
                return text[start:end + 1]
    raise AssertionError("Unbalanced method")


STUB = r'''
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
@interface Nonnull {}
enum Material { AIR, INGOT; boolean isAir() { return this == AIR; } }
final class ItemStack implements Cloneable {
    private final Material material;
    private final String fingerprint;
    private final int amount;
    ItemStack(Material material, int amount, String fingerprint) {
        this.material = material;
        this.amount = amount;
        this.fingerprint = fingerprint;
    }
    Material getType() { return material; }
    int getAmount() { return amount; }
    String fingerprint() { return fingerprint; }
    @Override public ItemStack clone() { return new ItemStack(material, amount, fingerprint); }
}
final class Location implements Cloneable {
    private double height;
    Location(double height) { this.height = height; }
    Location add(double x, double y, double z) { height += y; return this; }
    double height() { return height; }
    @Override public Location clone() { return new Location(height); }
}
final class World {
    final List<ItemStack> drops = new ArrayList<>();
    final List<Double> heights = new ArrayList<>();
    void dropItemNaturally(Location location, ItemStack item) {
        drops.add(item.clone());
        heights.add(location.height());
    }
}
final class BlockMenu {
    boolean preview;
    boolean fail;
    int capacity;
    int attempts;
    int inserted;
    String observedFingerprint;
    BlockMenu(boolean preview, int capacity) {
        this.preview = preview;
        this.capacity = capacity;
    }
    boolean fits(ItemStack output, int... slots) { return preview; }
    ItemStack pushItem(ItemStack output, int... slots) {
        attempts++;
        if (fail) throw new IllegalStateException("insertion failed");
        inserted = Math.min(capacity, output.getAmount());
        observedFingerprint = output.fingerprint();
        int rem = output.getAmount() - inserted;
        return rem == 0 ? null : new ItemStack(output.getType(), rem, output.fingerprint());
    }
}
final class Crafter {
    private final int[] OUT_SLOTS = {6, 7, 8};
    // EXACT_REAL_DELIVERY
}
enum DataKind { BYTE, INTEGER, LONG }
final class PersistentDataType {
    static final DataKind BYTE = DataKind.BYTE;
    static final DataKind INTEGER = DataKind.INTEGER;
}
final class PersistentDataContainer {
    private final Map<String, DataKind> values = new HashMap<>();
    void set(String key, DataKind kind) { values.put(key, kind); }
    boolean has(String key) { return values.containsKey(key); }
    boolean has(String key, DataKind kind) { return values.get(key) == kind; }
}
enum Infusion {
    SPEED("infusion_speed"), TOTEM_BATTERY("infusion_totemstorage"), ANY("infusion_dummy_any");
    private final String key;
    Infusion(String key) { this.key = key; }
    String key() { return key; }
    // EXACT_REAL_HAS
}
public final class CrafterContractMain {
    private static int assertions;
    private static void check(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }
    private static void outputCase(int amount, int capacity, boolean preview) {
        World world = new World();
        Location origin = new Location(100.25);
        BlockMenu menu = new BlockMenu(preview, capacity);
        ItemStack source = new ItemStack(Material.INGOT, amount, "typed-pdc:X|model:531");
        new Crafter().deliverCraftOutput(world, origin, menu, source);
        int dropped = world.drops.stream().mapToInt(ItemStack::getAmount).sum();
        check(menu.attempts == (preview ? 1 : 0), "wrong insertion attempts");
        check(menu.inserted + dropped == amount, "quantity was lost or duplicated");
        check(source.getAmount() == amount, "source output mutated");
        check(origin.height() == 100.25, "caller location mutated");
        check(world.drops.size() <= 1, "duplicate output drops");
        for (ItemStack stack : world.drops) {
            check(stack.getType() == source.getType(), "wrong material");
            check(stack.fingerprint().equals(source.fingerprint()), "lost typed metadata/model");
            check(stack.getAmount() > 0, "invalid remainder");
        }
        for (double height : world.heights) {
            check(height == 100.75, "wrong drop location");
        }
        if (preview) check(menu.observedFingerprint.equals(source.fingerprint()), "insertion changed metadata");
    }
    private static void infusionCases() {
        PersistentDataContainer empty = new PersistentDataContainer();
        check(!Infusion.ANY.has(empty), "false positive empty infusion");
        check(!Infusion.SPEED.has(empty), "false positive specific infusion");
        for (DataKind kind : DataKind.values()) {
            PersistentDataContainer tagged = new PersistentDataContainer();
            tagged.set(Infusion.SPEED.key(), kind);
            check(Infusion.ANY.has(tagged), "existing infusion key missed");
            check(Infusion.SPEED.has(tagged) == (kind == DataKind.BYTE), "specific typed semantics changed");
            PersistentDataContainer battery = new PersistentDataContainer();
            battery.set(Infusion.TOTEM_BATTERY.key(), kind);
            check(Infusion.ANY.has(battery), "existing battery key missed");
            check(Infusion.TOTEM_BATTERY.has(battery) == (kind == DataKind.INTEGER), "battery typed semantics changed");
        }
        PersistentDataContainer other = new PersistentDataContainer();
        other.set("unrelated:owner", DataKind.LONG);
        check(!Infusion.ANY.has(other), "unrelated key rejected");
        PersistentDataContainer dummy = new PersistentDataContainer();
        dummy.set(Infusion.ANY.key(), DataKind.BYTE);
        check(!Infusion.ANY.has(dummy), "sentinel itself is not an infusion");
    }
    public static void main(String[] args) {
        for (int amount : new int[] {1, 2, 16, 64}) {
            for (boolean preview : new boolean[] {false, true}) {
                for (int capacity : new int[] {0, 1, 7, 64}) {
                    outputCase(amount, capacity, preview);
                }
            }
        }
        BlockMenu failing = new BlockMenu(true, 8);
        failing.fail = true;
        World world = new World();
        try {
            new Crafter().deliverCraftOutput(world, new Location(44.0), failing,
                new ItemStack(Material.INGOT, 8, "owner:opaque"));
            throw new AssertionError("writer exception treated as success");
        } catch (IllegalStateException expected) {
            check(failing.attempts == 1 && world.drops.isEmpty(),
                "ambiguous insertion caused optimistic replay");
        }
        infusionCases();
        System.out.println("CONSERVATION PASS " + assertions + " controlled assertions");
    }
}
'''


def run_checked(delivery, infusion, should_pass=True):
    source = STUB.replace("// EXACT_REAL_DELIVERY", delivery).replace("// EXACT_REAL_HAS", infusion)
    with tempfile.TemporaryDirectory() as temporary:
        path = pathlib.Path(temporary)
        (path / "CrafterContractMain.java").write_text(source, encoding="utf-8")
        compilation = subprocess.run(["javac", "--release", "21", "-Xlint:all", "-Werror",
                                      "CrafterContractMain.java"], cwd=path, capture_output=True, text=True)
        if compilation.returncode:
            raise AssertionError("Production method failed strict compilation:\n" + compilation.stderr)
        for flag in ("-ea", "-da"):
            execution = subprocess.run(["java", flag, "CrafterContractMain"], cwd=path,
                                       capture_output=True, text=True)
            if should_pass:
                if execution.returncode or "CONSERVATION PASS " not in execution.stdout:
                    raise AssertionError("Production method contract failed:\n" + execution.stderr)
            elif execution.returncode == 0:
                raise AssertionError("Deliberately unsafe source passed conservation controls")


class ProductionMethodContractTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        if not shutil.which("javac") or not shutil.which("java"):
            raise AssertionError("JDK 21+ required; do not skip method contract")
        cls.delivery = method_body("AbstractCrafter.java", "protected final void deliverCraftOutput(")
        cls.infusion = method_body("AltarOfInfusion.java", "public boolean has(@Nonnull PersistentDataContainer pdc)")

    def test_production_methods_are_executably_conservative(self):
        run_checked(self.delivery, self.infusion)

    def test_baseline_discarded_remainder_fails(self):
        old = self.delivery.replace("ItemStack remainder = menu.pushItem(output, OUT_SLOTS);",
                                    "menu.pushItem(output, OUT_SLOTS);")
        old = old.replace("if (remainder != null && !remainder.getType().isAir() && remainder.getAmount() > 0) {\n            world.dropItemNaturally(location.clone().add(0, 0.5, 0), remainder);\n        }", "")
        self.assertNotEqual(old, self.delivery)
        run_checked(old, self.infusion, should_pass=False)

    def test_baseline_sentinel_only_check_fails(self):
        old = self.infusion.replace("if (this == ANY) {", "if (this == ANY && pdc.has(key(), PersistentDataType.BYTE)) {")
        self.assertNotEqual(old, self.infusion)
        run_checked(self.delivery, old, should_pass=False)


if __name__ == "__main__":
    unittest.main()
