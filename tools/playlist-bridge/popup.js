async function collect(action, code) {
  if (action === "disconnect") {
    globalThis.zvPlaylist?.cancel?.();
    clearTimeout(globalThis.zvPlaylist?.poll);
    delete globalThis.zvPlaylist;
    globalThis.zvDisabled = true;
    return {message:"Отключено"};
  }
  const host = location.hostname;
  const source = host === "open.spotify.com" ? "Spotify"
    : /^music\.yandex\.(ru|com|kz|by|uz)$/.test(host) ? "Яндекс Музыка"
    : /^(?:music\.|m\.)?vk\.(?:com|ru)$/.test(host) ? "VK Музыка" : host === "music.youtube.com" ? "YouTube Music"
    : host === "soundcloud.com" ? "SoundCloud"
    : host === "www.deezer.com" ? "Deezer" : host === "music.apple.com" ? "Apple Music" : "";
  if (!source) return null;
  const url = location.pathname + location.search;
  const clean = s => (s || "").replace(/\s+/g, " ").trim().slice(0, 200);
  if (action === "auto" && globalThis.zvDisabled) return;
  if (action === "connect" || action === "start") globalThis.zvDisabled = false;
  const state = globalThis.zvPlaylist ||= {songs:new Map(),rows:new Map()};
  const playlist = /\/(playlists?|sets|audio_playlist|collection\/tracks|liked-songs|music\/playlist)(?:[/?_-]|$)|[?&](?:list|z=audio_playlist)=?/i.test(url)
    || /\/audios?-?\d*($|\?)/.test(url) || host.startsWith("music.vk.");
  if (state.url !== url || action==="start") {
    state.cancel?.();
    state.url = url;
    state.songs.clear();
    state.rows.clear();
    state.scanned = false;
    state.ready = action==="auto" ? Date.now()+700 : 0;
  }
  if (action==="auto" && (!playlist && !state.connected || Date.now()<state.ready)) return;
  function read() {
    if (url !== location.pathname + location.search) return;
    state.rows.clear();
    const rows = document.querySelectorAll('.songs-list-row, [data-testid="track-item"], [data-testid="track-row"], ytmusic-responsive-list-item-renderer, .trackItem, .soundList__item, [data-testid="tracklist-row"], .audio_row, .d-track, [class*="PlaylistTrack_root"], [class*="TrackContainer_root"], [class*="AudioRow__root"]');
    for (const row of rows) {

      const title = clean(row.querySelector('.songs-list-row__song-name, [data-testid="track-title"], .title a, .trackItem__trackTitle, .soundTitle__title, .audio_row__title_inner, .d-track__title, a[href*="/track/"], [class*="Meta_title"], [class*="AudioRow__title"]')?.textContent);
      if (!title) continue;
      const names = [...row.querySelectorAll('.songs-list-row__by-line a, [data-testid="artist-name"], .secondary-flex-columns a, .soundTitle__username, .trackItem__username, a[href*="/artist/"], .audio_row__performers a, .d-track__artists a, [class*="AudioRow__artist"]')].map(a => clean(a.textContent)).filter(Boolean);
      const artist = [...new Set(names)].join(", ").slice(0,200) || clean(row.querySelector('.audio_row__performers, .d-track__artists, [class*="Meta_artists"]')?.textContent);
      const text = artist ? artist + "\t" + title : title;
      const pos = row.closest("[aria-rowindex]")?.getAttribute("aria-rowindex") || "";
      if (state.songs.size < 1000 || state.songs.has(pos || text)) state.songs.set(pos || text, text);
      state.rows.set(text,row);
    }
  }
  function ordered() {
    const entries = [...state.songs];
    if (entries.every(([key])=>/^\d+$/.test(key))) entries.sort((a,b)=>Number(a[0])-Number(b[0]));
    return entries.map(([,text])=>text);
  }
  state.read = read;
  state.ordered = ordered;
  read();
  if (!globalThis.zvDisabled && (playlist || action==="start") && !state.scanned && state.rows.size && document.scrollingElement && !document.hidden) {
    state.scanned = true;
    let pane = state.rows.values().next().value.parentElement;
    while (pane && !(pane.scrollHeight>pane.clientHeight && /auto|scroll/.test(getComputedStyle(pane).overflowY))) pane = pane.parentElement;
    pane ||= document.scrollingElement;
    const initial = pane.scrollTop;
    let stalled=0, steps=0, timer;
    const events = ["wheel","pointerdown","touchstart","keydown"];
    const cancel = () => {
      clearTimeout(timer);
      events.forEach(name=>removeEventListener(name,cancel,true));
      state.cancel = null;
    };
    state.cancel = cancel;
    events.forEach(name=>addEventListener(name,cancel,{capture:true,passive:true}));
    function advance() {
      if (url !== location.pathname + location.search || !pane.isConnected) return cancel();
      read();
      const next = Math.min(pane.scrollHeight-pane.clientHeight, pane.scrollTop+Math.max(1,Math.floor(pane.clientHeight*.72)));
      stalled = next<=pane.scrollTop+1 ? stalled+1 : 0;
      if (document.hidden || stalled>=5 || ++steps>240 || state.songs.size>=1000) {
        cancel();
        pane.scrollTop = initial;
        return;
      }
      pane.scrollTop = next;
      timer=setTimeout(advance,400);
    }
    pane.scrollTop = 0;
    timer=setTimeout(advance,400);
  }
  if (action === "connect") {
    state.ready = 0;
    clearTimeout(state.poll);
    const session = state.session = {};
    state.connected = true;
    const controls = {
      prev:'[data-testid="previous_button"], .previous-button, [data-testid="control-button-skip-back"], .playControls__prev, .audio_page_player_prev, .top_audio_player_prev, .prev-button, [class*="PlayerBar"] [aria-label*="Предыдущ"], [class*="PlayerBar"] [aria-label*="Previous"]',
      toggle:'[data-testid="play_button"], [data-testid="pause_button"], .playback-play__play, .playback-play__pause, [data-testid="control-button-playpause"], .playControls__play, .audio_page_player_play, .top_audio_player_play, #play-pause-button, [class*="PlayerBar"] [class*="playButton"], [class*="PlayerBar"] [aria-label*="Пауза"], [class*="PlayerBar"] [aria-label*="Воспроизвести"]',
      next:'[data-testid="next_button"], .next-button, [data-testid="control-button-skip-forward"], .playControls__next, .audio_page_player_next, .top_audio_player_next, .next-button, [class*="PlayerBar"] [aria-label*="Следующ"], [class*="PlayerBar"] [aria-label*="Next"]'
    };
    let last, error;
    async function poll() {
      if (globalThis.zvPlaylist !== state || state.session !== session) return false;
      if (state.url !== location.pathname + location.search || Date.now()<state.ready) {
        state.poll = setTimeout(poll,500);
        return true;
      }
      state.read();
      const songs = state.ordered();
      const list = "#ZV\t" + source + "\n" + songs.join("\n");
      let cmd;
      try { cmd = await chrome.runtime.sendMessage({code,list:list===last?undefined:list,error}); }
      catch { cmd = "stop"; }
      if (globalThis.zvPlaylist !== state || state.session !== session) return false;
      if (!cmd || cmd==="stop") { state.connected=false; return false; }
      if (cmd.startsWith("key:")) {
        code = code.split("-").slice(0,2).join("-") + "-" + cmd.slice(4);
        cmd = "ok";
      }
      last = list;
      if (cmd !== "ok") {
        const row = cmd.startsWith("song:") && state.rows.get(cmd.slice(5));
        const button = Object.hasOwn(controls,cmd) ? document.querySelector(controls[cmd])
          : row?.querySelector('button[data-testid="play-button"], button[aria-label^="Play"], button[aria-label^="Воспроизвести"], .audio_row__play_btn, .d-track__play, .trackItem__playButton, .sc-button-play, ytmusic-play-button-renderer, [class*="playButton"]');
        if (button && !button.disabled) { button.click(); error = undefined; }
        else if (row && source==="Spotify") {
          row.dispatchEvent(new MouseEvent("dblclick",{bubbles:true}));
          error = undefined;
        } else error = "unavailable";
      }
      state.poll = setTimeout(poll, 1250);
      return true;
    }
    return {message:await poll() ? "Подключено · " + source : "Нет связи. Получи новый код в MusicMenu."};
  }
  return {source, scanning:!!state.cancel, count:state.songs.size, text:action === "copy" ? "#ZV\t" + source + "\n" + ordered().join("\n") : ""};
}

