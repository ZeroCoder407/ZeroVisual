package com.zerovisual.util;

import com.zerovisual.mixins165.ModelPartAccessor;
import it.unimi.dsi.fastutil.objects.ObjectList;
import net.minecraft.client.model.ModelPart;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3f;

import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/** Splits 1.16.5 ModelPart cuboids while retaining their original skin UVs. */
public final class ModelPartSlicer16 {
	private static final Class<?> QUAD;
	private static final Class<?> VERTEX;
	private static final Field SIDES;
	private static final Field VERTICES;
	private static final Field DIRECTION;
	private static final Field POSITION;
	private static final Field U;
	private static final Field V;
	private static final Constructor<?> QUAD_CTOR;
	private static final Constructor<?> VERTEX_CTOR;

	static {
		try {
			SIDES = arrayField(ModelPart.Cuboid.class);
			QUAD = SIDES.getType().getComponentType();
			VERTICES = arrayField(QUAD);
			VERTEX = VERTICES.getType().getComponentType();
			DIRECTION = fieldOfType(QUAD, Vec3f.class, 0);
			POSITION = fieldOfType(VERTEX, Vec3f.class, 0);
			U = fieldOfType(VERTEX, float.class, 0);
			V = fieldOfType(VERTEX, float.class, 1);
			QUAD_CTOR = QUAD.getDeclaredConstructor(VERTICES.getType(), float.class, float.class,
				float.class, float.class, float.class, float.class, boolean.class, Direction.class);
			VERTEX_CTOR = VERTEX.getDeclaredConstructor(Vec3f.class, float.class, float.class);
			QUAD_CTOR.setAccessible(true);
			VERTEX_CTOR.setAccessible(true);
		} catch (ReflectiveOperationException exception) {
			throw new ExceptionInInitializerError(exception);
		}
	}

	private ModelPartSlicer16() {
	}

	private static Field arrayField(Class<?> owner) {
		for (Field field : owner.getDeclaredFields()) {
			if (field.getType().isArray()) {
				field.setAccessible(true);
				return field;
			}
		}
		throw new IllegalStateException("No array field in " + owner);
	}

	private static Field fieldOfType(Class<?> owner, Class<?> type, int ordinal) {
		for (Field field : owner.getDeclaredFields()) {
			if (field.getType() == type && ordinal-- == 0) {
				field.setAccessible(true);
				return field;
			}
		}
		throw new IllegalStateException("Missing field in " + owner);
	}

	public static Joint split(ModelPart source, float cut) {
		ObjectList<ModelPart.Cuboid> cuboids = ((ModelPartAccessor) source).zerovisual$getCuboids();
		if (cuboids.isEmpty()) return null;
		ModelPart lower = new ModelPart(64, 64, 0, 0);
		lower.setPivot(0, cut, 0);
		ModelPart band = new ModelPart(64, 64, 0, 0);
		band.visible = false;
		List<ModelPart.Cuboid> upperCubes = new ArrayList<>();
		List<ModelPart.Cuboid> lowerCubes = new ArrayList<>();
		List<Object> bandFaces = new ArrayList<>();
		List<Band> bands = new ArrayList<>();
		try {
			for (ModelPart.Cuboid cube : cuboids) {
				List<Object> upperFaces = new ArrayList<>(), lowerFaces = new ArrayList<>();
				Object[] faces = (Object[]) SIDES.get(cube);
				for (Object face : faces) {
					Point[] points = points(face);
					Point[] top = clip(points, cut, true);
					Point[] bottom = clip(points, cut, false);
					if (top.length == 4) upperFaces.add(quad(face, top, 0));
					if (bottom.length == 4) lowerFaces.add(quad(face, bottom, -cut));
					if (top.length == 4 && bottom.length == 4) {
						Point[] edge = cutEdge(points, cut);
						if (edge.length == 2) {
							Object bridge = quad(face, new Point[]{edge[0], edge[1], edge[1], edge[0]}, 0);
							bandFaces.add(bridge);
							bands.add(new Band(edge[0], edge[1], (Object[]) VERTICES.get(bridge)));
						}
					}
				}
				if (!upperFaces.isEmpty()) upperCubes.add(cube(upperFaces));
				if (!lowerFaces.isEmpty()) lowerCubes.add(cube(lowerFaces));
			}
		} catch (ReflectiveOperationException exception) {
			throw new IllegalStateException("Could not split 1.16.5 player model", exception);
		}
		if (lowerCubes.isEmpty()) return null;
		try {
			if (!bandFaces.isEmpty()) ((ModelPartAccessor) band).zerovisual$getCuboids().add(cube(bandFaces));
		} catch (ReflectiveOperationException exception) {
			throw new IllegalStateException("Could not build 1.16.5 elbow joint", exception);
		}
		cuboids.clear();
		cuboids.addAll(upperCubes);
		((ModelPartAccessor) lower).zerovisual$getCuboids().addAll(lowerCubes);
		source.addChild(lower);
		source.addChild(band);
		return new Joint(lower, band, bands, cut);
	}

