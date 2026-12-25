package kite.ultimateentityrenderer.client.instancing;

//? if >=26.1 {

import com.mojang.blaze3d.systems.RenderSystem;
//? if >=26.3 {
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
//?} else {
/*import com.mojang.blaze3d.buffers.GpuBuffer;
//? if >=26.2 {
import com.mojang.blaze3d.buffers.GpuBufferSlice;
//?}
*///?}
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Texts only one display shows, put together: each would be a draw call of its own, so their vertices are moved by
 * their instance matrix here (tint and light baked in) into a few vertex buffers, each drawn as one mesh with one
 * identity instance. Rebuilt every frame; the records are camera relative.
 */
final class TextBatches {
	private final List<InstancedMesh> batches = new ArrayList<>();
	private final List<ByteBuffer> data = new ArrayList<>();
	private int used;

	/** Whether a mesh with this layer and this many instances may go into a batch. See-through text keeps its order. */
	static boolean fits(RenderLayerInfo info, InstancedMesh mesh) {
		return info.isTextLayer() && info.depthTest() && info.glint() == null
				&& mesh.instanceCount() == 1 && mesh.indexCount() <= InstancedMesh.BATCH_QUADS * 6;
	}

	static boolean room(InstancedMesh batch, InstancedMesh member) {
		return batch.indexCount() + member.indexCount() <= InstancedMesh.BATCH_QUADS * 6;
	}

	void beginFrame() {
		used = 0;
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
