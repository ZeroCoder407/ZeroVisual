"""Exercise each port's actual duel method with a deterministic sequence of ticks."""
from pathlib import Path
import re
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[2]
HARNESS = """
public class RoundTest {
    enum Feature { RoundRecap, ComboCounter }
    Feature feature = Feature.RoundRecap;
    static class Living { int hurtTime, health = 20; float getHealth(){return health;} }
    static class Player extends Living {}
    static class TargetTracker {
        static Player target;
        static Player lastAttacked(int ms) { return target; }
    }
    RoundTest mc = this;
    Player player = new Player(), thePlayer = player;
    Object opponent, finishedOpponent;
    int tick, recapUntil, previousHurt, first, taken, last, combo, foeHurt, dealt, best;
    String label = "";
    METHOD

    void run() {
        Player enemy = TargetTracker.target = new Player();
        for (tick = 1; tick <= 25; tick++) {
            enemy.hurtTime = tick == 1 || tick == 14 ? 10 : Math.max(0, enemy.hurtTime - 1);
            if (tick == 14) enemy.health = 0;
            duel();
            if (tick >= 14 && (!label.startsWith("Hits 2 / 0") || recapUntil != 214))
                throw new AssertionError("Recap replaced at tick " + tick + ": " + label);
        }
        TargetTracker.target = new Player();
        TargetTracker.target.hurtTime = 10;
        duel();
        if (dealt != 1 || !label.isEmpty()) throw new AssertionError("New opponent ignored");
    }
    public static void main(String[] args) { new RoundTest().run(); }
}
"""


def main():
    paths = sorted(ROOT.glob("*/src/main/java/com/zerovisual/module/impl/minigames/MiniGameHud.java"))
    assert len(paths) == 7
    with tempfile.TemporaryDirectory() as temp:
        source = Path(temp) / "RoundTest.java"
        for path in paths:
            code = path.read_text(encoding="utf-8")
            start = code.index("private void duel()")
            method = code[start:code.index("\n\t}", start) + 3]
            method = re.sub(r"net\.minecraft\.(?:world\.)?entity\.(LivingEntity|EntityLivingBase)", "Living", method)
            method = re.sub(r"\b(EntityPlayer|PlayerEntity)\b", "Player", method)
            source.write_text(HARNESS.replace("METHOD", method), encoding="utf-8")
            subprocess.run(["javac", "-encoding", "UTF-8", str(source)], check=True)
            subprocess.run(["java", "-cp", temp, "RoundTest"], check=True)
            print(path.relative_to(ROOT).parts[0], "round recap passed")


if __name__ == "__main__":
    main()
