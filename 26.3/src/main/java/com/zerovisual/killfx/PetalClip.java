package com.zerovisual.killfx;

import com.mojang.blaze3d.vertex.VertexConsumer;

final class PetalClip implements VertexConsumer {
	private final VertexConsumer out;
	private final float a, b, c, d;
	private final Point[] face = {new Point(), new Point(), new Point(), new Point()};
	private final Point[] polygon = new Point[6];
	private final Point[] edges = {new Point(), new Point(), new Point(), new Point()};
	private int count;
	private int color = -1, overlayU, overlayV, lightU, lightV;
	private float nx, ny, nz;

	PetalClip(VertexConsumer out, float a, float b, float c, float d) {
		this.out = out;
		this.a = a;
		this.b = b;
		this.c = c;
		this.d = d;
	}

	private static final class Point {
		float x, y, z, u, v, distance;

		void intersect(Point p, Point q) {
			float t = p.distance / (p.distance - q.distance);
			x = p.x + (q.x - p.x) * t;
			y = p.y + (q.y - p.y) * t;
			z = p.z + (q.z - p.z) * t;
			u = p.u + (q.u - p.u) * t;
			v = p.v + (q.v - p.v) * t;
		}
	}

	private void finish() {
		if (++count != 4) return;
		count = 0;
		int n = 0, edge = 0;
		Point prev = face[3];
		for (Point p : face) {
			if ((prev.distance > 0) != (p.distance > 0)) {
				Point hit = edges[edge++];
				hit.intersect(prev, p);
				polygon[n++] = hit;
			}
			if (p.distance <= 0) polygon[n++] = p;
			prev = p;
		}
		if (n < 3) return;
		emit(polygon[0]); emit(polygon[1]); emit(polygon[2]); emit(polygon[n == 3 ? 2 : 3]);
		if (n == 5) {
			emit(polygon[0]); emit(polygon[3]); emit(polygon[4]); emit(polygon[4]);
		}
	}

	private void emit(Point p) {
		out.addVertex(p.x, p.y, p.z).setColor(color >> 16 & 255, color >> 8 & 255, color & 255, color >>> 24)
			.setUv(p.u, p.v).setUv1(overlayU, overlayV).setUv2(lightU, lightV).setNormal(nx, ny, nz);
	}

	public VertexConsumer addVertex(float x, float y, float z) {
		Point p = face[count];
		p.x = (float)x; p.y = (float)y; p.z = (float)z;
		p.distance = a * p.x + b * p.y + c * p.z - d;
		return this;
	}

	public VertexConsumer setColor(int r, int g, int blue, int alpha) {
		color = alpha << 24 | r << 16 | g << 8 | blue;
		return this;
	}
	public VertexConsumer setColor(int argb) { color = argb; return this; }
	public VertexConsumer setUv(float u, float v) { face[count].u = u; face[count].v = v; return this; }
	public VertexConsumer setUv1(int u, int v) { overlayU = u; overlayV = v; return this; }
	public VertexConsumer setUv2(int u, int v) { lightU = u; lightV = v; return this; }
	public VertexConsumer setNormal(float x, float y, float z) {
		nx = x; ny = y; nz = z;
		finish();
		return this;
	}
	public VertexConsumer setUv3(float u, float v) { return this; }
	public VertexConsumer setLineWidth(float width) { return this; }
}
