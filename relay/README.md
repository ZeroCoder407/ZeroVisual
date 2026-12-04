# ZeroVisual relay

A small Cloudflare Worker for the parts of ZeroVisual that need something between players or between a player and a
music service. Vanilla servers pass no mod data between players, so the relay does three jobs through one room per
server:

- **emotes** — who started or stopped which dance (`{"t":"play","id":"..."}` / `{"t":"stop"}`), so players with
  ZeroVisual see each other's emotes;
- **cosmetics** — which of the player's cosmetics are on (`{"t":"look","cos":{...}}`): halo (and its colour), wings
  (and their style), the cone hat. The client also uses the presence of a look to show the small ZeroVisual plate
  above the name tag;
- **music together** — the track a player listens to and its position, so a friend can listen to the same song at the
  same moment. Only the service, the track id and the position go out.

It also answers the music searches of MusicMenu (`/music/...`) through the official APIs of the services, cached for a
few minutes, so the game needs no keys. The audio itself does not pass through the relay (Audiomack only gets a short
redirect); YouTube is played by the official player in a browser tab (`/player`).

It receives the player UUID, the emote id, the cosmetics state, the track id and a hash of the server address. Nothing
is stored: each room lives in memory while somebody is in it, and the room is dropped when the last player leaves.
Players can turn sharing off: EmoteMenu → "Show to other players" / "Share cosmetics", MusicMenu → "Together".

## Deploy

```bash
cd relay
npx wrangler login
npx wrangler deploy
```

The public relay is `https://zerovisual-relay.zerovisual.workers.dev`. The deploy goes to the Cloudflare account that
`wrangler` is logged into: if that is another account, it creates a separate worker at that account's own
`*.workers.dev` address, and the game keeps using the old one. Check the address in the deploy output. For a new
address change `RELAY_URL` in `EmoteSync.java` in every game version, with `wss://` instead of `https://`.

### Keys and variables

All are optional: a service without its key is silently left out of the search list.

| Name | Kind | Used by |
| --- | --- | --- |
| `YOUTUBE_API_KEY` | secret | YouTube search and charts (quota 10 000 units a day, answers cached up to a day) |
| `JAMENDO_CLIENT_ID` | var (public) | Jamendo, in `wrangler.toml` |
| `AUDIUS_API_KEY` | var (public) | Audius app name, in `wrangler.toml` |
| `AUDIOMACK_CONSUMER_KEY`, `AUDIOMACK_CONSUMER_SECRET` | secrets | Audiomack search and the short stream redirect |
| `OPENVERSE_CLIENT_ID`, `OPENVERSE_CLIENT_SECRET` | secrets | Openverse. Without them Openverse is skipped: the anonymous limit is shared by the whole Cloudflare network and is usually used up |

```bash
npx wrangler secret put YOUTUBE_API_KEY
npx wrangler secret put AUDIOMACK_CONSUMER_KEY
npx wrangler secret put AUDIOMACK_CONSUMER_SECRET
npx wrangler secret put OPENVERSE_CLIENT_ID
npx wrangler secret put OPENVERSE_CLIENT_SECRET
```

Two services are limited by their side, not by the relay:

- **Audius** often answers Cloudflare Workers with a challenge page (403). The relay then skips Audius for an hour
  instead of asking on every search.
- **Jamendo** answers the public client id with an empty list for searches and orders; only its plain catalogue works,
  so it usually contributes nothing. Its tracks still arrive through Openverse when Openverse has keys.

## Routes

| Route | What it does |
| --- | --- |
| `GET /music/search?svc=all\|youtube\|audius\|hearthis\|archive\|audiomack\|jamendo\|openverse&q=&region=RU` | mixed or single-service search; without `q`, the popular tracks; `region` (two letters from the game language) selects the YouTube charts |
| `GET /music/track?svc=&id=` | one track by the id the search returned |
| `GET /music/stream?svc=audiomack&id=` | 302 to a fresh Audiomack stream address (they live for seconds) |
| `GET /player` | the page with the official YouTube IFrame player, used by YouTubeLink |
| `WS /link/<32 hex>?role=game\|page` | the game ↔ player tab link; the secret is in the URL fragment and never reaches the server |
| `WS /room/<32 hex>?uuid=<lowercase uuid>` | one game server's room: emotes, cosmetics and music together |

Search answers are cached 10 minutes (YouTube searches a day, its charts an hour), tracks an hour. The cache key
includes the service, the region and the query.

### Room messages

Server → client: `{"t":"play","uuid","id"}`, `{"t":"stop","uuid"}`, `{"t":"music","uuid","svc","id","pos","paused"}`
(plus `title`, `artist`, `app` for the Windows system player), `{"t":"look","uuid","cos":{"h","hc","w","ws","c","a"}}`.
A `look` without `cos` means the player takes the cosmetics off or leaves. The room repeats the current state of every
player to a newcomer, so nothing has to be kept on the client across reconnects.

Client → server: `play` / `stop`, `music` (without a track id it clears), `look` (fields: `h` halo, `hc` its ARGB
colour, `w` wings, `ws` wing style index, `c` cone hat, `a` the player's accent colour).

## Try it locally

```bash
npx wrangler dev --port 8799 --local
```

Then start the game with `-Dzerovisual.relay=ws://127.0.0.1:8799`. A local room is handy to check the emote,
cosmetics and "together" sync between two game windows.
