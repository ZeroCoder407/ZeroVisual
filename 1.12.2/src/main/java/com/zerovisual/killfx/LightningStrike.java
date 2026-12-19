package com.zerovisual.killfx;

import com.zerovisual.fx.Quads;
import com.zerovisual.render.WorldRender;
import org.joml.Matrix4f;
import java.util.Random;

public final class LightningStrike {
	public static final float IMPACT = 0.72f, SWAP = IMPACT + 0.13f, RETURN = SWAP + 1f;
	private static final float BURN = RETURN + 0.52f, DURATION = 0.95f;
	public static final float END = BURN + DURATION + 1.05f;

	public static float lift(float time) {

		float t = clamp((time - IMPACT) / (RETURN + 0.22f - IMPACT));
		return 7.2f * t * (1 - t);
	}

	public static float spread(float time) {
		return clamp((time - IMPACT) / 0.09f) * clamp((RETURN + 0.22f - time) / 0.25f);
	}

	public static float cut(float time, float height) {
		return height * (1 - clamp((time - BURN) / DURATION));
	}

	private static float clamp(float t) { return Math.min(1, Math.max(0, t)); }
	private static int tint(int rgb, float a) { return rgb | (Math.round(255 * clamp(a)) << 24); }

	public static void draw(float x, float y, float z, float h, float time, long seed) {
		float age = time - IMPACT;
		float lift = lift(time);
		float flash = age < 0 ? 0 : clamp(1 - age / 0.49f);
		float cloud = clamp(time / 0.38f) * clamp((RETURN + 0.22f - time) / 0.72f);
		Matrix4f origin = new Matrix4f().translation(x, y, z).rotateY((float)Math.atan2(-x, -z));
		WorldRender.quads(q -> {
			Random rng = new Random(seed);
			Matrix4f sky = new Matrix4f(origin).translate(0, h + 3, 0).scale(cloud);
			for (int i = 0; i < 16 && cloud > 0; i++) {
				float a = i * 2.4f + time * 0.16f, r = (float)Math.sqrt(i / 15f);
				float size = 0.46f + rng.nextFloat() * 0.32f;
				Matrix4f puff = new Matrix4f(sky).translate(r * (float)Math.cos(a),
					0.27f - r * 0.31f + rng.nextFloat() * 0.13f, r * (float)Math.sin(a))
					.scale(size, size * 0.73f, size);
				puff(q, puff, cloud, flash);
			}
			if (time >= BURN) ash(q, origin, h, time - BURN, new Random(seed));
		});
		if (flash > 0) WorldRender.quadsAdditive(q -> {
			Random rng = new Random(seed + (int)(age * 15));
			float top = h + 2.94f, bottom = h * 0.88f + lift;
			float px = 0, py = top;
			for (int i = 1; i <= 26; i++) {
				float f = i / 26f;
				float nx = (px * 0.79f + (rng.nextFloat() - 0.5f) * 0.39f) * clamp((1 - f) * 6);
				float ny = top + (bottom - top) * f;
				arc(q, origin, px, py, nx, ny, 0.041f, flash);
				if (i % 5 == 2) {
					float bx = nx, by = ny, side = rng.nextBoolean() ? 1 : -1;
					for (int j = 0; j < 9; j++) {
						float ex = bx + side * (rng.nextFloat() * 0.21f - 0.036f);
						float ey = by - rng.nextFloat() * 0.16f;
						arc(q, origin, bx, by, ex, ey, 0.017f * (1 - j / 10f), flash * (1 - j / 10f));
						bx = ex;
						by = ey;
					}
				}
				px = nx;
				py = ny;
			}
		});
	}

	private static void arc(Quads q, Matrix4f m, float x, float y, float u, float v, float w, float power) {
		int halo = tint(0x567dff, power * 0.24f), edge = tint(0x819fff, power * 0.62f), core = tint(0xf4ffff, power);
		q.line(m, x, y, u, v, w * 6, halo, halo);
		q.line(m, x, y, u, v, w * 2.4f, edge, edge);
		q.line(m, x, y, u, v, w, core, core);
	}

	private static final float[] SIN = new float[13], COS = new float[13];
	static {
		for (int i = 0; i <= 12; i++) {
			SIN[i] = (float)Math.sin(i * Math.PI / 6);
			COS[i] = (float)Math.cos(i * Math.PI / 6);
		}
	}

	private static void puff(Quads q, Matrix4f m, float opacity, float flash) {
		for (int j = 0; j < 6; j++) {
			int c = shade(j, opacity, flash), d = shade(j + 1, opacity, flash);
			for (int i = 0; i < 12; i++) {
				point(q, m, j, i, c);
				point(q, m, j + 1, i, d);
				point(q, m, j + 1, i + 1, d);
				point(q, m, j, i + 1, c);
			}
		}
	}

	private static int shade(int j, float opacity, float flash) {
		int g = 45 + j * 18 + (int)(flash * (6 - j) * 21);
		return tint((g << 16) | ((g + 6) << 8) | (g + 18 + (int)(flash * 54)), opacity * 0.78f);
	}

	private static void point(Quads q, Matrix4f m, int j, int i, int c) {
		q.vertex(m, SIN[j] * COS[i], -COS[j], SIN[j] * SIN[i], c);
	}

	private static void ash(Quads q, Matrix4f origin, float height, float elapsed, Random rng) {
		Matrix4f m = new Matrix4f();
		for (int i = 0; i < 420; i++) {
			float phase = i / 420f;
			float age = elapsed - phase * DURATION;
			if (age < 0) break;
			float x = (rng.nextFloat() - 0.5f) * (phase < 0.25f || phase > 0.61f ? 0.5f : 0.9f);
			float z = (rng.nextFloat() - 0.5f) * 0.4f;
			float speed = 0.4f + rng.nextFloat() * 0.8f;
			float size = 0.014f + rng.nextFloat() * 0.026f;
			float life = 0.55f + rng.nextFloat() * 0.5f;
			int grey = 32 + rng.nextInt(115);
			if (age >= life) continue;
			float t = age / life;
			float y = height * (1 - phase) + speed * age - 0.45f * age * age;
			x += age * (x + 0.43f + 0.17f * (float)Math.sin(i + age * 6));
			z += age * (float)Math.cos(i) * 0.41f;
			m.set(origin).translate(x, y, z).rotateZ(i + age * 5);
			int c = tint(grey * 0x010101, clamp((1 - t) * 2));
			float r = size * (1 - t * 0.65f);
			q.line(m, -r, 0, r, 0, r * 1.6f, c, c);
		}
	}
}
