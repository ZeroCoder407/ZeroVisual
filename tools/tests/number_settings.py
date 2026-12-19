"""Run with python tools/tests/number_settings.py --gson <path to gson.jar>."""
import argparse
import os
from pathlib import Path
import re
import subprocess
import tempfile

CHECK = """
import com.zerovisual.setting.NumberSetting;
class SettingCheck {
    static void check(NumberSetting setting) {
        double value = setting.get();
        setting.fromJson(setting.toJson());
        if (Math.abs(setting.get() - value) > 1e-8)
            throw new AssertionError(setting.getName() + " default changed: " + value);
        for (int i = 0; i <= 100; i++) {
            setting.setProgress(i / 100.0);
            if (Math.abs(Double.parseDouble(setting.format()) - setting.get()) > 1e-8)
                throw new AssertionError(setting.getName() + " rounded " + setting.get());
        }
    }
    public static void main(String[] args) {
        %s
    }
}
"""

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--gson", type=Path, required=True)
    gson = parser.parse_args().gson.resolve()
    root = Path(__file__).resolve().parents[2]

    pattern = re.compile(r'new NumberSetting\("([\w .-]+)"((?:,\s*-?\d+(?:\.\d+)?){4})\)')
    for src in sorted(root.glob("*/src/main/java/com/zerovisual")):
        cases = [f'check(new NumberSetting("{name}"{values}));'
                 for file in sorted(src.rglob("*.java"))
                 for name, values in pattern.findall(file.read_text("utf-8"))]
        assert cases, src
        with tempfile.TemporaryDirectory() as folder:
            test = Path(folder) / "SettingCheck.java"
            test.write_text(CHECK % "\n".join(cases), encoding="utf-8")
            subprocess.run(["javac", "-encoding", "UTF-8", "-cp", gson, "-d", folder,
                            src / "setting/Setting.java", src / "setting/NumberSetting.java", test], check=True)
            subprocess.run(["java", "-cp", folder + os.pathsep + str(gson), "SettingCheck"], check=True)
            print(src.relative_to(root).parts[0], len(cases), "numeric settings passed")

if __name__ == "__main__":
    main()
