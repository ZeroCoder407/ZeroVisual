"""Run the real dispatch methods against small Minecraft-free module doubles."""
from pathlib import Path
import re
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[2]
HARNESS = """
static class Module {
    private boolean enabled;
    int ticks;
    Module deactivate;
    ModuleManager owner;
    void attach(ModuleManager m) { owner=m; }
    boolean isEnabled() { return enabled; }
    void onEnable() {}
    void onDisable() {}
    void onTick() {
        ticks++;
        if (deactivate!=null) deactivate.setEnabled(false);
    }
    SET_ENABLED
}
static class HudModule extends Module {
    int frames;
    void render(Object ctx, float delta) { frames++; }
}
public static void main(String[] args) {
    ModuleManager m = new ModuleManager();
    Module unused = new Module();
    HudModule a = new HudModule(), b = new HudModule();
    a.setEnabled(true);
    m.add(unused); m.add(a); m.add(b);
    assert m.get(HudModule.class)==a;
    assert m.get(Module.class)==unused;
    m.onTick();
    m.renderHud(null, 0);
    Module[] first = m.active;
    for (int i=0;i<1000;i++) { m.onTick(); m.renderHud(null,0); }
    assert first==m.active && first.length==1 && m.visible.length==1;
    assert a.ticks==1001 && a.frames==1001 && b.ticks==0 && b.frames==0;
    b.setEnabled(true);
    a.deactivate=b;
    m.onTick();
    m.renderHud(null,0);
    assert b.ticks==0 && b.frames==0;
    a.setEnabled(false);
    b.setEnabled(true);
    m.renderHud(null,0);
    m.onTick();
    assert b.frames==1 && b.ticks==1 && unused.ticks==0;
    b.setEnabled(false);
    m.onTick();
    assert m.active.length==0 && m.visible.length==0;
}
}
"""

paths = sorted(ROOT.glob("*/src/main/java/com/zerovisual/module/ModuleManager.java"))
assert len(paths)==7
with tempfile.TemporaryDirectory() as tmp:
    target=Path(tmp)/"ModuleManager.java"
    for path in paths:
        s=path.read_text(encoding="utf8")
        module=path.with_name("Module.java").read_text(encoding="utf8")
        assert "owner.invalidateActive()" in module
        toggle=module[module.index("public void setEnabled"):].split("\n\t}",1)[0]+"\n}"
        java="import java.util.*;\n"+s[s.index("public class ModuleManager"):s.index("public void init()")]
        java+=s[s.index("private void add("):s.index("public List<Module> getByCategory")]
        java+=s[s.index("public <T extends Module>"):s.index("public void onKeyPress")]
        java+=s[s.index("public void renderHud"):s.rindex("}")]
        java=java.replace("com.zerovisual.util.TargetTracker.tick();","")
        java=re.sub(r"renderHud\(\w+ ctx","renderHud(Object ctx",java)
        target.write_text(java+HARNESS.replace("SET_ENABLED",toggle),encoding="utf8")
        subprocess.run(["java","-ea",str(target)],check=True)
        print(path.relative_to(ROOT).parts[0],"OK")
