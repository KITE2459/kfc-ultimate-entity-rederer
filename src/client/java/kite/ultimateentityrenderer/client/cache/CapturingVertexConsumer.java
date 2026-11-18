package kite.ultimateentityrenderer.client.cache;

//? if >=1.21 {

import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * A {@link VertexConsumer} that records everything written to it instead of emitting geometry.
 * <p>
 * Capturing at the vertex level (rather than caching {@code BakedQuad} lists directly) is what keeps
 * this compatible with other rendering mods: whatever Fabric's Indigo renderer, or any mod that
 * mixes into the block model renderer, produces is exactly what we record and replay.
 */
public final class CapturingVertexConsumer implements VertexConsumer {
	/** Floats per vertex: x, y, z, u, v, nx, ny, nz. */
	public static final int FLOATS = 8;
	/** Ints per vertex: packed ARGB colour, packed overlay, packed light. */
	public static final int INTS = 3;

	private float[] floats = new float[FLOATS * 64];
	private int[] ints = new int[INTS * 64];
	private int vertexCount;
	private boolean overflowed;

	private final int maxVertices;

	public CapturingVertexConsumer(int maxVertices) {
		this.maxVertices = maxVertices;
	}

	@Override
	public VertexConsumer addVertex(float x, float y, float z) {
		if (vertexCount >= maxVertices) {
			overflowed = true;
			return this;
		}

		int fo = vertexCount * FLOATS;
		if (fo + FLOATS > floats.length) {
			floats = grow(floats);
			ints = grow(ints);
		}

		floats[fo] = x;
		floats[fo + 1] = y;
		floats[fo + 2] = z;
		vertexCount++;
		return this;
	}

	@Override
	public VertexConsumer setColor(int red, int green, int blue, int alpha) {
		return setColor((alpha & 0xFF) << 24 | (red & 0xFF) << 16 | (green & 0xFF) << 8 | (blue & 0xFF));
	}

	@Override
	public VertexConsumer setColor(int argb) {
		if (vertexCount == 0) return this;
		ints[(vertexCount - 1) * INTS] = argb;
		return this;
	}

	@Override
	public VertexConsumer setUv(float u, float v) {
		if (vertexCount == 0) return this;
		int fo = (vertexCount - 1) * FLOATS;
		floats[fo + 3] = u;
		floats[fo + 4] = v;
		return this;
	}

	@Override
	public VertexConsumer setUv1(int u, int v) {
		if (vertexCount == 0) return this;
		ints[(vertexCount - 1) * INTS + 1] = (u & 0xFFFF) | (v & 0xFFFF) << 16;
		return this;
	}

	@Override
	public VertexConsumer setUv2(int u, int v) {
		if (vertexCount == 0) return this;
		ints[(vertexCount - 1) * INTS + 2] = (u & 0xFFFF) | (v & 0xFFFF) << 16;
		return this;
	}

	@Override
	public VertexConsumer setNormal(float x, float y, float z) {
		if (vertexCount == 0) return this;
		int fo = (vertexCount - 1) * FLOATS;
		floats[fo + 5] = x;
		floats[fo + 6] = y;
		floats[fo + 7] = z;
		return this;
	}

	//? if >=26.3 {
	@Override
	public VertexConsumer setUv3(float u, float v) {
		return this;
	}
	//?}

	//? if >=1.21.11 {
	@Override
	public VertexConsumer setLineWidth(float width) {
		return this;
	}
	//?}

	public boolean overflowed() {
		return overflowed;
	}

	public int vertexCount() {
		return vertexCount;
	}

	float[] floatData() {
		return java.util.Arrays.copyOf(floats, vertexCount * FLOATS);
	}

	int[] intData() {
		return java.util.Arrays.copyOf(ints, vertexCount * INTS);
	}

	private static float[] grow(float[] array) {
		return java.util.Arrays.copyOf(array, array.length * 2);
	}

	private static int[] grow(int[] array) {
		return java.util.Arrays.copyOf(array, array.length * 2);
	}
}
//?}
