import assert from "node:assert/strict";
import { handleAi } from "../../relay/src/ai.js";

const cache = new Map();
globalThis.caches = { default: {
	async match(key) { return cache.get(key.url)?.clone(); },
	async put(key, value) { cache.set(key.url, value); },
} };
let calls = 0;
const env = { AI: { async run() {
	return JSON.stringify({ tips: [{ text: "Tip " + ++calls, level: "info" }] });
} } };
async function advice(state, debug = false) {
	const request = new Request("https://example.test/ai" + (debug ? "?debug=1" : ""), {
		method: "POST", body: JSON.stringify(state),
	});
	const response = await handleAi(request, env, { waitUntil() {} });
	assert.equal(response.status, 200);
	return response.json();
}

const calm = await advice({});
assert.deepEqual(await advice({}), calm);
const active = { underAttack: true };
assert.notDeepEqual(await advice(active), calm);
const left = { ...active, attacker: { dir: "left" } };
const right = { ...active, attacker: { dir: "right" } };
assert.notDeepEqual(await advice(left), await advice(right));
assert.ok((await advice({}, true)).raw);
assert.deepEqual(await advice({}), calm);
assert.equal(calls, 5);
console.log("PASS: cache reuse, attack state, direction and debug isolation");
