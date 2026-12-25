package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21 {

//? if >=26.3 {
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
//? if >=26.4 {
/*import com.mojang.blaze3d.pipeline.RenderPipeline;
*///?} else {
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
//?}
import net.minecraft.client.renderer.BindGroupLayouts;
//?} else if >=26.2 {
/*import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.BindGroupLayouts;
*///?} else if >=1.21.5 {
/*import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.VertexFormat;
*///?}
//? if >=1.21.5 {
//? if >=26.4 {
/*import net.minecraft.client.renderer.pipeline.RenderPipelines;
*///?} else {
import net.minecraft.client.renderer.RenderPipelines;
//?}
//?}
//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;

/**
 * Pipelines for the instanced draw, one per distinct combination of raster state and shader switches.
 *
 * <p>They are never registered with {@link RenderPipelines}: a registered pipeline that fails to
 * compile aborts the resource reload, while an unregistered one is compiled on first use by the
 * render system's fallback cache and a failure there is only a null. The cache is keyed on our own
 * record so the same {@code RenderPipeline} object is handed back every time, which is what that
 * cache is keyed on in turn.
 */
public final class DisplayPipelines {
	private static final Logger LOGGER = LoggerFactory.getLogger("kfc-ultimate-entity-renderer/pipelines");
	// 26.3 imports vanilla's includes with #include; before that the syntax is #moj_import and the includes
	// differ, so the older versions use a variant that imports nothing (display_instanced_legacy).
	//? if >=26.3 {
	private static final String SHADER_NAME = "display_instanced";
	//?} else {
	/*private static final String SHADER_NAME = "display_instanced_legacy";
	*///?}
	//? if >=1.21.11 {
	private static final Identifier SHADER = Identifier.fromNamespaceAndPath("kfc-ultimate-entity-renderer", SHADER_NAME);
	//?} else {
	/*private static final ResourceLocation SHADER = ResourceLocation.fromNamespaceAndPath("kfc-ultimate-entity-renderer", SHADER_NAME);
	*///?}

	public static final DisplayPipelines INSTANCE = new DisplayPipelines();

	private final Map<RenderLayerInfo.PipelineKey, RenderPipeline> pipelines = new HashMap<>();
	/** One handle per pipeline, so draws can be grouped by comparing handles. */
	private final Map<RenderPipeline, RenderCompat.PipelineHandle> handles = new java.util.IdentityHashMap<>();
	private final Map<RenderLayerInfo.PipelineKey, RenderCompat.PipelineHandle> glHandles = new HashMap<>();
	private int created;

	//? if >=26.3 {
	private final Map<RenderLayerInfo.PipelineKey, RenderPipeline[]> oitPipelines = new HashMap<>();

	/**
	 * The three Improved Transparency variants of a layer, in {@code OitStage} order, built as vanilla builds its
	 * item and entity ones: the stage's snippet brings the targets, blending and depth test.
	 *
	 * @return null when one of them does not compile
	 */
	public RenderCompat.PipelineHandle[] oit(RenderLayerInfo info) {
		RenderPipeline[] stages = oitPipelines.computeIfAbsent(info.pipelineKey(), key -> new RenderPipeline[] {
				buildOit(key, RenderPipelines.OIT_DEPTH_BOUNDS_SNIPPET, false),
				buildOit(key, RenderPipelines.OIT_TRANSMITTANCE_SNIPPET, false),
				buildOit(key, RenderPipelines.OIT_ACCUMULATE_SNIPPET, true)});
		RenderCompat.PipelineHandle[] compiled = new RenderCompat.PipelineHandle[stages.length];
		try {
			for (int i = 0; i < stages.length; i++) {
				compiled[i] = handles.get(stages[i]);
				if (compiled[i] != null) continue;
				//? if >=26.4 {
				/*compiled[i] = RenderCompat.compile(stages[i], net.minecraft.client.renderer.oit.OitStage.values()[i].subpass());
				*///?} else {
				compiled[i] = RenderCompat.compile(stages[i]);
				//?}
				if (compiled[i] == null) return null;
				handles.put(stages[i], compiled[i]);
			}
		} catch (RuntimeException e) {
			LOGGER.error("Could not compile an Improved Transparency display pipeline", e);
			return null;
		}
		return compiled;
	}

	private RenderPipeline buildOit(RenderLayerInfo.PipelineKey key, RenderPipeline.Snippet stage, boolean shaded) {
		RenderPipeline.Builder builder = RenderPipeline.builder(stage)
				.withLocation(Identifier.fromNamespaceAndPath("kfc-ultimate-entity-renderer", "pipeline/display_instanced_oit_" + created++))
				.withVertexShader(SHADER)
				.withFragmentShader(SHADER)
				.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
				.withBindGroupLayout(BindGroupLayouts.FOG)
				.withBindGroupLayout(BindGroupLayouts.LIGHTING)
				.withBindGroupLayout(shaded ? BindGroupLayouts.SAMPLER0_SAMPLER1_SAMPLER2 : BindGroupLayouts.SAMPLER0)
				.withVertexBinding(0, DisplayVertexFormat.VERTEX)
				.withVertexBinding(1, DisplayVertexFormat.INSTANCE)
				.withPrimitiveTopology(PrimitiveTopology.QUADS)
				.withCull(key.cull());
		defines(builder, key);
		// As vanilla's item glint: only the colour pass adds it.
		if (shaded && key.glint()) builder.withBindGroupLayout(BindGroupLayouts.GLINT_SAMPLER).withShaderDefine("GLINT");
		return builder.build();
	}
	//?}

	/**
	 * @return the compiled pipeline for this layer, or null when it does not compile. Compiles on the
	 * calling thread the first time a combination is seen, so callers do this at mesh build time and
	 * not inside a render pass.
	 */
	public RenderCompat.PipelineHandle get(RenderLayerInfo info) {
		RenderLayerInfo.PipelineKey key = info.pipelineKey();
		//? if >=1.21.6 {
		RenderPipeline pipeline = pipelines.computeIfAbsent(key, this::build);
		try {
			RenderCompat.PipelineHandle known = handles.get(pipeline);
			if (known != null) return known;
			//? if >=26.4 {
			/*// Vanilla's see-through pass, where these are drawn, has no depth attachment.
			RenderCompat.PipelineHandle handle = info.seeThrough()
					? RenderCompat.compile(pipeline, net.minecraft.client.renderer.RenderPassLayouts.COLOR_ONLY.subpass(0))
					: RenderCompat.compile(pipeline);
			*///?} else {
			RenderCompat.PipelineHandle handle = RenderCompat.compile(pipeline);
			//?}
			if (handle != null) handles.put(pipeline, handle);
			return handle;
		} catch (RuntimeException e) {
			LOGGER.error("Could not compile display pipeline {}", pipeline, e);
			return null;
		}
		//?} else {
		/*// 1.21.5 draws with raw GL: the "pipeline" is a program plus the raster state to apply.
		RenderCompat.PipelineHandle known = glHandles.get(key);
		if (known != null) return known;
		RenderCompat.PipelineHandle handle = RenderCompat.compile(key);
		if (handle != null) glHandles.put(key, handle);
		return handle;
		*///?}
	}

	private RenderPipeline build(RenderLayerInfo.PipelineKey key) {
		//? if >=1.21.6 {
		//? if >=26.4 {
		/*RenderPipeline.Builder builder = RenderPipeline.builder()
				.withBindGroupLayout(BindGroupLayouts.GLOBALS)
				.withBindGroupLayout(BindGroupLayouts.PROJECTION)
				.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
				.withBindGroupLayout(BindGroupLayouts.FOG)
				.withBindGroupLayout(BindGroupLayouts.LIGHTING)
		*///?} else {
		RenderPipeline.Builder builder = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_LIGHT_DIR_SNIPPET)
		//?}
				//? if >=1.21.11 {
				.withLocation(Identifier.fromNamespaceAndPath("kfc-ultimate-entity-renderer", "pipeline/display_instanced_" + created++))
				//?} else {
				/*.withLocation(ResourceLocation.fromNamespaceAndPath("kfc-ultimate-entity-renderer", "pipeline/display_instanced_" + created++))
				*///?}
				.withVertexShader(SHADER)
				.withFragmentShader(SHADER)
				//? if >=26.2 {
				.withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER1_SAMPLER2)
				.withVertexBinding(0, DisplayVertexFormat.VERTEX)
				.withVertexBinding(1, DisplayVertexFormat.INSTANCE)
				.withPrimitiveTopology(PrimitiveTopology.QUADS)
				//?} else {
				/*.withSampler("Sampler0")
				.withSampler("Sampler1")
				.withSampler("Sampler2")
				// The per-instance records: one uniform block indexed by the instance number.
				.withUniform("InstanceData", UniformType.UNIFORM_BUFFER)
				.withShaderDefine("INSTANCE_UBO")
				.withShaderDefine("INSTANCES_PER_DRAW", RenderCompat.INSTANCES_PER_DRAW)
				.withVertexFormat(DisplayVertexFormat.VERTEX, VertexFormat.Mode.QUADS)
				*///?}
				.withCull(key.cull());
		// Blend, depth test, write masks and bias are whatever the vanilla layer's pipeline says.
		builder = RenderCompat.applyRaster(builder, key.colorTarget(), key.depth());
		defines(builder, key);
		//? if >=26.3 {
		if (key.glint()) builder.withBindGroupLayout(BindGroupLayouts.GLINT_SAMPLER).withShaderDefine("GLINT");
		//?} else if >=26.2 {
		/*// The base snippet already binds Globals here.
		if (key.glint()) builder.withShaderDefine("GLINT_PASS");
		*///?} else if >=1.21.6 {
		/*if (key.glint()) builder.withUniform("Globals", UniformType.UNIFORM_BUFFER).withShaderDefine("GLINT_PASS");
		*///?}
		//? if >=1.21.6 && <1.21.11 {
		/*// Globals had no camera position before 1.21.11.
		if (key.glint()) builder.withShaderDefine("OLD_GLOBALS");
		*///?}
		//? if <26.1 {
		/*// Before 26.1 the entity shader reads the lightmap with texelFetch(UV2 / 16), not sample_lightmap.
		builder.withShaderDefine("OLD_LIGHTMAP");
		*///?}
		return builder.build();
		//?} else {
		/*return null;
		*///?}
	}

	//? if >=1.21.6 {
	private static void defines(RenderPipeline.Builder builder, RenderLayerInfo.PipelineKey key) {
		if (key.alphaCutout() > 0.0F) builder.withShaderDefine("ALPHA_CUTOUT", key.alphaCutout());
		if (key.alphaCutoutAfterTint()) builder.withShaderDefine("ALPHA_CUTOUT_AFTER_TINT");
		if (key.intensityTexture()) builder.withShaderDefine("INTENSITY_TEXTURE");
		if (!key.textured()) builder.withShaderDefine("NO_TEXTURE");
		if (key.cardinalLighting()) builder.withShaderDefine("CARDINAL_LIGHTING");
		if (key.emissive()) builder.withShaderDefine("EMISSIVE");
		if (key.noOverlay()) builder.withShaderDefine("NO_OVERLAY");
		if (key.perFaceLighting()) builder.withShaderDefine("PER_FACE_LIGHTING");
		if (key.scroll()) builder.withShaderDefine("SCROLL");
	}
	//?}

	/**
	 * A resource reload recompiles the device's pipelines and deletes the old ones, so the handles kept from
	 * before point at GL programs and vertex arrays that no longer exist (a server resource pack applied
	 * in-world was enough: thousands of GL errors per frame, and a driver crash on some NVIDIA drivers).
	 * The {@code RenderPipeline} descriptions stay; the next {@link #get} compiles them again.
	 */
	public void forgetCompiled() {
		handles.clear();
	}

	public int size() {
		return pipelines.size();
	}
}
//?}
