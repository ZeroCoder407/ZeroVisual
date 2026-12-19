package com.zerovisual.module.impl.cosmetics;

import com.zerovisual.gui.Theme;
import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.render.ColorUtil;
import com.zerovisual.render.Render2D;
import com.zerovisual.render.WorldRender;
import com.zerovisual.killfx.LightningStrike;
import com.zerovisual.setting.BooleanSetting;
import com.zerovisual.setting.ModeSetting;
import com.zerovisual.util.TargetTracker;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

public class KillEffect extends Module {
	private static final long DURATION = 1200;
	private static final float SOUL_MILLIS = 1900;
	private static final int SOUL_SPARKS = 16;

	private static final float DESCEND_END = 1.4f;
	private static final float ABSORB_END = 2.3f;
	private static final float COLLAPSE_END = 2.85f;
	private static final float HOLE_END = 3.45f;

	public final ModeSetting style = add(new ModeSetting("Style", "Black hole", "Black hole", "Shockwave", "Lightning", "Soul", "Hell", "ArmsLegs", "Sakura"));
	public final BooleanSetting sound = add(new BooleanSetting("Sound", true));

	private final List<Wave> waves = new ArrayList<>();
	private final List<Wave> souls = new ArrayList<>();
	private final List<Hole> holes = new ArrayList<>();

	private final Set<Integer> hidden = Collections.synchronizedSet(new HashSet<>());
	private LivingEntity playedFor;
	private final com.zerovisual.killfx.HellGates hell = new com.zerovisual.killfx.HellGates(this);
	private final com.zerovisual.killfx.TentacleTear tear = new com.zerovisual.killfx.TentacleTear(this);

	public KillEffect() {
		super("KillEffect", "Effect when you kill a target (only you see it)", Category.COSMETICS);
	}

	@Override
	protected void onDisable() {
		waves.clear();
		souls.clear();
		for (Blossom b : blossoms) b.clear();
		storms.clear();
		blossoms.clear();
		holes.clear();
		hell.clear();
		tear.clear();
		hidden.clear();
		playedFor = null;
	}

	public void hide(int entityId) {
		hidden.add(entityId);
	}

	public void unhide(int entityId) {
		hidden.remove(entityId);
	}

	public boolean soundEnabled() {
		return sound.get();
	}

	public boolean isHidden(Entity entity) {
		for (Storm b : storms) if (b.body == entity && b.world == mc.world && (System.nanoTime() - b.start) * 1e-9f < LightningStrike.END) return true;
		for (Blossom b : blossoms) if (b.body == entity && System.nanoTime() - b.start < 3300000000L) return true;
		return !hidden.isEmpty() && hidden.contains(entity.getId());
	}

