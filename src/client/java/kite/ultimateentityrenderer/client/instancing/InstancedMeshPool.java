package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21 {

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Hands out one {@link InstancedMesh} per distinct piece of geometry, however many displays want it.
 *
 * <p>Keyed on the vertex bytes themselves rather than a hash of them: a collision would silently
 * merge two different models, which looks like corrupted data rather than a bug.
 */
public final class InstancedMeshPool {
	private final Map<Key, InstancedMesh> meshes = new HashMap<>();
	private int reused;

	/**
	 * @param vertices interleaved vertex data, consumed but not retained
	 * @param stateKey everything about the draw that has to match for two meshes to be one; see
	 *                 {@link RenderLayerInfo#poolStateKey}
	 */
	public InstancedMesh get(ByteBuffer vertices, int quadCount, int stateKey) {
		byte[] content = new byte[vertices.remaining()];
		vertices.duplicate().get(content);

		Key key = new Key(content, quadCount, stateKey);
		InstancedMesh existing = meshes.get(key);
		if (existing != null) {
			reused++;
			return existing;
		}

		InstancedMesh mesh = InstancedMesh.upload(vertices, quadCount);
		mesh.centreX = centre(content, 0);
		mesh.centreY = centre(content, 4);
		mesh.centreZ = centre(content, 8);
		//? if >=26.1 {
		mesh.vertices = java.nio.ByteBuffer.wrap(content).order(java.nio.ByteOrder.nativeOrder());
		//?}
		meshes.put(key, mesh);
		return mesh;
	}


	/** Middle of the vertices' bounds along one axis (the position is the first 12 bytes of a vertex). */
	private static float centre(byte[] content, int offset) {
		java.nio.ByteBuffer view = java.nio.ByteBuffer.wrap(content).order(java.nio.ByteOrder.nativeOrder());
		float min = Float.POSITIVE_INFINITY;
		float max = Float.NEGATIVE_INFINITY;
		for (int at = offset; at + 4 <= content.length; at += DisplayVertexFormat.VERTEX_STRIDE) {
			float v = view.getFloat(at);
			if (v < min) min = v;
			if (v > max) max = v;
		}
		return min <= max ? (min + max) * 0.5F : 0.0F;
	}

	private record Key(byte[] content, int quadCount, int stateKey) {
		@Override
		public boolean equals(Object other) {
			return other instanceof Key key
					&& quadCount == key.quadCount
					&& stateKey == key.stateKey
					&& Arrays.equals(content, key.content);
		}

		@Override
		public int hashCode() {
			return Arrays.hashCode(content) * 31 + quadCount * 31 + stateKey;
		}
	}

	public int size() {
		return meshes.size();
	}

	/** How many times a mesh was handed out again instead of uploaded. The batching win, counted. */
	public int reused() {
		return reused;
	}

	/** The only place meshes are closed: several displays can hold the same one. */
	public void clear() {
		for (InstancedMesh mesh : meshes.values()) mesh.close();
		meshes.clear();
		reused = 0;
	}
}
//?}
