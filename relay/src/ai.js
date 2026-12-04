// AI fight advice for ZeroVisual. The main path is Workers AI (@cf/openai/gpt-oss-20b): the model runs on
// Cloudflare, so no provider key leaves the worker. Groq stays as a fallback for deployments where the AI binding
// is missing. The game only sees the short tips; the relay sends a small, anonymous snapshot of the situation and
// asks for advice only - it never performs an action, and the prompt says so.
const GROQ = "https://api.groq.com/openai/v1";
const MODEL = "openai/gpt-oss-20b";
const MAX_BODY = 2000;
const MAX_TIPS = 3;
const TTL = 30;
const LEVELS = new Set(["danger", "warn", "info"]);

export async function handleAi(request, env, ctx) {
	if (request.method !== "POST") return json({ error: "method" }, 405);
	if (!env.AI && !env.GROQ_API_KEY) return json({ error: "not_configured" }, 503);

	const text = await request.text();
	if (text.length > MAX_BODY) return json({ error: "body" }, 413);
	let state;
	try {
		state = clean(JSON.parse(text));
	} catch {
		return json({ error: "json" }, 400);
	}
	const lang = state.lang === "ru" ? "ru" : "en";
	delete state.lang;

	// the same kind of situation within half a minute is answered from the cache: many ticks, one model call
	const hash = await digest(signature(state, lang));
	const key = new Request(`https://cache.zerovisual/ai/v1/${hash}`);
	const cached = await caches.default.match(key);
	if (cached) return cached;

	let result;
	try {
		result = await ask(env, state, lang);
	} catch (e) {
		return json({ error: e.message === "not_configured" ? "not_configured" : "upstream" }, 502);
	}
	const debug = new URL(request.url).searchParams.get("debug") === "1";
	const response = json(debug ? { tips: result.tips, raw: result.raw } : { tips: result.tips }, 200, TTL);
	ctx.waitUntil(caches.default.put(key, response.clone()));
	return response;
}

/** Only the known fields, numbers clamped and strings cut: nothing from the game can change the instructions. */
function clean(s) {
	const num = (v, lo, hi) => (typeof v === "number" && Number.isFinite(v) ? Math.max(lo, Math.min(hi, v)) : 0);
	const words = (v, n) => (Array.isArray(v) ? v.filter((w) => typeof w === "string" && /^[a-z_]{1,24}$/.test(w)).slice(0, n) : []);
	const mobs = Array.isArray(s.mobs) ? s.mobs.filter((m) => m && typeof m.type === "string" && /^[a-z_]{1,24}$/.test(m.type)).slice(0, 8).map((m) => ({
		type: m.type,
		dist: Math.round(num(m.dist, 0, 64)),
		targeting: m.targeting === true,
		fuse: m.fuse === true,
	})) : [];
	const t = s.terrain && typeof s.terrain === "object" ? s.terrain : {};
	return {
		hp: num(s.hp, 0, 1),
		food: Math.round(num(s.food, 0, 20)),
		armor: Math.round(num(s.armor, 0, 30)),
		effects: words(s.effects, 6),
		mobs,
		players: Math.round(num(s.players, 0, 50)),
		arrows: Math.round(num(s.arrows, 0, 10)),
		fall: Math.round(num(s.fall, 0, 64)),
		night: s.night === true,
		terrain: { lava: t.lava === true, cliff: t.cliff === true, fire: t.fire === true, water: t.water === true },
		lang: typeof s.lang === "string" ? s.lang : "en",
	};
}