async function run(action) {
  const status = document.querySelector("#status");
  try {
    const [tab] = await chrome.tabs.query({active:true,currentWindow:true});
    const [{result}] = await chrome.scripting.executeScript({target:{tabId:tab.id},func:collect,args:[action,document.querySelector("#code").value.trim()]});
    if (result?.message) {status.textContent=result.message;return;}
    if (!result) {status.textContent = "Открой плейлист в поддерживаемом веб-плеере."; return;}
    status.textContent = result.source + " · Треков найдено " + result.count + (result.scanning ? " · сбор…" : "");
    if (result.scanning && action!=="copy") setTimeout(()=>run("count"),1000);
    if (action === "copy" && result.count) {
      await navigator.clipboard.writeText(result.text);
      status.textContent = "Скопировано " + result.count + ". В MusicMenu нажми «Вставить список».";
    }
  } catch { status.textContent = "Не удалось прочитать список или скопировать его. Проверь доступ к вкладке."; }
}
if (location.protocol === "chrome-extension:") {
for (const id of ["start","copy","connect","disconnect"]) document.querySelector("#"+id).onclick = () => run(id);
run("count");
} else {

  const interval = setInterval(() => {
    if (!chrome.runtime?.id) { clearInterval(interval); globalThis.zvPlaylist?.cancel?.(); return; }
    collect("auto");
  }, 1000);
  collect("auto");
}
