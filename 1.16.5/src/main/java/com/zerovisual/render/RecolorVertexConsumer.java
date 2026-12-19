package com.zerovisual.render;

import net.minecraft.client.render.VertexConsumer;

public final class RecolorVertexConsumer implements VertexConsumer {
	private final VertexConsumer delegate;
	private final int red;
	private final int green;
	private final int blue;

	public RecolorVertexConsumer(VertexConsumer delegate, int color) {
		this.delegate = delegate;
		this.red = (color >> 16) & 0xFF;
		this.green = (color >> 8) & 0xFF;
		this.blue = color & 0xFF;
	}

	@Override
	public VertexConsumer vertex(double x, double y, double z) {
		delegate.vertex(x, y, z);
		return this;
	}

	@Override
	public VertexConsumer color(int r, int g, int b, int a) {
		delegate.color(red, green, blue, a);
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