async function ask(env, state, lang) {
	const system = `You are a Minecraft survival coach. The player's client sends a JSON snapshot of the situation. ` +
		`Reply with JSON only, exactly {"tips":[{"text":"...","level":"danger|warn|info"}]}. ` +
		`Give at most ${MAX_TIPS} tips, the most dangerous first. Each tip is one concrete action the player can do right now: ` +
		`move away, retreat, eat, drink, block with a shield, jump, place a block, swim up, light the area, stop fighting. ` +
		`Use only the data; never invent mobs, items or terrain. Do not suggest cheats, macros, automation, or controlling other players or mobs. ` +
		`Each text is imperative and under 60 characters. If the situation is safe, return {"tips":[]}. ` +
		`Write in ${lang === "ru" ? "Russian" : "English"}.`;
	if (env.AI) {
		// the same open-weight model on Cloudflare's own GPUs: Groq answers Cloudflare's egress with 403
		const messages = [{ role: "user", content: system + "\n\nSituation: " + JSON.stringify(state) }];
		let answer;
		try {
			answer = await env.AI.run("@cf/openai/gpt-oss-20b", { messages, max_tokens: 1500, temperature: 0.5, reasoning_effort: "low", response_format: { type: "json_object" } });
		} catch {
			try {
				answer = await env.AI.run("@cf/openai/gpt-oss-20b", { messages, max_tokens: 1500, temperature: 0.5, reasoning_effort: "low" });
			} catch {
				answer = await env.AI.run("@cf/openai/gpt-oss-20b", { messages, max_tokens: 1500, temperature: 0.5 });
			}
		}
		const text = typeof answer === "string" ? answer : answer?.response ?? answer?.choices?.[0]?.message?.content ?? "";
		if (!text) return { tips: [], raw: JSON.stringify(answer).slice(0, 600) };
		return { tips: parse(text), raw: text.slice(0, 600) };
	}
	let response = await call(env, system, state, true);
	if (response.status === 400) response = await call(env, system, state, false);
	if (!response.ok) {
		const detail = await response.clone().text().catch(() => "");
		console.error("groq", response.status, detail.slice(0, 160).replace(/\s+/g, " "));
		throw new Error("upstream");
	}
	const body = await response.json();
	const content = body?.choices?.[0]?.message?.content ?? "";
	return { tips: parse(content), raw: String(content).slice(0, 600) };
}

function call(env, system, state, jsonMode) {
	const body = {
		model: MODEL,
		// gpt-oss works best with the instructions in the user message, without a system prompt
		messages: [{ role: "user", content: system + "\n\nSituation: " + JSON.stringify(state) }],
		temperature: 0.5,
		max_completion_tokens: 300,
		stream: false,
		reasoning_effort: "low",
	};
	if (jsonMode) {
		body.response_format = { type: "json_object" };
		// without this JSON mode answers 400: the raw reasoning would break the JSON
		body.reasoning_format = "hidden";
	}
	const base = env.AI_BASE || GROQ;
	const headers = { Authorization: `Bearer ${env.GROQ_API_KEY}`, "Content-Type": "application/json" };
	// a gateway made after the authenticated-gateway change wants its own token as well
	if (env.AI_GATEWAY_TOKEN) headers["cf-aig-authorization"] = `Bearer ${env.AI_GATEWAY_TOKEN}`;
	return fetch(base + "/chat/completions", {
		method: "POST",
		headers,
		body: JSON.stringify(body),
	});
}

function parse(content) {
	let text = String(content).trim();
	const open = text.indexOf("{");
	const close = text.lastIndexOf("}");
	if (open >= 0 && close > open) text = text.slice(open, close + 1);
	let data;
	try {
		data = JSON.parse(text);
	} catch {
		return [];
	}
	if (!Array.isArray(data?.tips)) return [];
	const out = [];
	for (const tip of data.tips) {
		if (!tip || typeof tip.text !== "string") continue;
		const text = tip.text.replace(/\s+/g, " ").trim().slice(0, 80);
		if (!text) continue;
		out.push({ text, level: LEVELS.has(tip.level) ? tip.level : "info" });
		if (out.length >= MAX_TIPS) break;
	}
	return out;
}

/** A coarse description for the cache: distances and exact numbers change every tick, the advice does not. */
function signature(state, lang) {
	const level = (v, a, b) => (v < a ? 0 : v < b ? 1 : 2);
	const mobs = state.mobs
		.map((m) => `${m.type}:${m.targeting ? 1 : 0}:${m.fuse ? 1 : 0}:${m.dist <= 5 ? 0 : m.dist <= 10 ? 1 : 2}`)
		.sort()
		.join(",");
	return JSON.stringify({
		hp: level(state.hp, 0.3, 0.6),
		food: level(state.food, 6, 12),
		armor: level(state.armor, 5, 12),
		effects: [...state.effects].sort(),
		mobs,
		players: Math.min(2, state.players),
		arrows: Math.min(1, state.arrows),
		fall: state.fall > 3,
		night: state.night,
		terrain: state.terrain,
		lang,
	});
}

async function digest(text) {
	const bytes = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text));
	return [...new Uint8Array(bytes)].slice(0, 16).map((b) => b.toString(16).padStart(2, "0")).join("");
}

function json(body, status = 200, ttl = 0) {
	return new Response(JSON.stringify(body), {
		status,
		headers: {
			"Content-Type": "application/json; charset=utf-8",
			"Cache-Control": ttl > 0 ? `public, max-age=${ttl}` : "no-store",
		},
	});
}
