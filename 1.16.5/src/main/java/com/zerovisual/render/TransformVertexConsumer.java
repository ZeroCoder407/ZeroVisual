package com.zerovisual.render;

import net.minecraft.client.render.VertexConsumer;

/** Transforms text vertices into a world plane before submitting them. */
public final class TransformVertexConsumer implements VertexConsumer {
	private final VertexConsumer delegate;
	private final org.joml.Matrix4f matrix;
	public TransformVertexConsumer(VertexConsumer delegate, org.joml.Matrix4f matrix) {
		this.delegate = delegate;
		this.matrix = matrix;
	}

	@Override
	public VertexConsumer vertex(double x, double y, double z) {
		org.joml.Vector3f p = matrix.transformPosition((float)x, (float)y, (float)z, new org.joml.Vector3f());
		delegate.vertex(p.x, p.y, p.z);
		return this;
	}

	@Override
	public VertexConsumer color(int r, int g, int b, int a) {
		delegate.color(r, g, b, a);
		return this;
	}

	@Override
	public VertexConsumer texture(float u, float v) {
		delegate.texture(u, v);
		return this;
	}

	@Override
	public VertexConsumer overlay(int u, int v) {
		delegate.overlay(u, v);
		return this;
	}

	@Override
	public VertexConsumer light(int u, int v) {
		delegate.light(u, v);
		return this;
	}

	@Override
	public VertexConsumer normal(float x, float y, float z) {
		delegate.normal(x, y, z);
		return this;
	}

	@Override
	public void next() {
		delegate.next();
	}
}
