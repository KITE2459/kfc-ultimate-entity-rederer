package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21 {
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.nio.ByteBuffer;
import java.util.List;
//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}
//? if >=26.3 {
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
//? if >=26.4 {
/*import com.mojang.blaze3d.pipeline.RenderPipeline;
*///?} else {
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
//?}
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.texture.UvMapping;
//?} else if >=26.2 {
/*import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.renderer.SpriteCoordinateExpander;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
*///?} else if >=26.1 {
/*import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.SpriteCoordinateExpander;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
*///?} else if >=1.21.11 {
/*import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import kite.ultimateentityrenderer.client.instancing.Raster.ColorTargetState;
import kite.ultimateentityrenderer.client.instancing.Raster.CompareOp;
import kite.ultimateentityrenderer.client.instancing.Raster.DepthStencilState;
import net.minecraft.client.renderer.SpriteCoordinateExpander;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
*///?} else if >=1.21.6 {
/*import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import kite.ultimateentityrenderer.client.instancing.Raster.ColorTargetState;
import kite.ultimateentityrenderer.client.instancing.Raster.CompareOp;
import kite.ultimateentityrenderer.client.instancing.Raster.DepthStencilState;
import net.minecraft.client.renderer.SpriteCoordinateExpander;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
*///?} else if >=1.21.5 {
/*import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.vertex.VertexFormat;
import kite.ultimateentityrenderer.client.instancing.Raster.ColorTargetState;
import kite.ultimateentityrenderer.client.instancing.Raster.CompareOp;
import kite.ultimateentityrenderer.client.instancing.Raster.DepthStencilState;
import net.minecraft.client.renderer.SpriteCoordinateExpander;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
*///?} else {
/*import kite.ultimateentityrenderer.client.instancing.Raster.ColorTargetState;
import kite.ultimateentityrenderer.client.instancing.Raster.CompareOp;
import kite.ultimateentityrenderer.client.instancing.Raster.DepthStencilState;
import net.minecraft.client.renderer.SpriteCoordinateExpander;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
*///?}

/**
 * The places where the render API differs between Minecraft versions, each behind one method, so the
 * rest of the instancing code is written once.
 *
 * <ul>
 *   <li>26.3: {@code com.mojang.renderpearl}; instance records are a second vertex stream.</li>
 *   <li>26.2: the same API in {@code com.mojang.blaze3d}; instance records are a second vertex stream.</li>
 *   <li>26.1: no per-instance vertex stream exists, so the instance records go into a uniform block
 *       that the vertex shader indexes with {@code gl_InstanceID}; a draw covers at most as many
 *       instances as one block holds, and a mesh with more is drawn in several.</li>
 * </ul>
 */
public final class RenderCompat {
	private RenderCompat() {
	}

	// ------------------------------------------------------------------ pipelines

	/**
	 * A pipeline ready to be set on a pass. 26.3 sets a compiled pipeline; earlier versions set the
	 * pipeline itself and the pass compiles it. One handle per pipeline, compared by identity.
	 */
	public static final class PipelineHandle {
		//? if >=26.3 {
		private final CompiledRenderPipeline pipeline;

		PipelineHandle(CompiledRenderPipeline pipeline) {
			this.pipeline = pipeline;
		}
		//?} else if >=1.21.6 {
		/*private final RenderPipeline pipeline;

		PipelineHandle(RenderPipeline pipeline) {
			this.pipeline = pipeline;
		}
		*///?} else {
		/*private final GlBackend.Handle handle;

		PipelineHandle(GlBackend.Handle handle) {
			this.handle = handle;
		}
		*///?}

		/** True once the device has deleted what this handle points at, which a resource reload does. */
		public boolean isClosed() {
			//? if >=26.3 {
			return pipeline.isClosed();
			//?} else {
			/*return false;
			*///?}
		}

		public void bind(RenderPass pass) {
			//? if >=1.21.6 {
			pass.setPipeline(pipeline);
			//?} else {
			/*handle.bind();
			*///?}
		}
	}

	/** @return a handle for the pipeline, or null when it does not compile */
	public static PipelineHandle compile(RenderPipeline pipeline) {
		//? if >=26.4 {
		/*return compile(pipeline, net.minecraft.client.renderer.RenderPassLayouts.COLOR_DEPTH.subpass(0));
		*///?} else if >=26.3 {
		CompiledRenderPipeline compiled = RenderSystem.getCompiledPipelineNullable(pipeline);
		return compiled == null ? null : new PipelineHandle(compiled);
		//?} else if >=1.21.6 {
		/*// ponytail: precompile's result is not inspected for validity; a pipeline that fails here throws
		// or draws nothing on these versions. Check CompiledRenderPipeline.isValid when verifying in-game.
		RenderSystem.getDevice().precompilePipeline(pipeline);
		return new PipelineHandle(pipeline);
		*///?} else {
		/*throw new UnsupportedOperationException("1.21.5 compiles a GL program per layer, see compile(PipelineKey)");
		*///?}
	}

	//? if >=26.4 {
	/*// The pipeline compiled for one subpass: a compiled pipeline is tied to the pass layout it draws in.
	public static PipelineHandle compile(RenderPipeline pipeline, com.mojang.renderpearl.api.pipeline.RenderPassLayout.Subpass subpass) {
		CompiledRenderPipeline compiled = RenderSystem.getCompiledPipelineNullable(pipeline, subpass);
		return compiled == null ? null : new PipelineHandle(compiled);
	}
	*///?}

	//? if <1.21.6 {
	/*public static PipelineHandle compile(RenderLayerInfo.PipelineKey key) {
		GlBackend.Handle handle = GlBackend.compile(key);
		return handle == null ? null : new PipelineHandle(handle);
	}
	*///?}

	public static ColorTargetState firstColorTarget(RenderPipeline pipeline) {
		//? if >=26.3 {
		return pipeline.getColorTargetStates().isEmpty() ? null : pipeline.getColorTargetStates().get(0);
		//?} else if >=26.1 {
		/*return pipeline.getColorTargetState();
		*///?} else {
		/*return new ColorTargetState(pipeline.getBlendFunction(), pipeline.isWriteColor(), pipeline.isWriteAlpha());
		*///?}
	}

	/** The pipeline's depth state, as the type this version's builder takes back. */
	public static DepthStencilState depthState(RenderPipeline pipeline) {
		//? if >=26.1 {
		return pipeline.getDepthStencilState();
		//?} else {
		/*return new DepthStencilState(
				pipeline.getDepthTestFunction(), pipeline.isWriteDepth(), pipeline.getDepthBiasScaleFactor(), pipeline.getDepthBiasConstant());
		*///?}
	}

	/** The same depth test, writing nothing. */
	static DepthStencilState noDepthWrite(DepthStencilState depth) {
		//? if >=26.1 {
		return new DepthStencilState(depth.depthTest(), false);
		//?} else {
		/*return new DepthStencilState(depth.function(), false, depth.biasScale(), depth.biasConstant());
		*///?}
	}

	//? if >=1.21.5 {
	/** Gives a pipeline under construction the raster state read from a vanilla layer's pipeline. */
	public static RenderPipeline.Builder applyRaster(RenderPipeline.Builder builder, ColorTargetState color, DepthStencilState depth) {
		//? if >=26.1 {
		return builder.withColorTargetState(color)
				// The pass has a depth attachment, so "no depth" still needs a state: always pass, no write.
				.withDepthStencilState(depth != null ? depth : new DepthStencilState(CompareOp.ALWAYS_PASS, false));
		//?} else {
		/*if (color.blendFunction().isPresent()) builder.withBlend(color.blendFunction().get());
		else builder.withoutBlend();
		builder.withColorWrite(color.writeColor(), color.writeAlpha());
		if (depth != null) {
			builder.withDepthTestFunction(depth.function()).withDepthWrite(depth.writeDepth()).withDepthBias(depth.biasScale(), depth.biasConstant());
		} else {
			builder.withDepthTestFunction(com.mojang.blaze3d.platform.DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false);
		}
		return builder;
		*///?}
	}

	//?}

	//? if >=1.21.11 {
	public static Identifier vertexShader(RenderPipeline pipeline) {
	//?} else {
	/*public static ResourceLocation vertexShader(RenderPipeline pipeline) {
	*///?}
		//? if >=26.3 {
		return pipeline.getShaders().get(ShaderType.VERTEX);
		//?} else {
		/*return pipeline.getVertexShader();
		*///?}
	}

	//? if >=1.21.11 {
	public static Identifier fragmentShader(RenderPipeline pipeline) {
	//?} else {
	/*public static ResourceLocation fragmentShader(RenderPipeline pipeline) {
	*///?}
		//? if >=26.3 {
		return pipeline.getShaders().get(ShaderType.FRAGMENT);
		//?} else {
		/*return pipeline.getFragmentShader();
		*///?}
	}

	// ------------------------------------------------------------------ the pass

	/** Makes sure the shared quad index buffer covers this many indices; done at upload, outside any pass. */
	public static void ensureQuadIndices(int indexCount) {
		//? if >=26.2 {
		RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).getBuffer(indexCount);
		//?} else if >=1.21.6 {
		/*RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS).getBuffer(indexCount);
		*///?} else {
		/*GlBackend.quadIndexBuffer(indexCount);
		*///?}
	}

	/**
	 * Writes this frame's model-view transform into the dynamic uniform buffer. That is a buffer map, which an
	 * encoder with a pass open refuses on the uniform-block versions, so it is done in prepare(), before the pass.
	 * @return the slice to bind as DynamicTransforms (null where there is none: the raw GL draw)
	 */
	public static Object writeTransforms() {
		//? if >=26.2 {
		return RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy());
		//?} else if >=1.21.11 {
		/*return RenderSystem.getDynamicUniforms().writeTransform(
				new Matrix4f(RenderSystem.getModelViewMatrix()), new Vector4f(1, 1, 1, 1), new Vector3f(), new Matrix4f());
		*///?} else if >=1.21.6 {
		/*// 1.21.6 to 1.21.10 take a line width as a fifth argument.
		return RenderSystem.getDynamicUniforms().writeTransform(
				new Matrix4f(RenderSystem.getModelViewMatrix()), new Vector4f(1, 1, 1, 1), new Vector3f(), new Matrix4f(), 1.0F);
		*///?} else {
		/*return null;
		*///?}
	}

	// One DynamicTransforms slice per kind of glint this frame: the same view matrix, its scrolling texture matrix.
	// The raw GL draw keeps the texture matrix itself.
	private static final java.util.Map<Object, Object> GLINT_TRANSFORMS = new java.util.IdentityHashMap<>();
	private static Object plainTransforms;
	private static Object boundTransforms;

	/** Up to 1.21.4 vanilla draws an armour trim at once, before our instances, which would then cover it. */
	static boolean trimBeforeInstances() {
		//? if >=1.21.5 {
		return false;
		//?} else {
		/*return true;
		*///?}
	}

	static void forgetGlint() {
		GLINT_TRANSFORMS.clear();
	}

	/** Before the draw: writes the transform this layer's glint scrolls by, once per kind and frame. */
	static void prepareGlint(RenderLayerInfo info) {
		RenderLayerInfo.Glint glint = info.glint();
		if (glint != null) {
			GLINT_TRANSFORMS.computeIfAbsent(glint.transform(), k -> writeGlintTransform(glint.matrix().get()));
		}
	}

	private static Object writeGlintTransform(org.joml.Matrix4f scroll) {
		//? if >=26.2 {
		return RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy(), scroll);
		//?} else if >=1.21.11 {
		/*return RenderSystem.getDynamicUniforms().writeTransform(
				new Matrix4f(RenderSystem.getModelViewMatrix()), new Vector4f(1, 1, 1, 1), new Vector3f(), scroll);
		*///?} else if >=1.21.6 {
		/*return RenderSystem.getDynamicUniforms().writeTransform(
				new Matrix4f(RenderSystem.getModelViewMatrix()), new Vector4f(1, 1, 1, 1), new Vector3f(), scroll, 1.0F);
		*///?} else {
		/*return scroll;
		*///?}
	}

	/** Before each draw: binds the layer's glint, and puts the plain transform back after one. */
	static void applyGlint(RenderPass pass, RenderLayerInfo info) {
		//? if >=1.21.6 {
		RenderLayerInfo.Glint glint = info.glint();
		Object wanted = glint == null ? plainTransforms : GLINT_TRANSFORMS.get(glint.transform());
		if (wanted != boundTransforms) {
			//? if >=26.2 {
			pass.setUniform("DynamicTransforms", (GpuBufferSlice) wanted);
			//?} else {
			/*pass.setUniform("DynamicTransforms", (com.mojang.blaze3d.buffers.GpuBufferSlice) wanted);
			*///?}
			boundTransforms = wanted;
		}
		//?} else {
		/*if (info.glint() != null) GlBackend.textureMatrix((org.joml.Matrix4f) GLINT_TRANSFORMS.get(info.glint().transform()));
		*///?}
		//? if >=26.3 {
		if (info.glint() != null) {
			var texture = info.glint().texture().get();
			bindTexture(pass, "GlintSampler", viewOf(texture), samplerOf(texture));
		}
		//?}
	}

	// An item's own glint pass, and the texture matrix a layer (glint, energy swirl) scrolls by right now. 26.3 has no
	// such pass (the item's shader draws the glint), so there is none to capture.
	//? if >=26.3 {
	public static net.minecraft.client.renderer.rendertype.RenderType glintPass() {
		return null;
	}

	public static net.minecraft.client.renderer.rendertype.RenderType armorGlintPass() {
		return null;
	}

	static org.joml.Matrix4f textureMatrix(net.minecraft.client.renderer.rendertype.RenderType layer) {
		return ((kite.ultimateentityrenderer.client.mixin.RenderSetupAccessor) (Object)
				((kite.ultimateentityrenderer.client.mixin.RenderTypeAccessor) (Object) layer).dro$setup()).dro$textureTransform().createMatrix();
	}
	//?}
	//? if >=26.2 && <26.3 {
	/*public static net.minecraft.client.renderer.rendertype.RenderType glintPass() {
		return net.minecraft.client.renderer.rendertype.RenderTypes.glint();
	}

	public static net.minecraft.client.renderer.rendertype.RenderType armorGlintPass() {
		return net.minecraft.client.renderer.rendertype.RenderTypes.armorEntityGlint();
	}

	static org.joml.Matrix4f textureMatrix(net.minecraft.client.renderer.rendertype.RenderType layer) {
		return ((kite.ultimateentityrenderer.client.mixin.RenderSetupAccessor) (Object)
				((kite.ultimateentityrenderer.client.mixin.RenderTypeAccessor) (Object) layer).dro$setup()).dro$textureTransform().createMatrix();
	}
	*///?}
	//? if >=1.21.11 && <26.2 {
	/*public static net.minecraft.client.renderer.rendertype.RenderType glintPass() {
		return net.minecraft.client.renderer.rendertype.RenderTypes.glint();
	}

	public static net.minecraft.client.renderer.rendertype.RenderType armorGlintPass() {
		return net.minecraft.client.renderer.rendertype.RenderTypes.armorEntityGlint();
	}

	static org.joml.Matrix4f textureMatrix(net.minecraft.client.renderer.rendertype.RenderType layer) {
		return ((kite.ultimateentityrenderer.client.mixin.RenderSetupAccessor) (Object)
				((kite.ultimateentityrenderer.client.mixin.RenderTypeAccessor) (Object) layer).dro$setup()).dro$textureTransform().getMatrix();
	}
	*///?}
	//? if >=1.21 && <1.21.11 {
	/*public static net.minecraft.client.renderer.RenderType glintPass() {
		return net.minecraft.client.renderer.RenderType.glint();
	}

	public static net.minecraft.client.renderer.RenderType armorGlintPass() {
		return net.minecraft.client.renderer.RenderType.armorEntityGlint();
	}

	// No transform object to ask: the layer's own setup writes the matrix, and is undone at once.
	static org.joml.Matrix4f textureMatrix(net.minecraft.client.renderer.RenderType layer) {
		layer.setupRenderState();
		org.joml.Matrix4f matrix = new org.joml.Matrix4f(RenderSystem.getTextureMatrix());
		layer.clearRenderState();
		return matrix;
	}
	*///?}

	/** Everything a pass needs once, before the first draw: transforms, samplers, quad indices. */
	public static void beginDraw(RenderPass pass, Object transforms, GpuTextureView overlay, GpuTextureView lightmap, GpuSampler clamp, int maxIndexCount) {
		//? if >=1.21.6 {
		plainTransforms = transforms;
		boundTransforms = transforms;
		//?}
		//? if >=1.21.6 {
		//? if >=26.2 {
		pass.setUniform("DynamicTransforms", (GpuBufferSlice) transforms);
		var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
		//?} else {
		/*pass.setUniform("DynamicTransforms", (com.mojang.blaze3d.buffers.GpuBufferSlice) transforms);
		var indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
		*///?}
		bindTexture(pass, "Sampler1", overlay, clamp);
		bindTexture(pass, "Sampler2", lightmap, clamp);
		pass.setIndexBuffer(indices.getBuffer(maxIndexCount), indices.type());
		//?} else {
		/*GlBackend.begin(overlay, lightmap);
		*///?}
	}

	public static void endDraw(RenderPass pass) {
		//? if >=26.2 {
		// Vanilla's later draws bind only slot 0; do not leave ours behind it.
		pass.setVertexBuffer(1, null);
		//?} else if <1.21.6 {
		/*GlBackend.end();
		*///?}
	}

	public static void bindTexture(RenderPass pass, String name, GpuTextureView view, GpuSampler sampler) {
		//? if >=26.3 {
		pass.setUniform(name, view, sampler);
		//?} else if >=1.21.11 {
		/*pass.bindTexture(name, view, sampler);
		*///?} else if >=1.21.6 {
		/*// The texture carries its own filter on these versions; there is no sampler to bind.
		pass.bindSampler(name, view);
		*///?} else {
		/*GlBackend.bind(name.charAt(7) - '0', view);
		*///?}
	}

	// ------------------------------------------------------------------ instance records

	/** One frame's instance records, uploaded, and what is needed to bind each mesh's share. */
	public static final class InstanceSet {
		//? if >=26.2 {
		final List<GpuBufferSlice> slices;

		InstanceSet(List<GpuBufferSlice> slices) {
			this.slices = slices;
		}
		//?} else if >=1.21.6 {
		/*final GpuBuffer buffer;
		// First block of each mesh, in the one buffer; a mesh with more instances than a block holds uses several.
		final int[] firstBlock;

		InstanceSet(GpuBuffer buffer, int[] firstBlock) {
			this.buffer = buffer;
			this.firstBlock = firstBlock;
		}
		*///?} else {
		/*// Nothing is uploaded ahead of the draw on 1.21.5: each mesh writes its own instance buffer.
		InstanceSet() {
		}
		*///?}
	}

	//? if <26.2 && >=1.21.6 {
	/*// A uniform block holds this much; the GL minimum for a uniform buffer is 16 KiB, which is what is assumed.
	static final int BLOCK_BYTES = 16384;
	// Instances per block; the vertex shader declares its array from the same number.
	public static final int INSTANCES_PER_DRAW = BLOCK_BYTES / DisplayVertexFormat.INSTANCE_STRIDE;

	private static GpuBuffer previousFrameBuffer;
	*///?}

	/** Uploads one record buffer per mesh, in order. */
	public static InstanceSet uploadInstances(List<ByteBuffer> data) {
		//? if >=26.2 {
		return new InstanceSet(RenderSystem.getDevice().createCommandEncoder().transientMemory().multiUploadGpu(data, 16, GpuBuffer.USAGE_VERTEX));
		//?} else if >=1.21.11 {
		/*// ponytail: one buffer is created and written per frame; a persistent growing buffer would
		// avoid the allocation. Last frame's is closed here, when the GPU is certainly done with it.
		if (previousFrameBuffer != null) previousFrameBuffer.close();

		int[] firstBlock = new int[data.size()];
		int blocks = 0;
		for (int i = 0; i < data.size(); i++) {
			firstBlock[i] = blocks;
			int instances = data.get(i).remaining() / DisplayVertexFormat.INSTANCE_STRIDE;
			blocks += (instances + INSTANCES_PER_DRAW - 1) / INSTANCES_PER_DRAW;
		}

		GpuBuffer buffer = RenderSystem.getDevice().createBuffer(
				() -> "Display instances", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, (long) Math.max(blocks, 1) * BLOCK_BYTES);
		var encoder = RenderSystem.getDevice().createCommandEncoder();
		for (int i = 0; i < data.size(); i++) {
			ByteBuffer source = data.get(i);
			int instances = source.remaining() / DisplayVertexFormat.INSTANCE_STRIDE;
			for (int done = 0, block = 0; done < instances; done += INSTANCES_PER_DRAW, block++) {
				int count = Math.min(INSTANCES_PER_DRAW, instances - done);
				ByteBuffer part = source.duplicate();
				part.position(source.position() + done * DisplayVertexFormat.INSTANCE_STRIDE);
				part.limit(part.position() + count * DisplayVertexFormat.INSTANCE_STRIDE);
				encoder.writeToBuffer(buffer.slice((long) (firstBlock[i] + block) * BLOCK_BYTES, (long) count * DisplayVertexFormat.INSTANCE_STRIDE), part);
			}
		}
		previousFrameBuffer = buffer;
		return new InstanceSet(buffer, firstBlock);
		*///?} else if >=1.21.6 {
		/*// ponytail: one buffer is created and written per frame; a persistent growing buffer would
		// avoid the allocation. Last frame's is closed here, when the GPU is certainly done with it.
		if (previousFrameBuffer != null) previousFrameBuffer.close();

		int[] firstBlock = new int[data.size()];
		int blocks = 0;
		for (int i = 0; i < data.size(); i++) {
			firstBlock[i] = blocks;
			int instances = data.get(i).remaining() / DisplayVertexFormat.INSTANCE_STRIDE;
			blocks += (instances + INSTANCES_PER_DRAW - 1) / INSTANCES_PER_DRAW;
		}

		GpuBuffer buffer = RenderSystem.getDevice().createBuffer(
				() -> "Display instances", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, Math.max(blocks, 1) * BLOCK_BYTES);
		var encoder = RenderSystem.getDevice().createCommandEncoder();
		for (int i = 0; i < data.size(); i++) {
			ByteBuffer source = data.get(i);
			int instances = source.remaining() / DisplayVertexFormat.INSTANCE_STRIDE;
			for (int done = 0, block = 0; done < instances; done += INSTANCES_PER_DRAW, block++) {
				int count = Math.min(INSTANCES_PER_DRAW, instances - done);
				ByteBuffer part = source.duplicate();
				part.position(source.position() + done * DisplayVertexFormat.INSTANCE_STRIDE);
				part.limit(part.position() + count * DisplayVertexFormat.INSTANCE_STRIDE);
				encoder.writeToBuffer(buffer.slice((firstBlock[i] + block) * BLOCK_BYTES, count * DisplayVertexFormat.INSTANCE_STRIDE), part);
			}
		}
		previousFrameBuffer = buffer;
		return new InstanceSet(buffer, firstBlock);
		*///?} else {
		/*return new InstanceSet();
		*///?}
	}

	/** Binds mesh {@code i}'s vertices and records, and issues the draw (several on 26.1 when it has many instances). */
	public static void drawMesh(RenderPass pass, InstanceSet set, int i, InstancedMesh mesh) {
		//? if >=1.21.6 {
		//? if <26.2 {
		/*GpuBuffer vertexBuffer = mesh.vertexBuffer();
		*///?}
		int indexCount = mesh.indexCount();
		int instanceCount = mesh.instanceCount();
		//?}
		//? if >=26.2 {
		pass.setVertexBuffer(0, mesh.vertexSlice());
		pass.setVertexBuffer(1, set.slices.get(i));
		pass.drawIndexed(indexCount, instanceCount, 0, 0, 0);
		//?} else if >=1.21.11 {
		/*pass.setVertexBuffer(0, vertexBuffer);
		for (int done = 0, block = 0; done < instanceCount; done += INSTANCES_PER_DRAW, block++) {
			int count = Math.min(INSTANCES_PER_DRAW, instanceCount - done);
			pass.setUniform("InstanceData", set.buffer.slice((long) (set.firstBlock[i] + block) * BLOCK_BYTES, BLOCK_BYTES));
			pass.drawIndexed(0, 0, indexCount, count);
		}
		*///?} else if >=1.21.6 {
		/*pass.setVertexBuffer(0, vertexBuffer);
		for (int done = 0, block = 0; done < instanceCount; done += INSTANCES_PER_DRAW, block++) {
			int count = Math.min(INSTANCES_PER_DRAW, instanceCount - done);
			pass.setUniform("InstanceData", set.buffer.slice((set.firstBlock[i] + block) * BLOCK_BYTES, BLOCK_BYTES));
			pass.drawIndexed(0, 0, indexCount, count);
		}
		*///?} else {
		/*mesh.draw();
		*///?}
	}

	//? if <26.2 && >=1.21.6 {
	/*private static GpuBuffer previousSortedBuffer;

	// The sorted records, as one uniform buffer with a whole block of slack so the last run can bind one.
	static GpuBuffer uploadBlocks(ByteBuffer records) {
		if (previousSortedBuffer != null) previousSortedBuffer.close();
		previousSortedBuffer = RenderSystem.getDevice().createBuffer(
				() -> "Sorted display instances", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, records.remaining() + BLOCK_BYTES);
		RenderSystem.getDevice().createCommandEncoder().writeToBuffer(previousSortedBuffer.slice(0, records.remaining()), records);
		return previousSortedBuffer;
	}
	*///?}

	//? if <26.3 && >=26.2 {
	/*// A pass on a layer's own output target, with the default uniforms, as vanilla opens one.
	static RenderPass openPass(com.mojang.blaze3d.pipeline.RenderTarget target) {
		GpuTextureView color = RenderSystem.outputColorTextureOverride != null
				? RenderSystem.outputColorTextureOverride
				: target.getColorTextureView();
		RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Display instancing, translucent",
				color, java.util.Optional.empty(), target.getDepthTextureView(), java.util.OptionalDouble.empty());
		RenderSystem.bindDefaultUniforms(pass);
		return pass;
	}
	*///?} else if <26.2 && >=26.1 {
	/*// A pass on a layer's own output target, with the default uniforms, as vanilla opens one.
	static RenderPass openPass(com.mojang.blaze3d.pipeline.RenderTarget target) {
		GpuTextureView color = RenderSystem.outputColorTextureOverride != null
				? RenderSystem.outputColorTextureOverride
				: target.getColorTextureView();
		RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Display instancing, translucent",
				color, java.util.OptionalInt.empty(), target.getDepthTextureView(), java.util.OptionalDouble.empty());
		RenderSystem.bindDefaultUniforms(pass);
		return pass;
	}
	*///?}

	// ------------------------------------------------------------------ texture views and the main pass

	/** The sampler a texture is read with. */
	//? if >=26.4 {
	/*public static GpuSampler samplerOf(net.minecraft.client.renderer.texture.TextureHandle texture) {
		return texture.sampler();
	}
	*///?} else if >=1.21.11 {
	public static GpuSampler samplerOf(net.minecraft.client.renderer.texture.AbstractTexture texture) {
		return texture.getSampler();
	}
	//?} else {
	/*public static GpuSampler samplerOf(net.minecraft.client.renderer.texture.AbstractTexture texture) {
		return null;
	}
	*///?}

	/** The view a layer's texture is bound through. */
	//? if >=26.4 {
	/*public static GpuTextureView viewOf(net.minecraft.client.renderer.texture.TextureHandle texture) {
	*///?} else {
	public static GpuTextureView viewOf(net.minecraft.client.renderer.texture.AbstractTexture texture) {
	//?}
		//? if >=26.4 {
		/*return texture.textureView();
		*///?} else if >=1.21.6 {
		return texture.getTextureView();
		//?} else if >=1.21.5 {
		/*return GpuTextureView.of(texture.getTexture());
		*///?} else {
		/*return GpuTextureView.of(texture.getId());
		*///?}
	}

	/** The world lightmap, or null when there is none yet. */
	public static GpuTextureView lightmapView(net.minecraft.client.Minecraft client) {
		//? if >=26.1 {
		return client.gameRenderer.levelLightmap();
		//?} else if >=1.21.6 {
		/*return client.gameRenderer.lightTexture().getTextureView();
		*///?} else if >=1.21.5 {
		/*return GpuTextureView.of(client.gameRenderer.lightTexture().getTarget());
		*///?} else {
		/*return GpuTextureView.of(GlConv.lightmapId(client));
		*///?}
	}

	/** The overlay texture, or null when there is none yet. */
	public static GpuTextureView overlayView(net.minecraft.client.Minecraft client) {
		//? if >=1.21.11 {
		return client.gameRenderer.overlayTexture().getTextureView();
		//?} else if >=1.21.6 {
		/*return ((kite.ultimateentityrenderer.client.mixin.OverlayTextureAccessor) (Object) client.gameRenderer.overlayTexture()).dro$texture().getTextureView();
		*///?} else if >=1.21.5 {
		/*return GpuTextureView.of(((kite.ultimateentityrenderer.client.mixin.OverlayTextureAccessor) (Object) client.gameRenderer.overlayTexture()).dro$texture().getTexture());
		*///?} else {
		/*return GpuTextureView.of(((kite.ultimateentityrenderer.client.mixin.OverlayTextureAccessor) (Object) client.gameRenderer.overlayTexture()).dro$texture().getId());
		*///?}
	}

	/**
	 * Opens a pass on the main render target with the default uniforms and draws the collected instances
	 * into it. For the versions that do not draw from inside a pass of the game's own (1.21.6 to 1.21.11).
	 */
	public static void drawOnMainTarget() {
		//? if <26.1 && >=1.21.6 {
		/*// The GUI renders its item icons through the same feature dispatcher, into a texture of its own.
		if (RenderSystem.outputColorTextureOverride != null) return;
		*///?}
		DisplayInstancing.prepare();
		//? if >=26.1 {
		throw new UnsupportedOperationException("these versions draw from inside the world pass");
		//?} else if >=1.21.6 {
		/*com.mojang.blaze3d.pipeline.RenderTarget target = net.minecraft.client.Minecraft.getInstance().getMainRenderTarget();
		GpuTextureView color = target.getColorTextureView();
		try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
				() -> "Display instancing", color, java.util.OptionalInt.empty(), target.getDepthTextureView(), java.util.OptionalDouble.empty())) {
			RenderSystem.bindDefaultUniforms(pass);
			DisplayInstancing.draw(pass);
		}
		*///?} else if >=1.21.5 {
		/*// The pass only attaches the main target and sets the viewport; the draw inside it is raw GL.
		com.mojang.blaze3d.pipeline.RenderTarget target = net.minecraft.client.Minecraft.getInstance().getMainRenderTarget();
		com.mojang.blaze3d.textures.GpuTexture color = target.getColorTexture();
		try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
				color, java.util.OptionalInt.empty(), target.getDepthTexture(), java.util.OptionalDouble.empty())) {
			DisplayInstancing.draw(pass);
		}
		*///?} else {
		/*// No pass API: the end of renderEntities has the world's target bound, and that is where this draws.
		DisplayInstancing.draw(null);
		*///?}
	}

	// ------------------------------------------------------------------ uv mapping

	/**
	 * Applies a model submit's UV remapping to a buffer. The remapping is a {@code UvMapping} from 26.3
	 * and a sprite before; the instancing code carries it as an Object and compares it by identity.
	 */
	public static VertexConsumer wrapUv(VertexConsumer buffer, Object uvMapping) {
		if (uvMapping == null) return buffer;
		//? if >=26.3 {
		return ((UvMapping) uvMapping).wrap(buffer);
		//?} else {
		/*return new SpriteCoordinateExpander(buffer, (TextureAtlasSprite) uvMapping);
		*///?}
	}
}
//?}