	private static Point[] cutEdge(Point[] points, float cut) {
		List<Point> edge = new ArrayList<>(2);
		for (int i = 0; i < points.length; i++) {
			Point a = points[i], b = points[(i + 1) % points.length];
			if ((a.y < cut && b.y > cut) || (a.y > cut && b.y < cut)) {
				float t = (cut - a.y) / (b.y - a.y);
				edge.add(new Point(lerp(a.x, b.x, t), cut, lerp(a.z, b.z, t),
					lerp(a.u, b.u, t), lerp(a.v, b.v, t)));
			}
		}
		return edge.toArray(new Point[0]);
	}

	private static Point[] points(Object face) throws ReflectiveOperationException {
		Object[] vertices = (Object[]) VERTICES.get(face);
		Point[] out = new Point[vertices.length];
		for (int i = 0; i < vertices.length; i++) {
			Vec3f pos = (Vec3f) POSITION.get(vertices[i]);
			out[i] = new Point(pos.getX(), pos.getY(), pos.getZ(), U.getFloat(vertices[i]), V.getFloat(vertices[i]));
		}
		return out;
	}

	private static Point[] clip(Point[] in, float cut, boolean upper) {
		List<Point> out = new ArrayList<>(4);
		for (int i = 0; i < in.length; i++) {
			Point a = in[i], b = in[(i + 1) % in.length];
			boolean aIn = upper ? a.y <= cut : a.y >= cut;
			boolean bIn = upper ? b.y <= cut : b.y >= cut;
			if (aIn) out.add(a);
			if (aIn != bIn) {
				float t = (cut - a.y) / (b.y - a.y);
				out.add(new Point(lerp(a.x, b.x, t), cut, lerp(a.z, b.z, t),
					lerp(a.u, b.u, t), lerp(a.v, b.v, t)));
			}
		}
		return out.toArray(new Point[0]);
	}

	private static float lerp(float a, float b, float t) {
		return a + (b - a) * t;
	}

	private static Object quad(Object original, Point[] points, float shiftY) throws ReflectiveOperationException {
		Object vertices = Array.newInstance(VERTEX, 4);
		for (int i = 0; i < 4; i++) {
			Point point = points[i];
			Array.set(vertices, i, VERTEX_CTOR.newInstance(new Vec3f(point.x, point.y + shiftY, point.z), point.u, point.v));
		}
		// The constructor initializes its UVs; replace its vertices with the clipped, already normalized ones.
		Object blank = Array.newInstance(VERTEX, 4);
		for (int i = 0; i < 4; i++) Array.set(blank, i, VERTEX_CTOR.newInstance(new Vec3f(), 0f, 0f));
		Object copy = QUAD_CTOR.newInstance(blank, 0f, 0f, 1f, 1f, 1f, 1f, false, Direction.NORTH);
		VERTICES.set(copy, vertices);
		DIRECTION.set(copy, DIRECTION.get(original));
		return copy;
	}

	private static ModelPart.Cuboid cube(List<Object> faces) throws ReflectiveOperationException {
		ModelPart.Cuboid cube = new ModelPart.Cuboid(0, 0, 0, 0, 0, 1, 1, 1, 0, 0, 0, false, 64, 64);
		Object array = Array.newInstance(QUAD, faces.size());
		for (int i = 0; i < faces.size(); i++) Array.set(array, i, faces.get(i));
		SIDES.set(cube, array);
		return cube;
	}

	private record Point(float x, float y, float z, float u, float v) {
	}

	private record Band(Point a, Point b, Object[] vertices) {
	}

	public static final class Joint {
		private final ModelPart lower, band;
		private final List<Band> faces;
		private final float cut;

		private Joint(ModelPart lower, ModelPart band, List<Band> faces, float cut) {
			this.lower = lower;
			this.band = band;
			this.faces = faces;
			this.cut = cut;
		}

		public void bend(float angle) {
			lower.pitch = angle;
			band.visible = Math.abs(angle) > 0.01f;
			if (!band.visible) return;
			float sin = (float) Math.sin(angle), cos = (float) Math.cos(angle);
			try {
				for (Band face : faces) {
					move(face.vertices[2], face.b, sin, cos);
					move(face.vertices[3], face.a, sin, cos);
				}
			} catch (IllegalAccessException exception) {
				throw new IllegalStateException("Could not pose 1.16.5 elbow joint", exception);
			}
		}

		private void move(Object vertex, Point point, float sin, float cos) throws IllegalAccessException {
			((Vec3f) POSITION.get(vertex)).set(point.x, cut - point.z * sin, point.z * cos);
		}
	}
}
