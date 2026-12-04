package com.zerovisual.render;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Quaternion;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/** What the world effects need from a 1.16.5 frame, with the method names of the newer versions. */
public final class WorldContext {
	private final WorldRenderContext raw;
	private final Camera camera;
	private final float delta;

	private WorldContext(WorldRenderContext raw) {
		this.raw = raw;
		this.camera = raw.camera();
		this.delta = raw.tickDelta();
	}

	public static WorldContext of(WorldRenderContext raw) {
		return new WorldContext(raw);
	}

	public CameraView camera() {
		return new CameraView(camera);
	}

	public Tick tickCounter() {
		return new Tick(delta);
	}

	public WorldRenderContext raw() {
		return raw;
	}

	public static final class Tick {
		private final float delta;

		private Tick(float delta) {
			this.delta = delta;
		}

		public float getTickDelta(boolean ignoreWorldTime) {
			return delta;
		}
	}

	public static final class CameraView {
		private final Camera camera;

		private CameraView(Camera camera) {
			this.camera = camera;
		}

		public Vec3d getPos() {
			return camera.getPos();
		}

		public boolean isThirdPerson() {
			return camera.isThirdPerson();
		}

		public Quaternionf getRotation() {
			Quaternion q = camera.getRotation();
			return new Quaternionf(q.getX(), q.getY(), q.getZ(), q.getW());
		}

		public Quaternion getRotationMc() {
			return camera.getRotation();
		}
	}
}
