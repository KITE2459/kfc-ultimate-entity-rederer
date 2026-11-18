package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21 {

import java.util.Arrays;

/**
 * The order the instanced draws are issued in, as plain arithmetic so it allocates nothing per frame
 * and can be checked without a renderer.
 *
 * <p>Opaque draws come first, grouped by pipeline and then by texture; blended draws follow and then the
 * ones that ignore depth, both in submission order (which is what places them). Pipelines and textures
 * are numbered by first appearance, so the order is the same from frame to frame. All of that is one
 * sort of one {@code long} per draw: phase, pipeline number, texture number and submission index, most
 * significant first. The index in the low bits makes the sort stable.
 */
public final class DrawOrder {
	private DrawOrder() {
	}

	public static final int PHASE_OPAQUE = 0;
	public static final int PHASE_BLENDED = 1;
	/** See-through text: no depth test, so draw order is the only thing that places it. */
	public static final int PHASE_NO_DEPTH_TEST = 2;

	private static final int BITS = 20;
	private static final long MASK = (1L << BITS) - 1;
	/** Draws, pipelines and textures are each numbered below this. */
	public static final int LIMIT = 1 << BITS;

	/** Numbers objects by identity in order of first appearance. */
	public static final class Ids {
		private Object[] seen = new Object[16];
		private int size;

		public void clear() {
			Arrays.fill(seen, 0, size, null);
			size = 0;
		}

		public int idOf(Object object) {
			for (int i = 0; i < size; i++) {
				if (seen[i] == object) return i;
			}
			if (size == seen.length) seen = Arrays.copyOf(seen, size * 2);
			seen[size] = object;
			return size++;
		}
	}

	/** Only an opaque draw is grouped; the others sort by submission index alone. */
	public static long key(int phase, int pipelineId, int textureId, int index) {
		if (phase != PHASE_OPAQUE) {
			pipelineId = 0;
			textureId = 0;
		}
		return ((long) phase << (3 * BITS)) | ((long) pipelineId << (2 * BITS)) | ((long) textureId << BITS) | index;
	}

	public static int indexOf(long key) {
		return (int) (key & MASK);
	}

	public static void sort(long[] keys, int count) {
		Arrays.sort(keys, 0, count);
	}
}
//?}
