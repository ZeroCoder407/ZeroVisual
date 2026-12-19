package com.zerovisual.killfx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import com.mojang.blaze3d.vertex.PoseStack;

public final class CapturedBody {
	public final EntityRenderState state;
	public float strikeSpread;
	@SuppressWarnings("rawtypes")
	public final EntityRenderer renderer;
	public final int entityId;
	public final Vec3 pos;
	public final float height;
	public final int light;

	@SuppressWarnings("rawtypes")
	private CapturedBody(EntityRenderState state, EntityRenderer renderer, int entityId, Vec3 pos, float height, int light) {
		this.state = state;
		this.renderer = renderer;
		this.entityId = entityId;
		this.pos = pos;
		this.height = height;
		this.light = light;
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	public static CapturedBody of(LivingEntity entity) {
		Minecraft mc = Minecraft.getInstance();
		EntityRenderer renderer = mc.getEntityRenderDispatcher().getRenderer(entity);
		EntityRenderState state = renderer.createRenderState();
		renderer.extractRenderState(entity, state, 1f);
		state.nameTag = null;
		state.displayFireAnimation = false;
		if (state instanceof LivingEntityRenderState living) {
			living.deathTime = 0;
			living.hasRedOverlay = false;
			living.walkAnimationSpeed = 0;
		}
		int light = mc.getEntityRenderDispatcher().getPackedLightCoords(entity, 1f);
		return new CapturedBody(state, renderer, entity.getId(), entity.position(), entity.getBbHeight(), light);
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	public void submit(PoseStack matrices, SubmitNodeCollector collector, CameraRenderState cameraState) {
		Vec3 offset = renderer.getRenderOffset(state);
		matrices.translate(offset.x, offset.y, offset.z);
		if (state instanceof EntityRenderState es) es.lightCoords = light;
		renderer.submit(state, matrices, collector, cameraState);
	}

	@SuppressWarnings({"rawtypes", "unchecked"})
	public void petals(PoseStack pose, SubmitNodeCollector target, CameraRenderState camera, float cut) {
		SubmitNodeCollector clipped = (SubmitNodeCollector) java.lang.reflect.Proxy.newProxyInstance(
			SubmitNodeCollector.class.getClassLoader(), new Class<?>[]{SubmitNodeCollector.class},
			(proxy, method, args) -> {
				if (method.isDefault()) return java.lang.reflect.InvocationHandler.invokeDefault(proxy, method, args);
				if (method.getReturnType() == net.minecraft.client.renderer.OrderedSubmitNodeCollector.class) return proxy;
				if (args != null && args.length >= 7 && args[0] instanceof net.minecraft.client.model.Model model
						&& args[2] instanceof PoseStack stack && args[3] instanceof net.minecraft.client.renderer.rendertype.RenderType layer) {
					int packed = (int)args[4], overlay = (int)args[5], tint = (int)args[6];
					Object snapshot = args[1];
					float spread = strikeSpread;
					target.submitCustomGeometry(stack, layer, (transform, out) -> {
						PoseStack local = new PoseStack();
						local.last().set(transform);
						model.setupAnim(snapshot);
						if (spread > 0 && model instanceof net.minecraft.client.model.HumanoidModel<?> humanoid) {
							humanoid.rightArm.xRot = humanoid.leftArm.xRot = 0;
							humanoid.rightArm.yRot = humanoid.leftArm.yRot = 0;
							humanoid.rightArm.zRot = 1.97f * spread;
							humanoid.leftArm.zRot = -1.97f * spread;
							humanoid.rightLeg.zRot = 0.72f * spread;
							humanoid.leftLeg.zRot = -0.72f * spread;
						}
						model.renderToBuffer(local, new PetalClip(out, 0, 1, 0, cut), packed, overlay, tint);
					});
				}
				return null;
			});
		submit(pose, clipped, camera);
	}
}