	@Override
	public void onTick() {
		if (!storms.isEmpty()) {
			long now = System.nanoTime();
			storms.removeIf(b -> {
				float time = (now - b.start) * 1e-9f;
				if (b.world != mc.world || time >= LightningStrike.END) return true;
				if (!b.sounded && time >= LightningStrike.IMPACT) {
					b.sounded = true;
					if (sound.get() && mc.player != null) mc.player.playSound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 0.65f, 1.1f);
				}
				return false;
			});
		}
		if (!blossoms.isEmpty()) {
			long now = System.nanoTime();
			blossoms.removeIf(b -> {
				if (b.world != mc.world || now - b.start >= 3300000000L) {
					b.clear();
					return true;
				}
				b.rain((now - b.start) * 1e-9f);
				return false;
			});
		}
		LivingEntity recent = TargetTracker.lastAttacked(5000);
		if (recent == null || recent.getHealth() > 0) {
			playedFor = null;
		} else if (recent != playedFor) {

			playedFor = recent;
			trigger(recent);
		}
	}

	public void trigger(LivingEntity entity) {
		Vec3d pos = entity.getPos();
		if (style.is("Sakura")) {
			if (blossoms.size() >= 12) blossoms.remove(0).clear();
			blossoms.add(new Blossom(entity, pos, entity.getHeight()));
			if (sound.get()) mc.player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.45f, 1.6f);
		} else if (style.is("Lightning")) {
			if (!(entity instanceof net.minecraft.entity.player.PlayerEntity)) return;
			if (storms.size() >= 8) storms.remove(0);
			storms.add(new Storm(entity, pos, entity.getHeight()));
		} else if (style.is("Black hole")) {
			startHole(entity);
		} else if (style.is("Soul")) {
			souls.add(new Wave(pos, System.currentTimeMillis()));
		} else if (style.is("Hell")) {
			hell.start(entity);
		} else if (style.is("ArmsLegs")) {
			tear.start(entity);
		} else {
			waves.add(new Wave(pos, System.currentTimeMillis()));
			if (sound.get()) mc.player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, 0.6f);
		}
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private void startHole(LivingEntity entity) {
		EntityRenderer renderer = mc.getEntityRenderDispatcher().getRenderer(entity);

		EntityRenderState state = renderer.createRenderState();
		renderer.updateRenderState(entity, state, 1f);
		state.displayName = null;
		state.onFire = false;
		if (state instanceof LivingEntityRenderState living) {

			living.deathTime = 0;
			living.hurt = false;
			living.pitch = 45f;
			living.limbAmplitudeMultiplier = 0;
		}
		int light = mc.getEntityRenderDispatcher().getLight(entity, 1f);
		holes.add(new Hole(state, renderer, entity.getId(), entity.getPos(), entity.getHeight(), light, System.currentTimeMillis()));
		hidden.add(entity.getId());
		if (sound.get()) mc.player.playSound(SoundEvents.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.5f, 0.5f);
	}

	public void render(WorldRenderContext context) {
		hell.render(context);
		tear.render(context);
		if (!storms.isEmpty()) renderLightning(context);
		if (!blossoms.isEmpty()) renderSakura(context);
		if (!souls.isEmpty()) renderSouls(context);
		if (!holes.isEmpty()) renderHoles(context);
		if (waves.isEmpty()) return;
		Vec3d cam = context.camera().getPos();
		long now = System.currentTimeMillis();
		int accent = Theme.accent();
		int light = Theme.accentLight();

		WorldRender.begin();
		Iterator<Wave> it = waves.iterator();
		while (it.hasNext()) {
			Wave wave = it.next();
			float t = (now - wave.start) / (float) DURATION;
			if (t >= 1) {
				it.remove();
				continue;
			}

			for (int i = 0; i < 3; i++) {
				float local = Math.max(0, Math.min(1, t * 1.4f - i * 0.18f));
				if (local <= 0 || local >= 1) continue;
				float eased = 1f - (1f - local) * (1f - local);
				float alpha = 1f - local;
				Vec3d pos = wave.pos.add(0, 0.05 + i * 0.35, 0);
				WorldRender.ring(WorldRender.flat(pos, cam), 0.2f + eased * 2.2f, 0.06f,
					ColorUtil.withAlpha(accent, alpha), ColorUtil.withAlpha(light, alpha), 0.15f);
			}
			float flash = 1f - Math.min(1, t * 2.5f);
			if (flash > 0) {
				Vec3d mid = wave.pos.add(0, 1, 0);
				WorldRender.glowDot(WorldRender.billboard(mid, cam, context.camera().getRotation()), 0.25f + (1 - flash) * 0.4f,
					ColorUtil.withAlpha(light, flash));
			}
		}
		WorldRender.end();
	}

	private void renderHoles(WorldRenderContext context) {
		Vec3d cam = context.camera().getPos();
		Quaternionf rotation = context.camera().getRotation();
		long now = System.currentTimeMillis();
		VertexConsumerProvider.Immediate consumers = mc.getBufferBuilders().getEntityVertexConsumers();

		Iterator<Hole> it = holes.iterator();
		while (it.hasNext()) {
			Hole hole = it.next();
			float s = (now - hole.start) / 1000f;
			if (s >= HOLE_END) {
				hidden.remove(hole.entityId);
				it.remove();
				continue;
			}
			if (s >= ABSORB_END && !hole.collapsed) {
				hole.collapsed = true;
				if (sound.get()) mc.player.playSound(SoundEvents.BLOCK_RESPAWN_ANCHOR_DEPLETE.value(), 0.6f, 0.7f);
			}

			Vec3d rest = hole.pos.add(0, hole.height + 0.9, 0);
			float descend = easeOut(Math.min(1f, s / DESCEND_END));
			Vec3d center = rest.add(0, 7 * (1 - descend), 0);

			float holeSize = 0.55f + 0.15f * Math.max(0, Math.min(1, (s - DESCEND_END) / (ABSORB_END - DESCEND_END)));
			if (s > ABSORB_END) holeSize *= 1f - easeIn(Math.min(1f, (s - ABSORB_END) / (COLLAPSE_END - ABSORB_END)));
			float appear = Math.min(1f, s / 0.35f);

			if (s < ABSORB_END) {
				float pull = s < DESCEND_END ? 0 : easeIn((s - DESCEND_END) / (ABSORB_END - DESCEND_END));
				renderBody(hole, cam, center, pull, consumers);
			}

			WorldRender.begin();
			if (s < COLLAPSE_END && holeSize > 0.01f) drawHole(center, cam, rotation, holeSize, s, appear);
			if (s >= COLLAPSE_END) {
				float w = (s - COLLAPSE_END) / (HOLE_END - COLLAPSE_END);
				drawShockwave(center, cam, rotation, w);
			}
			WorldRender.end();
		}
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private void renderBody(Hole hole, Vec3d cam, Vec3d center, float pull, VertexConsumerProvider.Immediate consumers) {
		float scale = 1f - pull;
		if (scale <= 0.02f) return;

		Vec3d feet = hole.pos.lerp(center.subtract(0, hole.height * 0.5 * scale, 0), pull);
		MatrixStack matrices = new MatrixStack();
		matrices.translate(feet.x - cam.x, feet.y - cam.y, feet.z - cam.z);
		matrices.translate(0, hole.height * 0.5 * scale, 0);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(pull * pull * 720f));
		matrices.scale(scale, scale, scale);
		matrices.translate(0, -hole.height * 0.5, 0);
		Vec3d offset = hole.renderer.getPositionOffset(hole.state);
		matrices.translate(offset.x, offset.y, offset.z);
		hole.renderer.render(hole.state, matrices, consumers, hole.light);
		consumers.draw();
	}

	private static void drawHole(Vec3d center, Vec3d cam, Quaternionf rotation, float r, float seconds, float appear) {
		int blue = 0xFF388CFF, purple = 0xFFB050F5;
		Matrix4f m = WorldRender.billboard(center, cam, rotation);
		float spin = seconds * (seconds > ABSORB_END ? 900f : 220f);
		Matrix4f spun = new Matrix4f(m).rotateZ((float) Math.toRadians(spin));

		int glowA = ColorUtil.withAlpha(purple, 0.45f * appear), glowB = ColorUtil.withAlpha(blue, 0.45f * appear);
		Render2D.shape(spun, -r * 2.2f, -r * 2.2f, r * 4.4f, r * 4.4f, r * 2.2f, 0, r * 1.6f, glowA, glowB, glowA, glowB);
		int ringA = ColorUtil.withAlpha(blue, appear), ringB = ColorUtil.withAlpha(purple, appear);
		Render2D.shape(spun, -r * 1.18f, -r * 1.18f, r * 2.36f, r * 2.36f, r * 1.18f, r * 0.16f, r * 0.12f, ringA, ringB, ringA, ringB);
		int core = ColorUtil.withAlpha(0xFF000000, appear);
		Render2D.shape(m, -r, -r, r * 2, r * 2, r, 0, r * 0.06f, core, core, core, core);

		for (int i = 0; i < 8; i++) {
			double a = Math.toRadians(spin * 1.6f + i * 45);
			float orbit = r * (1.5f + 0.5f * (float) Math.sin(seconds * 3 + i));
			Matrix4f dot = new Matrix4f(m).translate((float) Math.cos(a) * orbit, (float) Math.sin(a) * orbit, 0.01f);
			WorldRender.glowDot(dot, r * 0.05f, ColorUtil.withAlpha(i % 2 == 0 ? blue : purple, 0.9f * appear));
		}
	}

	private static void drawShockwave(Vec3d center, Vec3d cam, Quaternionf rotation, float w) {
		int blue = 0xFF388CFF, purple = 0xFFB050F5;
		float alpha = 1f - w;
		float r = 0.15f + 2.4f * easeOut(w);
		int a = ColorUtil.withAlpha(blue, alpha), b = ColorUtil.withAlpha(purple, alpha);
		WorldRender.ring(WorldRender.billboard(center, cam, rotation), r, 0.07f * alpha + 0.01f, a, b, 0.2f);
		WorldRender.ring(WorldRender.flat(center, cam), r * 0.8f, 0.05f * alpha + 0.01f, b, a, 0.15f);
		float flash = 1f - Math.min(1f, w * 3f);
		if (flash > 0) WorldRender.glowDot(WorldRender.billboard(center, cam, rotation), 0.12f + 0.2f * w, ColorUtil.withAlpha(0xFFFFFFFF, flash));
	}

	private static float easeOut(float t) {
		return 1f - (1f - t) * (1f - t) * (1f - t);
	}

	private static float easeIn(float t) {
		return t * t * t;
	}

	private void renderSouls(WorldRenderContext context) {
		Vec3d cam = context.camera().getPos();
		long now = System.currentTimeMillis();
		int accent = Theme.accent(), light = Theme.accentLight();
		Iterator<Wave> it = souls.iterator();
		while (it.hasNext()) {
			Wave soul = it.next();
			float t = (now - soul.start) / SOUL_MILLIS;
			if (t >= 1) {
				it.remove();
				continue;
			}
			float fade = t < 0.65f ? 1f : 1f - (t - 0.65f) / 0.35f;
			float x = (float) (soul.pos.x - cam.x), y = (float) (soul.pos.y - cam.y), z = (float) (soul.pos.z - cam.z);

			float yaw = (float) Math.atan2(x, z);
			float width = 0.8f * (1f - t * 0.6f), height = 3f + t * 7f;
			Matrix4f beam = new Matrix4f().translate(x, y, z).rotateY(yaw);
			int core = ColorUtil.withAlpha(light, 0.6f * fade), edge = ColorUtil.withAlpha(accent, 0f);
			WorldRender.quadsAdditive(q -> {
				q.vertex(beam, -width, 0, 0, edge);
				q.vertex(beam, 0, 0, 0, core);
				q.vertex(beam, 0, height, 0, edge);
				q.vertex(beam, -width * 0.3f, height, 0, edge);
				q.vertex(beam, 0, 0, 0, core);
				q.vertex(beam, width, 0, 0, edge);
				q.vertex(beam, width * 0.3f, height, 0, edge);
				q.vertex(beam, 0, height, 0, edge);
			});
			WorldRender.ring(WorldRender.flat(soul.pos.add(0, 0.05, 0), cam), 0.35f + t * 1.4f, 0.05f,
				ColorUtil.withAlpha(accent, fade), ColorUtil.withAlpha(light, fade), 0.14f);
			for (int i = 0; i < SOUL_SPARKS; i++) {
				float local = (t * 1.5f - i * 0.03f);
				if (local <= 0 || local >= 1) continue;
				double angle = i * 2.4 + local * 9;
				float r = 0.62f * (1f - local * 0.7f);
				Vec3d at = soul.pos.add(Math.cos(angle) * r, 0.2 + local * (2.4 + i * 0.12), Math.sin(angle) * r);
				WorldRender.glowDot(WorldRender.billboard(at, cam, context.camera().getRotation()), 0.055f * (1f - local * 0.6f),
					ColorUtil.withAlpha(i % 2 == 0 ? light : accent, (1f - local) * fade));
			}
		}
	}

	private record Wave(Vec3d pos, long start) {
	}

	private static final class Hole {
		final EntityRenderState state;
		@SuppressWarnings("rawtypes")
		final EntityRenderer renderer;
		final int entityId;
		final Vec3d pos;
		final float height;
		final int light;
		final long start;
		boolean collapsed;

		@SuppressWarnings("rawtypes")
		Hole(EntityRenderState state, EntityRenderer renderer, int entityId, Vec3d pos, float height, int light, long start) {
			this.state = state;
			this.renderer = renderer;
			this.entityId = entityId;
			this.pos = pos;
			this.height = height;
			this.light = light;
			this.start = start;
		}
	}

	private final List<Blossom> blossoms = new ArrayList<>();

	private static final class Blossom {
		final Object world = mc.world;
		final Entity body;
		final com.zerovisual.killfx.CapturedBody model;
		final float radius;
		final Vec3d pos;
		final float height;
		final long start = System.nanoTime();

		Blossom(LivingEntity body, Vec3d pos, float height) {
			this.body = body;
			model = com.zerovisual.killfx.CapturedBody.of(body);
			radius = Math.max(0.24f, body.getWidth() * 0.62f);
			this.pos = pos;
			this.height = Math.max(0.4f, height);
		}

		float front(float seconds) {
			float t = Math.max(0, Math.min(1, (seconds - 0.78f) / 1.45f));
			return (height + 0.16f) * (1 - t * t * (3 - 2 * t));
		}

		int emitted;
		final List<net.minecraft.client.particle.Particle> petals = new ArrayList<>();

		void rain(float seconds) {
			if (seconds < 0.25f || seconds > 2.24f) return;
			for (int i = 0; i < 14; i++) {
				int n = emitted++;
				double angle = n * 2.399963 + seconds;
				double r = radius * (0.25 + (n * 37 % 97) / 97.0);
				boolean contact = seconds > 0.78f && i < 8;
				double y = contact ? front(seconds) + 0.10 : height + 0.85 + (n % 7) * 0.095;
				double x = Math.cos(angle), z = Math.sin(angle);
				net.minecraft.client.particle.Particle petal = mc.particleManager.addParticle(net.minecraft.particle.ParticleTypes.CHERRY_LEAVES,
					pos.x + x * r, pos.y + y, pos.z + z * r, 0, 0, 0);
				if (petal != null) {
					double drift = contact ? 0.034 : -0.009;
					petal.setVelocity(x * drift, contact ? -0.027 : -0.097 - (n % 5) * 0.006, z * drift);
					petals.add(petal);
				}
			}
		}

		void clear() {
			for (net.minecraft.client.particle.Particle petal : petals) petal.markDead();
			petals.clear();
		}
	}

	private void renderSakura(WorldRenderContext context) {
		Vec3d cam = context.camera().getPos();
		long now = System.nanoTime();
		for (Blossom b : blossoms) {
			if (b.world != mc.world) continue;
			float seconds = (now - b.start) * 1e-9f;
			float cut = b.front(seconds);
			if (cut <= 0) continue;
			double x = b.pos.x - cam.x, y = b.pos.y - cam.y, z = b.pos.z - cam.z;
			MatrixStack pose = new MatrixStack();
			pose.push();
			try {
				pose.translate(x, y, z);
				b.model.petals(pose, mc.getBufferBuilders().getEntityVertexConsumers(), (float)y + cut);
			} finally {
				pose.pop();
			}
		}
	}

	private final List<Storm> storms = new ArrayList<>();

	private static final class Storm {
		final Object world = mc.world;
		final Entity body;
		final com.zerovisual.killfx.CapturedBody model, skeleton;
		final Vec3d pos;
		final float height;
		final long start = System.nanoTime();

		Storm(LivingEntity body, Vec3d pos, float height) {
			this.body = body;
			model = com.zerovisual.killfx.CapturedBody.of(body);
			net.minecraft.entity.mob.SkeletonEntity dummy = new net.minecraft.entity.mob.SkeletonEntity(net.minecraft.entity.EntityType.SKELETON, mc.world);
			dummy.setPosition(pos.x, pos.y, pos.z);
			dummy.prevBodyYaw = dummy.bodyYaw = body.bodyYaw;
			dummy.prevHeadYaw = dummy.headYaw = body.headYaw;
			skeleton = com.zerovisual.killfx.CapturedBody.of(dummy);
			this.pos = pos;
			this.height = Math.max(1.8f, height);
		}

		boolean sounded;
	}

	private void renderLightning(WorldRenderContext context) {
		Vec3d cam = context.camera().getPos();
		long now = System.nanoTime();
		for (Storm b : storms) {
			if (b.world != mc.world) continue;
			float seconds = (now - b.start) * 1e-9f;
			float cut = LightningStrike.cut(seconds, b.height + 0.12f);
			if (seconds >= LightningStrike.END) continue;
			double x = b.pos.x - cam.x, y = b.pos.y - cam.y, z = b.pos.z - cam.z;
			WorldRender.begin();
			try {
				LightningStrike.draw((float)x, (float)y, (float)z, b.height + 0.12f, seconds, b.start);
			} finally {
				WorldRender.end();
			}
			if (cut <= 0) continue;
			boolean struck = seconds >= LightningStrike.SWAP && seconds < LightningStrike.RETURN;
			com.zerovisual.killfx.CapturedBody visible = struck ? b.skeleton : b.model;
			y += LightningStrike.lift(seconds);
			if (seconds < LightningStrike.RETURN) cut = 3;
			MatrixStack pose = new MatrixStack();
			pose.push();
			try {
				pose.translate(x, y, z);
				visible.poseStrike(LightningStrike.spread(seconds));
				try {
					visible.petals(pose, mc.getBufferBuilders().getEntityVertexConsumers(), (float)y + cut);
				} finally {
					visible.poseStrike(0);
				}
			} finally {
				pose.pop();
			}
		}
	}
}
