import {readFileSync} from "node:fs";
import vm from "node:vm";
import assert from "node:assert/strict";
const js = readFileSync(new URL("../playlist-bridge/popup.js", import.meta.url),"utf8").split("async function run")[0];
for (const hostname of ["open.spotify.com","music.yandex.ru","vk.com","music.youtube.com","soundcloud.com","www.deezer.com","music.apple.com"]) {
  let timer, clicks=0;
  const messages=[], commands=["key:session","toggle","next","prev","song:Artist\tTitle","stop"];
  const button={click(){clicks++;}};
  const row={closest(){},querySelectorAll(){return [{textContent:"Artist"}]},
    querySelector(s){return s.startsWith("button")?button:{textContent:"Title"}}};
  const env={location:{hostname,pathname:"/playlist",search:""},
    document:{querySelectorAll:()=>[row],querySelector:()=>button},
    setTimeout(cb){timer=cb;},clearTimeout(){},
    chrome:{runtime:{sendMessage(msg){messages.push(msg);return commands.shift();}}}};
  vm.runInNewContext(js,env);
  await env.collect("connect","ZV-12345-test");
  while(commands.length) await timer();
  assert.equal(clicks,4);
  assert.ok(messages[0].list.endsWith("Artist\tTitle"));
  assert.equal(messages[1].code,"ZV-12345-session");
  assert.equal(messages[1].list,undefined);
  console.log(hostname,"OK");
}

{
  let time=0, timer, interrupt;
  const pane={scrollHeight:300,clientHeight:100,scrollTop:0,isConnected:true};
  const env={location:{hostname:"open.spotify.com",pathname:"/playlist/a",search:""},
    document:{scrollingElement:pane,querySelectorAll(){
      const index=1+Math.floor(pane.scrollTop/100);
      return [{parentElement:pane,closest:()=>({getAttribute:()=>String(index)}),
        querySelectorAll:()=>[],querySelector:()=>({textContent:env.location.pathname+index})}];
    }},
    getComputedStyle:()=>({overflowY:"auto"}),Date:{now:()=>time},
    setTimeout(cb){timer=cb;return 1;},clearTimeout(){timer=null;},
    addEventListener(name,cb){interrupt=cb;},removeEventListener(){}};
  vm.runInNewContext(js,env);
  await env.collect("auto");
  time+=1000;await env.collect("auto");
  for(let i=0;timer&&i<30;i++)timer();
  assert.equal(env.zvPlaylist.songs.size,3);
  assert.equal(pane.scrollTop,0);
  env.location.pathname="/playlist/b";
  await env.collect("auto");
  assert.equal(env.zvPlaylist.songs.size,0);
  time+=1000;await env.collect("auto");
  interrupt();
  assert.equal(timer,null);
  assert.equal(env.zvPlaylist.songs.size,1);
  console.log("Automatic scrolling, reset and interrupt OK");
}
