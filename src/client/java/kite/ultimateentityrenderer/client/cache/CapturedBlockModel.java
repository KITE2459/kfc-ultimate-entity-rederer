package kite.ultimateentityrenderer.client.cache;

//? if >=1.21 {

//? if >=1.21.11 {
import net.minecraft.client.renderer.rendertype.RenderType;
//?} else {
/*import net.minecraft.client.renderer.RenderType;
*///?}

/**
 * What one display's vanilla render submitted, recorded layer by layer: the vertices of each render
 * layer in submission order. It is only a carrier - {@code DisplayMesh} turns it into GPU data.
 */
public final class CapturedBlockModel {
	/**
	 * Light value used while capturing. A vertex that still carries it gets the instance's real
	 * light at draw time; anything else (an emissive material that forced its own value) is kept
	 * exactly as captured.
	 */
	public static final int CAPTURE_LIGHT = 0;

	private final RenderType[] layers;
	private final boolean[] backgrounds;
	private final float[][] floats;
	private final int[][] ints;
	private final int[] counts;

	CapturedBlockModel(RenderType[] layers, boolean[] backgrounds, float[][] floats, int[][] ints, int[] counts) {
		this.layers = layers;
		this.backgrounds = backgrounds;
		this.floats = floats;
		this.ints = ints;
		this.counts = counts;
	}

	public int layerCount() {
		return layers.length;
	}

	public RenderType layer(int index) {
		return layers[index];
	}

	/** True for the text background quad, which is tinted separately from the rest of its layer. */
	public boolean isBackground(int index) {
		return backgrounds[index];
	}

	/** {@link CapturingVertexConsumer#FLOATS} floats per vertex: x, y, z, u, v, nx, ny, nz. */
	public float[] floatData(int index) {
		return floats[index];
	}

	/** {@link CapturingVertexConsumer#INTS} ints per vertex: packed ARGB, overlay, light. */
	public int[] intData(int index) {
		return ints[index];
	}

	public int vertexCount(int index) {
		return counts[index];
	}
}
//?}
