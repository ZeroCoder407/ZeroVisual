"""Compile the real ConfigManager against small game stubs; exercise disk/state recovery.
Run: python tools/tests/config_persistence.py --gson <cached gson.jar, version 2.8.6 or newer>
Requires javac/java on PATH. No network, game instances, or real config files are used.
"""
import argparse
from pathlib import Path
import subprocess
import tempfile

VERSIONS = ['1.16.5', '1.21.4', '1.21.11', '26.2', '26.3', '1.12.2', '1.8.9']
STUBS = {
 'net/fabricmc/loader/api/FabricLoader.java': 'package net.fabricmc.loader.api; public class FabricLoader { public static FabricLoader getInstance(){return new FabricLoader();} public java.nio.file.Path getConfigDir(){return java.nio.file.Paths.get(System.getProperty("test.config"));} }',
 'net/minecraft/client/Minecraft.java': 'package net.minecraft.client; public class Minecraft { public java.io.File mcDataDir=new java.io.File(System.getProperty("test.game")); public java.io.File gameDir=mcDataDir; public static Minecraft getMinecraft(){return new Minecraft();} }',
 'com/zerovisual/ZeroVisualClient.java': 'package com.zerovisual; public class ZeroVisualClient { public static final Log LOGGER=new Log(); public static class Log { public void error(String s,Object... args){} } }',
 'com/zerovisual/setting/Setting.java': 'package com.zerovisual.setting; import com.google.gson.*; public class Setting<T> { public boolean value=true; public String getName(){return "Flag";} public JsonElement toJson(){return new JsonPrimitive(value);} public void fromJson(JsonElement e){value=e.getAsBoolean();} }',
 'com/zerovisual/module/Module.java': 'package com.zerovisual.module; import com.zerovisual.setting.Setting; public class Module { private final String name; private int key; private boolean enabled; public final Setting<Boolean> flag=new Setting<>(); public Module(String n){name=n;} public String getName(){return name;} public int getKey(){return key;} public void setKey(int k){key=k;} public boolean isEnabled(){return enabled;} public void setEnabled(boolean b){enabled=b;} public java.util.List<Setting<?>> getSettings(){return java.util.Collections.<Setting<?>>singletonList(flag);} }',
 'com/zerovisual/module/HudModule.java': 'package com.zerovisual.module; public class HudModule extends Module { private float x=-1,y=-1; public HudModule(String n){super(n);} public void setHudPosition(float a,float b){x=a;y=b;} public void resetPosition(){x=y=-1;} public boolean hasCustomPosition(){return x>=0;} public float getHudX(){return x;} public float getHudY(){return y;} }',
 'com/zerovisual/module/ModuleManager.java': 'package com.zerovisual.module; public class ModuleManager { public final HudModule a=new HudModule("A"); public final Module b=new Module("B"),menu=new Module("ClickGUI"),camera=new Module("CinematicCamera"); public java.util.List<Module> getModules(){return java.util.Arrays.asList(a,b,menu,camera);} }',
 'com/zerovisual/gui/ClickGuiScreen.java': 'package com.zerovisual.gui; import com.google.gson.*; public class ClickGuiScreen { private static JsonObject state=new JsonObject(); public static JsonObject saveLayout(){return state.deepCopy();} public static void loadLayout(JsonObject j){state=j.deepCopy();} public static void resetLayout(){state=new JsonObject();} }',
}
HARNESS = r'''import com.zerovisual.config.ConfigManager;
import com.zerovisual.module.ModuleManager;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
public class ConfigRegression {
 static void require(boolean b,String why){if(!b)throw new AssertionError(why);}
 static void write(Path p,String s)throws Exception{Files.createDirectories(p.getParent());Files.write(p,s.getBytes(StandardCharsets.UTF_8));}
 public static void main(String[] args)throws Exception {
  Path root=Paths.get(args[0]); System.setProperty("test.game",root.toString());
  Path dir=root.resolve("config");System.setProperty("test.config",dir.toString());
  Path file=dir.resolve("zerovisual.json"), profiles=dir.resolve("zerovisual/profiles");
  ModuleManager modules=new ModuleManager();ConfigManager c=new ConfigManager(modules);
  c.save();byte[] original=Files.readAllBytes(file);
  write(profiles.resolve("invalid.json"),"{\"modules\":{\"A\":{\"settings\":{\"Flag\":false},\"hud\":{\"x\":0.8,\"y\":0.2}},\"B\":7}}");
  require(!c.loadProfile("invalid"),"invalid profile accepted");
  require(modules.a.flag.value&&!modules.a.hasCustomPosition(),"partial profile state survived");
  require(Arrays.equals(original,Files.readAllBytes(file)),"failed profile changed disk");
  write(file,"{broken");byte[] broken=Files.readAllBytes(file);
  ConfigManager failed=new ConfigManager(modules);failed.load();failed.save();
  boolean preserved=Arrays.equals(broken,Files.readAllBytes(file));
  if(!preserved){
   try(java.util.stream.Stream<Path> paths=Files.list(dir)){
    require(paths.filter(p->p.getFileName().toString().startsWith("zerovisual-unreadable-")).anyMatch(p->{try{return Arrays.equals(broken,Files.readAllBytes(p));}catch(Exception e){return false;}}),"original lost without backup");
   }
  }
  require(failed.saveProfile("recovery"),"could not save recovery profile");
  require(failed.loadProfile("recovery"),"explicit recovery failed");
  try(java.util.stream.Stream<Path> paths=Files.list(dir)){
   Path backup=paths.filter(p->p.getFileName().toString().startsWith("zerovisual-unreadable-")).findFirst().orElseThrow(()->new AssertionError("no backup"));
   require(Arrays.equals(broken,Files.readAllBytes(backup)),"backup differs from original");
  }
  modules.a.flag.value=false;failed.save();
  require(new String(Files.readAllBytes(file),StandardCharsets.UTF_8).contains("false"),"saving remained blocked after recovery");
  Files.createDirectories(profiles.resolve("occupied.json"));write(profiles.resolve("occupied.json/keep"),"preserve");
  require(!failed.saveProfile("occupied"),"failed replacement reported success");
  require(Files.exists(profiles.resolve("occupied.json/keep")),"failed replacement destroyed destination");
  try(java.util.stream.Stream<Path> paths=Files.list(profiles)){require(paths.noneMatch(p->p.toString().endsWith(".tmp")),"temporary files leaked");}
  boolean forge=args[1].equals("1.8.9")||args[1].equals("1.12.2");
  int shift=forge?54:344, n=forge?49:78;
  write(profiles.resolve("modern.json"),"{\"modules\":{\"ClickGUI\":{\"key\":344},\"CinematicCamera\":{\"key\":78,\"settings\":{\"Extra\":17}},\"Absent\":{\"key\":264},\"A\":{\"key\":0},\"B\":{\"key\":-1}}}");
  require(c.loadProfile("modern") && modules.menu.getKey()==shift && modules.camera.getKey()==n,"GLFW import");
  require(modules.a.getKey()==(forge?0:-1)&&modules.b.getKey()==(forge?0:-1),"unbound sentinel");
  require(c.saveProfile("portable") && c.loadProfile("portable"),"portable round trip");
  require(modules.menu.getKey()==shift && modules.camera.getKey()==n,"double conversion");
  String saved=new String(Files.readAllBytes(file),StandardCharsets.UTF_8);
  require(saved.contains("Absent")&&saved.contains("Extra")&&saved.contains("glfw"),"missing profile data");
  write(profiles.resolve("legacy.json"),"{\"modules\":{\"ClickGUI\":{\"key\":54},\"CinematicCamera\":{\"key\":49},\"A\":{\"key\":0},\"B\":{\"key\":208}}}");
  require(c.loadProfile("legacy") && modules.menu.getKey()==shift && modules.camera.getKey()==n && modules.b.getKey()==(forge?208:264),"LWJGL import");
  write(profiles.resolve("lost.json"),"{\"modules\":{\"ClickGUI\":{\"key\":-1}}}");
  require(c.loadProfile("lost") && modules.menu.getKey()==shift,"menu recovery");
  modules.a.resetPosition();
  require(c.saveProfile("defaults"),"default layout save failed");
  modules.a.setHudPosition(0.6f,0.3f);
  require(c.loadProfile("defaults")&&!modules.a.hasCustomPosition(),"previous HUD position leaked into defaults");
  modules.a.setHudPosition(0.6f,0.3f);
  write(profiles.resolve("overflow.json"),"{\"modules\":{\"A\":{\"hud\":{\"x\":1e100,\"y\":0.5}}}}");
  require(!c.loadProfile("overflow")&&modules.a.getHudX()==0.6f,"invalid HUD position accepted");
  write(profiles.resolve("badmenu.json"),"{\"modules\":{},\"gui\":{\"HUD\":{\"x\":\"NaN\",\"y\":2}}}");
  require(!c.loadProfile("badmenu"),"non-finite menu position accepted");
  write(profiles.resolve("empty.json"),"{}");
  require(!c.loadProfile("empty"),"unrelated JSON accepted as a profile");
  System.out.println("PASS: rollback, preservation, explicit recovery/backup, subsequent save, failed replacement");
 }
}
'''

