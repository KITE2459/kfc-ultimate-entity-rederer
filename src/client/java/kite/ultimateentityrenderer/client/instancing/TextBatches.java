package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21 {

//? if >=26.3 {
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
//?} else if >=26.2 {
/*import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderSystem;
*///?}
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Texts only one display shows, put together: each would be a draw call of its own, so their vertices are moved by
 * their instance matrix here (tint and light baked in) into a few vertex buffers, each drawn as one mesh with one
 * identity instance. Rebuilt every frame; the records are camera relative.
 */
final class TextBatches {
	private final List<InstancedMesh> batches = new ArrayList<>();
	private final List<ByteBuffer> data = new ArrayList<>();
	private int used;
	private static final int CHUNK = 128;

	/** Whether this layer may go into a batch at all. */
	static boolean fits(RenderLayerInfo info, InstancedMesh mesh) {
		return info.isTextLayer() && info.glint() == null && mesh.indexCount() <= InstancedMesh.BATCH_QUADS * 6;
	}

	static boolean room(InstancedMesh batch, InstancedMesh member) {
		return batch.indexCount() + member.indexCount() <= InstancedMesh.BATCH_QUADS * 6;
	}

	/** A batch's one instance: the vertices are already where they belong, with their light and tint. */
	static void identity(ByteBuffer target, int at) {
		for (int i = 0; i < DisplayVertexFormat.INSTANCE_STRIDE; i += 4) target.putInt(at + i, 0);
		for (int i = 0; i < 4; i++) target.putFloat(at + i * 20, 1.0F);
		for (int i = 0; i < 3; i++) target.putFloat(at + 64 + i * 16, 1.0F);
		// Overlay (0, 0) is the red of a hurt entity; "none" is row 10.
		target.putInt(at + 104, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
		target.putInt(at + 108, -1);
	}

	/**
	 * Writes {@code from}'s vertices into {@code out} at {@code at}, moved, lit and tinted as the record at
	 * {@code base} says. {@code plain} marks a see-through background for the glyphs' shader: no texture, no cutout.
	 */
	static void move(ByteBuffer from, ByteBuffer record, int base, ByteBuffer out, int at, boolean plain) {
		int stride = DisplayVertexFormat.VERTEX_STRIDE;
		int length = from.limit();
		float m00 = record.getFloat(base), m01 = record.getFloat(base + 4), m02 = record.getFloat(base + 8);
		float m10 = record.getFloat(base + 16), m11 = record.getFloat(base + 20), m12 = record.getFloat(base + 24);
		float m20 = record.getFloat(base + 32), m21 = record.getFloat(base + 36), m22 = record.getFloat(base + 40);
		float m30 = record.getFloat(base + 48), m31 = record.getFloat(base + 52), m32 = record.getFloat(base + 56);
		int lightU = record.getShort(base + 100), lightV = record.getShort(base + 102);
		// Bytes in the order they are read: RGBA.
		int r = record.get(base + 108) & 255, g = record.get(base + 109) & 255, b = record.get(base + 110) & 255, a = record.get(base + 111) & 255;
		boolean tinted = (r & g & b & a) != 255;
		// A background merged into the glyphs' draw gets their polygon offset too, so the glyphs need that much more
		// to stay in front of it: pull them toward the camera along the view ray (same place on screen) by about
		// vanilla's own offset. The background is never pushed back: a text flat on a wall would sink into it.
		// That offset is a few depth steps: relative to the distance with the reversed float depth of 26.2+, growing with its
		// square on the 24-bit depth before.
		//? if >=26.2 {
		float pull = plain ? 1.0F : 1.0F - 2.4e-6F;
		//?} else {
		/*float pull = plain ? 1.0F : 1.0F - 1.2e-5F * (float) Math.sqrt(m30 * m30 + m31 * m31 + m32 * m32);
		*///?}
		// Everything as captured in one copy, then only what the instance changes.
		out.put(at, from, 0, length);
		for (int v = 0; v < length; v += stride) {
			float x = from.getFloat(v), y = from.getFloat(v + 4), z = from.getFloat(v + 8);
			int to = at + v;
			out.putFloat(to, (m00 * x + m10 * y + m20 * z + m30) * pull);
			out.putFloat(to + 4, (m01 * x + m11 * y + m21 * z + m31) * pull);
			out.putFloat(to + 8, (m02 * x + m12 * y + m22 * z + m32) * pull);
			if (tinted) {
				out.put(to + 12, (byte) (((from.get(v + 12) & 255) * r + 127) / 255));
				out.put(to + 13, (byte) (((from.get(v + 13) & 255) * g + 127) / 255));
				out.put(to + 14, (byte) (((from.get(v + 14) & 255) * b + 127) / 255));
				out.put(to + 15, (byte) (((from.get(v + 15) & 255) * a + 127) / 255));
			}
			if (plain) {
				out.putFloat(to + 16, -8.0F);
				out.putFloat(to + 20, -8.0F);
			}
			out.putShort(to + 24, (short) Math.max(lightU, from.getShort(v + 24)));
			out.putShort(to + 26, (short) Math.max(lightV, from.getShort(v + 26)));
		}
	}

	// The vertices to write this frame: member's instance into a batch at a byte offset.
	private InstancedMesh[] targets = new InstancedMesh[256];
	private InstancedMesh[] sources = new InstancedMesh[256];
	private int[] instances = new int[256];
	private int[] offsets = new int[256];
	private boolean[] plains = new boolean[256];
	private int jobs;

	/** Adds {@code member}'s vertices as its instance {@code instance} would draw them; {@code plain}: untextured. */
	void append(InstancedMesh batch, InstancedMesh member, int instance, boolean plain) {
		if (jobs == targets.length) {
			targets = Arrays.copyOf(targets, jobs * 2);
			sources = Arrays.copyOf(sources, jobs * 2);
			instances = Arrays.copyOf(instances, jobs * 2);
			offsets = Arrays.copyOf(offsets, jobs * 2);
			plains = Arrays.copyOf(plains, jobs * 2);
		}
		targets[jobs] = batch;
		sources[jobs] = member;
		instances[jobs] = instance;
		offsets[jobs] = batch.reserve(member);
		plains[jobs] = plain;
		jobs++;
	}

	/** Vertices are moved on several cores once there are enough texts: every job writes its own stretch. */
	private void write() {
		int chunks = (jobs + CHUNK - 1) / CHUNK;
		if (chunks > 2) IntStream.range(0, chunks).parallel().forEach(this::writeChunk);
		else for (int chunk = 0; chunk < chunks; chunk++) writeChunk(chunk);
		Arrays.fill(sources, 0, jobs, null);
		jobs = 0;
	}

	private void writeChunk(int chunk) {
		for (int i = chunk * CHUNK, end = Math.min(jobs, i + CHUNK); i < end; i++) {
			move(sources[i].vertices, sources[i].staging(), instances[i] * DisplayVertexFormat.INSTANCE_STRIDE,
					targets[i].batch, offsets[i], plains[i]);
		}
	}

	void beginFrame() {
		used = 0;
		jobs = 0;
	}

	InstancedMesh open(int layerOrder) {
		if (used == batches.size()) batches.add(InstancedMesh.batch());
		InstancedMesh batch = batches.get(used++);
		batch.reset(layerOrder);
		return batch;
	}

	/** Uploads what was appended since {@link #beginFrame()}; before the draw that binds the batches. */
	void upload() {
		if (used == 0) return;
		write();
		//? if >=26.2 {
		data.clear();
		for (int i = 0; i < used; i++) data.add(batches.get(i).batchBytes());
		List<GpuBufferSlice> slices = RenderSystem.getDevice().createCommandEncoder().transientMemory()
				.multiUploadGpu(data, 16, GpuBuffer.USAGE_VERTEX);
		for (int i = 0; i < used; i++) batches.get(i).vertexSlice(slices.get(i));
		//?} else {
		/*for (int i = 0; i < used; i++) batches.get(i).vertexData();
		*///?}
	}

	void close() {
		for (InstancedMesh batch : batches) batch.close();
		batches.clear();
		used = 0;
	}

	static ByteBuffer grow(ByteBuffer buffer, int needed) {
		if (buffer != null && buffer.capacity() >= needed) return buffer;
		int capacity = Math.max(4096, Integer.highestOneBit(needed) * 2);
		return buffer == null ? MemoryUtil.memAlloc(capacity) : MemoryUtil.memRealloc(buffer, capacity);
	}
}
//?}
