chrome.runtime.onMessage.addListener((message, sender, respond) => {
  if (!sender.tab || sender.id !== chrome.runtime.id || sender.frameId !== 0) return;
  const pair = /^ZV-(\d{1,5})-([a-f0-9-]{36})$/.exec(message.code);
  if (!pair || +pair[1] > 65535 || +pair[1] < 1024) return;
  fetch("http://127.0.0.1:" + pair[1] + "/music", {
    method:"POST", redirect:"error", credentials:"omit", signal:AbortSignal.timeout(5000),
    headers:{"X-ZV-Key":pair[2],"Content-Type":"application/json"},
    body:JSON.stringify({list:message.list,error:message.error})
  }).then(r => r.ok ? r.text() : "stop").then(respond, () => respond("stop"));
  return true;
});