def main():
 parser=argparse.ArgumentParser();parser.add_argument('--gson',required=True);args=parser.parse_args()
 repo=Path(__file__).resolve().parents[2];gson=str(Path(args.gson).resolve())
 with tempfile.TemporaryDirectory(prefix='zv-config-tests-') as temp:
  base=Path(temp);src=base/'src';src.mkdir()
  for name,text in STUBS.items():
   path=src/name;path.parent.mkdir(parents=True,exist_ok=True);path.write_text(text,encoding='utf-8')
  harness=src/'ConfigRegression.java';harness.write_text(HARNESS,encoding='utf-8')
  for version in VERSIONS:
   classes=base/version/'classes';classes.mkdir(parents=True)
   real=repo/version/'src/main/java/com/zerovisual/config'
   sources=[str(p) for p in src.rglob('*.java')]+[str(real/'ConfigManager.java'),str(real/'ConfigFiles.java'),str(real/'ProfileKeys.java')]
   subprocess.run(['javac','-encoding','UTF-8','-cp',gson,'-d',str(classes),*sources],check=True)
   import os
   result=subprocess.run(['java','-cp',str(classes)+os.pathsep+gson,'ConfigRegression',str(base/version/'game'),version],check=True,text=True)
   print(version,'config regression passed')

if __name__=='__main__':main()
