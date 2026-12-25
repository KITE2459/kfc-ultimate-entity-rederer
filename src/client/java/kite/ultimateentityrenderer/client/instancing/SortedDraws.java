package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21 {

//? if >=26.3 {
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
//?} else if >=26.2 {
/*import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
*///?} else if >=1.21.11 {
/*import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
*///?} else if >=1.21.6 {
/*import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
*///?} else if >=1.21.5 {
/*import com.mojang.blaze3d.systems.RenderPass;
*///?}
//? if >=26.4 {
/*import net.minecraft.client.renderer.texture.TextureHandle;
*///?} else {
import net.minecraft.client.renderer.texture.AbstractTexture;
//?}
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The half-transparent layers of a frame: every instance of every such mesh in one list, farthest first, which
 * is how vanilla orders its translucent submits (by the distance of the pose's origin). Neighbours in that order
 * that share a mesh stay one draw (a "run"); the rest are one draw each, which is what correct blending costs.
 *
 * <p>From 1.21.6 to 26.1 the records reach the shader through a uniform block, so each run starts on a
 * block-offset boundary and is no longer than the block's array. On 1.21.5 and older each run is written into
 * its mesh's own instance buffer as it is drawn.
 *
 * <p>Under Improved Transparency on 26.3 the same list is drawn once per stage with the stage's pipelines; the
 * order does not matter there.
 *
 * <p>ponytail: sorted per instance, not per quad. Two instances that overlap or sit inside each other are ordered
 * as wholes, where vanilla also sorts the quads of one consolidated draw.
 */
final class SortedDraws {
	private static final int STRIDE = DisplayVertexFormat.INSTANCE_STRIDE;

	private final List<RenderLayerInfo> infos = new ArrayList<>();
	private final List<InstancedMesh> meshes = new ArrayList<>();
	private final List<RenderCompat.PipelineHandle> pipelines = new ArrayList<>();
	private final List<RenderCompat.PipelineHandle[]> oitPipelines = new ArrayList<>();

	private long[] keys = new long[256];
	private int[] meshOf = new int[256];
	private int[] instanceOf = new int[256];
	private int count;
	private ByteBuffer records;

	// The runs of the sorted order: which mesh, where its records start in the buffer, how many.
	private int[] runMesh = new int[256];
	private int[] runOffset = new int[256];
	private int[] runLength = new int[256];
	private int runs;

	void clear() {
		infos.clear();
		meshes.clear();
		pipelines.clear();
		oitPipelines.clear();
		count = 0;
		runs = 0;
	}

	boolean isEmpty() {
		return meshes.isEmpty();
	}

	void add(RenderLayerInfo info, InstancedMesh mesh, RenderCompat.PipelineHandle pipeline, RenderCompat.PipelineHandle[] oit) {
		infos.add(info);
		meshes.add(mesh);
		pipelines.add(pipeline);
		oitPipelines.add(oit);
	}

	/** Squared distances this many float steps apart are one distance: a replayed record rounds differently. */
	private static final long TIE = 16L << 32;

	/**
	 * Gives instances at one distance an order that does not depend on when they were collected. Static records
	 * are collected before live ones, so two coincident displays would otherwise swap places from tick to tick.
	 */
	// ponytail: insertion sort, quadratic in the number of displays at exactly one distance; use a full sort if seen.
	private void orderTies() {
		for (int i = 1; i < count; i++) {
			long key = keys[i];
			int j = i;
			while (j > 0 && (key >>> 32) - (keys[j - 1] >>> 32) <= (TIE >>> 32) && after(keys[j - 1], key)) {
				keys[j] = keys[j - 1];
				j--;
			}
			keys[j] = key;
		}
	}

	/** Whether {@code a} belongs after {@code b} at the same distance: glyphs last, then by mesh and record. */
	private boolean after(long a, long b) {
		long over = (a & 0x80000000L) - (b & 0x80000000L);
		if (over != 0L) return over > 0L;
		int fromA = (int) a & 0x7FFFFFFF;
		int fromB = (int) b & 0x7FFFFFFF;
		InstancedMesh meshA = meshes.get(meshOf[fromA]);
		InstancedMesh meshB = meshes.get(meshOf[fromB]);
		int by = Integer.compare(System.identityHashCode(meshA), System.identityHashCode(meshB));
		// Everything behind the pose matrix: normals, light, overlay and tints.
		for (int at = 64; by == 0 && at < STRIDE; at += 4) {
			by = Integer.compare(meshA.staging().getInt(instanceOf[fromA] * STRIDE + at),
					meshB.staging().getInt(instanceOf[fromB] * STRIDE + at));
		}
		return by > 0;
	}

	/** @return this frame's instance records in draw order, to be uploaded as one buffer */
	//? if >=26.1 {
	ByteBuffer sort(TextBatches batches) {
	//?} else {
	/*ByteBuffer sort() {
	*///?}
		count = 0;
		for (int m = 0; m < meshes.size(); m++) {
			ByteBuffer source = meshes.get(m).staging();
			// At one distance (one text display) the glyphs go after their background.
			long over = infos.get(m).isTextLayer() && !infos.get(m).background() ? 0x80000000L : 0L;
			float cx = meshes.get(m).centreX;
			float cy = meshes.get(m).centreY;
			float cz = meshes.get(m).centreZ;
			for (int i = 0; i < meshes.get(m).instanceCount(); i++) {
				if (count == keys.length) {
					keys = Arrays.copyOf(keys, count * 2);
					meshOf = Arrays.copyOf(meshOf, count * 2);
					instanceOf = Arrays.copyOf(instanceOf, count * 2);
					runMesh = Arrays.copyOf(runMesh, count * 2);
					runOffset = Arrays.copyOf(runOffset, count * 2);
					runLength = Arrays.copyOf(runLength, count * 2);
				}
				// The middle of the mesh, moved by the instance matrix (camera-relative, column-major): a display's own
				// origin is a corner or an edge, which for a big glass wall is far from where the wall is seen.
				int at = i * STRIDE;
				float x = source.getFloat(at) * cx + source.getFloat(at + 16) * cy + source.getFloat(at + 32) * cz + source.getFloat(at + 48);
				float y = source.getFloat(at + 4) * cx + source.getFloat(at + 20) * cy + source.getFloat(at + 36) * cz + source.getFloat(at + 52);
				float z = source.getFloat(at + 8) * cx + source.getFloat(at + 24) * cy + source.getFloat(at + 40) * cz + source.getFloat(at + 56);
				// A non-negative float's bits order like the float; inverted so the farthest sorts first.
				int distance = Float.floatToIntBits(x * x + y * y + z * z);
				meshOf[count] = m;
				instanceOf[count] = i;
				keys[count] = ((long) (Integer.MAX_VALUE - distance) << 32) | over | count;
				count++;
			}
		}
		Arrays.sort(keys, 0, count);
		orderTies();

		//? if >=26.2 {
		int align = 1;
		int longest = Integer.MAX_VALUE;
		//?} else if >=1.21.6 {
		/*int align = RenderSystem.getDevice().getUniformOffsetAlignment();
		int longest = RenderCompat.INSTANCES_PER_DRAW;
		*///?} else {
		/*int align = 1;
		int longest = Integer.MAX_VALUE;
		*///?}
		int needed = Math.max(count, 1) * (STRIDE + align);
		if (records == null || records.capacity() < needed) {
			if (records != null) MemoryUtil.memFree(records);
			records = MemoryUtil.memAlloc(Integer.highestOneBit(needed) * 2);
		}
		records.clear();
		runs = 0;
		int at = 0;
		for (int d = 0; d < count; d++) {
			int from = (int) keys[d] & 0x7FFFFFFF;
			int m = meshOf[from];
			int instance = instanceOf[from];
			//? if >=26.1 {
			// Lone texts next to each other in the order become one draw.
			if (d + 1 < count && together(m, meshOf[(int) keys[d + 1] & 0x7FFFFFFF])) {
				InstancedMesh batch = batches.open(0);
				batch.append(meshes.get(m));
				while (d + 1 < count) {
					int next = meshOf[(int) keys[d + 1] & 0x7FFFFFFF];
					if (!together(m, next) || !TextBatches.room(batch, meshes.get(next))) break;
					batch.append(meshes.get(next));
					d++;
				}
				add(infos.get(m), batch, pipelines.get(m), oitPipelines.get(m));
				m = meshes.size() - 1;
				instance = 0;
			}
			//?}
			if (runs == 0 || runMesh[runs - 1] != m || runLength[runs - 1] == longest) {
				at = (at + align - 1) / align * align;
				runMesh[runs] = m;
				runOffset[runs] = at;
				runLength[runs] = 0;
				runs++;
			}
			records.put(at, meshes.get(m).staging(), instance * STRIDE, STRIDE);
			at += STRIDE;
			runLength[runs - 1]++;
		}
		return records.limit(at);
	}

	//? if >=26.1 {
	private boolean together(int a, int b) {
		return TextBatches.fits(infos.get(a), meshes.get(a)) && TextBatches.fits(infos.get(b), meshes.get(b))
				&& pipelines.get(a) == pipelines.get(b)
				&& (!infos.get(a).hasTexture() || infos.get(a).textureId().equals(infos.get(b).textureId()));
	}
	//?}

	/**
	 * @param uploaded the buffer {@link #sort()} returned, on the GPU
	 * @param stage    the Improved Transparency stage, or -1 for the classic blended draw
	 * @param only     which layers belong in this pass
	 * @return the number of draw calls, or -1 when a pipeline had been deleted by a reload
	 */
	//? if >=26.2 {
	int draw(RenderPass pass, GpuBufferSlice uploaded, GpuTextureView lightmap, GpuSampler clamp, int stage,
			java.util.function.Predicate<RenderLayerInfo> only) {
	//?} else if >=1.21.6 {
	/*int draw(RenderPass pass, GpuBuffer uploaded, GpuTextureView lightmap, GpuSampler clamp, int stage,
			java.util.function.Predicate<RenderLayerInfo> only) {
	*///?} else {
	/*int draw(RenderPass pass, ByteBuffer uploaded, GpuTextureView lightmap, GpuSampler clamp, int stage,
			java.util.function.Predicate<RenderLayerInfo> only) {
	*///?}
		int draws = 0;
		boolean stale = false;
		for (int run = 0; run < runs; run++) {
			int m = runMesh[run];
			if (!only.test(infos.get(m))) continue;

			RenderCompat.PipelineHandle pipeline = stage < 0 ? pipelines.get(m) : oitPipelines.get(m)[stage];
			if (pipeline.isClosed()) {
				stale = true;
				continue;
			}
			RenderLayerInfo info = infos.get(m);
			GpuTextureView view = lightmap;
			GpuSampler sampler = clamp;
			if (info.hasTexture()) {
				//? if >=26.4 {
				/*TextureHandle texture = info.resolveTexture();
				*///?} else {
				AbstractTexture texture = info.resolveTexture();
				//?}
				if (texture == null) continue;
				try {
					view = RenderCompat.viewOf(texture);
					sampler = info.samplerFor(texture);
				} catch (IllegalStateException notInitialised) {
					continue;
				}
			}
			InstancedMesh mesh = meshes.get(m);
			pipeline.bind(pass);
			RenderCompat.bindTexture(pass, "Sampler0", view, sampler);
			RenderCompat.applyGlint(pass, info);
			//? if >=26.2 {
			pass.setVertexBuffer(0, mesh.vertexSlice());
			pass.setVertexBuffer(1, uploaded.slice(runOffset[run], (long) runLength[run] * STRIDE));
			pass.drawIndexed(mesh.indexCount(), runLength[run], 0, 0, 0);
			//?} else if >=1.21.6 {
			/*pass.setVertexBuffer(0, mesh.vertexBuffer());
			pass.setUniform("InstanceData", uploaded.slice(runOffset[run], RenderCompat.BLOCK_BYTES));
			pass.drawIndexed(0, 0, mesh.indexCount(), runLength[run]);
			*///?} else {
			/*mesh.drawRecords(uploaded, runOffset[run], runLength[run]);
			*///?}
			draws++;
		}
		return stale ? -1 : draws;
	}

	//? if <26.3 && >=26.1 {
	/*// The render targets this frame's layers belong to, each once.
	List<com.mojang.blaze3d.pipeline.RenderTarget> targets() {
		List<com.mojang.blaze3d.pipeline.RenderTarget> targets = new ArrayList<>(2);
		for (RenderLayerInfo info : infos) {
			com.mojang.blaze3d.pipeline.RenderTarget target = info.layer().outputTarget().getRenderTarget();
			if (!targets.contains(target)) targets.add(target);
		}
		return targets;
	}
	*///?}

	int instanceCount() {
		return count;
	}
}
//?}
