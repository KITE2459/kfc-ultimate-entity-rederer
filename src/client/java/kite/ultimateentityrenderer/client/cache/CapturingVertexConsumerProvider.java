package kite.ultimateentityrenderer.client.cache;

//? if >=1.21 {

//? if >=1.21.11 {
import net.minecraft.client.renderer.rendertype.RenderType;
//?} else {
/*import net.minecraft.client.renderer.RenderType;
*///?}
import com.mojang.blaze3d.vertex.VertexConsumer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Hands out {@link CapturingVertexConsumer}s, one per render layer, preserving submission order,
 * then bakes the recording into a {@link CapturedBlockModel}.
 *
 * <p>Degenerate (zero-area) quads are dropped at bake time: they can never produce a pixel.
 */
public final class CapturingVertexConsumerProvider implements LayerBuffers {
	private record Slot(RenderType layer, boolean background) {
	}

	private final Map<Slot, CapturingVertexConsumer> buffers = new LinkedHashMap<>(4);
	private final int maxVertices;

	private boolean filterByLight;
	private int lightMarker;

	@Override
	public void keepOnlyLight(int marker) {
		filterByLight = true;
		lightMarker = marker;
	}

	public CapturingVertexConsumerProvider(int maxVertices) {
		this.maxVertices = maxVertices;
	}

	@Override
	public VertexConsumer getBuffer(RenderType layer) {
		return buffers.computeIfAbsent(new Slot(layer, false), ignored -> new CapturingVertexConsumer(maxVertices));
	}

	@Override
	public VertexConsumer getBackgroundBuffer(RenderType layer) {
		return buffers.computeIfAbsent(new Slot(layer, true), ignored -> new CapturingVertexConsumer(maxVertices));
	}

	/** @return the captured geometry, or {@code null} if any buffer hit the vertex limit. */
	public CapturedBlockModel build() {
		List<RenderType> layerList = new ArrayList<>(buffers.size());
		List<Boolean> backgroundList = new ArrayList<>(buffers.size());
		List<float[]> floatList = new ArrayList<>(buffers.size());
		List<int[]> intList = new ArrayList<>(buffers.size());
		List<Integer> countList = new ArrayList<>(buffers.size());

		for (Map.Entry<Slot, CapturingVertexConsumer> entry : buffers.entrySet()) {
			CapturingVertexConsumer buffer = entry.getValue();
			if (buffer.overflowed()) return null;
			if (buffer.vertexCount() == 0) continue;

			Baked baked = bake(buffer.floatData(), buffer.intData(), buffer.vertexCount());
			if (baked.count == 0) continue;

			layerList.add(entry.getKey().layer());
			backgroundList.add(entry.getKey().background());
			floatList.add(baked.floats);
			intList.add(baked.ints);
			countList.add(baked.count);
		}

		int size = layerList.size();
		int[] counts = new int[size];
		boolean[] backgrounds = new boolean[size];
		for (int i = 0; i < size; i++) {
			counts[i] = countList.get(i);
			backgrounds[i] = backgroundList.get(i);
		}

		return new CapturedBlockModel(
				layerList.toArray(new RenderType[0]),
				backgrounds,
				floatList.toArray(new float[0][]),
				intList.toArray(new int[0][]),
				counts);
	}

	private record Baked(float[] floats, int[] ints, int count) {
	}

	private Baked bake(float[] floats, int[] ints, int count) {
		int F = CapturingVertexConsumer.FLOATS;
		int I = CapturingVertexConsumer.INTS;

		// Entity layers draw quads; anything else is passed through untouched.
		if (count < 4 || (count & 3) != 0) {
			return new Baked(floats, ints, count);
		}

		int quadCount = count >> 2;
		float[] outFloats = new float[count * F];
		int[] outInts = new int[count * I];

		int written = 0;

		for (int q = 0; q < quadCount; q++) {
			int base = q * 4;
			int b0 = base * F;
			int b1 = (base + 1) * F;
			int b2 = (base + 2) * F;
			int b3 = (base + 3) * F;

			float ax = floats[b1] - floats[b0];
			float ay = floats[b1 + 1] - floats[b0 + 1];
			float az = floats[b1 + 2] - floats[b0 + 2];

			float bx = floats[b2] - floats[b0];
			float by = floats[b2 + 1] - floats[b0 + 1];
			float bz = floats[b2 + 2] - floats[b0 + 2];

			// Winding normal: this is what the GPU's face test effectively uses, so it is a better
			// basis for culling than the shading normal stored on the vertices.
			float nx = ay * bz - az * by;
			float ny = az * bx - ax * bz;
			float nz = ax * by - ay * bx;

			float lengthSquared = nx * nx + ny * ny + nz * nz;

			if (lengthSquared == 0.0F) {
				float cx = floats[b3] - floats[b0];
				float cy = floats[b3 + 1] - floats[b0 + 1];
				float cz = floats[b3 + 2] - floats[b0 + 2];

				float mx = ay * cz - az * cy;
				float my = az * cx - ax * cz;
				float mz = ax * cy - ay * cx;

				if (mx * mx + my * my + mz * mz == 0.0F) {
					// Zero area from every direction - it can never produce a pixel.
					continue;
				}

				nx = mx;
				ny = my;
				nz = mz;
				lengthSquared = mx * mx + my * my + mz * mz;
			}

			// A quad lit with another marker belongs to another part of the same render call.
			if (filterByLight && ints[base * I + 2] != lightMarker) continue;

			int outBase = written * 4;
			System.arraycopy(floats, b0, outFloats, outBase * F, 4 * F);
			System.arraycopy(ints, base * I, outInts, outBase * I, 4 * I);
			if (filterByLight) {
				for (int vertex = 0; vertex < 4; vertex++) outInts[(outBase + vertex) * I + 2] = 0;
			}

			written++;
		}

		int outCount = written * 4;

		if (outCount != count) {
			outFloats = java.util.Arrays.copyOf(outFloats, outCount * F);
			outInts = java.util.Arrays.copyOf(outInts, outCount * I);
		}

		return new Baked(outFloats, outInts, outCount);
	}
}
//?}
