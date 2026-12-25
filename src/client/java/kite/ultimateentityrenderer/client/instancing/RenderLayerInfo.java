package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21 {

//? if >=26.3 {
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
//? if >=26.4 {
/*import com.mojang.blaze3d.pipeline.RenderPipeline;
*///?} else {
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
//?}
import com.mojang.renderpearl.api.textures.GpuSampler;
//?} else if >=26.1 {
/*import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.textures.GpuSampler;
*///?} else if >=1.21.11 {
/*import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.textures.GpuSampler;
import kite.ultimateentityrenderer.client.instancing.Raster.ColorTargetState;
import kite.ultimateentityrenderer.client.instancing.Raster.CompareOp;
import kite.ultimateentityrenderer.client.instancing.Raster.DepthStencilState;
*///?} else if >=1.21.5 {
/*import com.mojang.blaze3d.pipeline.RenderPipeline;
import kite.ultimateentityrenderer.client.instancing.Raster.ColorTargetState;
import kite.ultimateentityrenderer.client.instancing.Raster.CompareOp;
import kite.ultimateentityrenderer.client.instancing.Raster.DepthStencilState;
*///?} else {
/*import kite.ultimateentityrenderer.client.instancing.Raster.ColorTargetState;
import kite.ultimateentityrenderer.client.instancing.Raster.CompareOp;
import kite.ultimateentityrenderer.client.instancing.Raster.DepthStencilState;
*///?}
import kite.ultimateentityrenderer.client.DroConfig;
import kite.ultimateentityrenderer.client.mixin.RenderTypeAccessor;
//? if >=1.21.11 {
import kite.ultimateentityrenderer.client.mixin.RenderSetupAccessor;
import kite.ultimateentityrenderer.client.mixin.TextureBindingAccessor;
//?} else {
/*import kite.ultimateentityrenderer.client.mixin.CompositeStateAccessor;
import kite.ultimateentityrenderer.client.mixin.EmptyTextureShardAccessor;
*///?}
import net.minecraft.client.Minecraft;
//? if >=1.21.11 {
import net.minecraft.client.renderer.rendertype.RenderType;
//?} else {
/*import net.minecraft.client.renderer.RenderType;
*///?}
//? if >=26.4 {
/*import net.minecraft.client.renderer.texture.TextureHandle;
*///?} else {
import net.minecraft.client.renderer.texture.AbstractTexture;
//?}
//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Everything the instanced draw needs to know about a captured {@code RenderType}, resolved once
 * per layer and then reused: which texture to bind, what alpha threshold to discard at, and the
 * blend and depth state to draw with.
 *
 * <p>A layer we cannot fully describe is reported as unsupported, and the meshes that use it fall
 * back to the vanilla path rather than being drawn wrong.
 *
 * <p>Compared to 1.21.5 there is no texture-filter bookkeeping any more: a texture now carries its
 * own sampler, which is bound alongside it, so nothing has to be written onto the texture object.
 */
public record RenderLayerInfo(
		RenderType layer,
		//? if >=1.21.11 {
		Identifier textureId,
		//?} else {
		/*ResourceLocation textureId,
		*///?}
		float alphaCutout,
		boolean alphaCutoutAfterTint,
		boolean intensityTexture,
		boolean cull,
		boolean cardinalLighting,
		ColorTargetState colorTarget,
		DepthStencilState depth,
		boolean background,
		boolean emissive,
		boolean noOverlay,
		boolean perFaceLighting,
		java.util.function.Supplier<GpuSampler> samplerOverride,
		// Enchant glint drawn by the layer's own shader (26.3); null for every other layer.
		Glint glint,
		// The texture scrolls (energy swirl, breeze wind): each instance carries the offset where its overlay would go.
		boolean scroll,
		// Glyph and see-through text layers; kept because every sorted instance asks, every frame.
		boolean isTextLayer) {

	/** What a glint layer adds: its scrolling texture matrix, rebuilt every frame, and the glint texture. */
	public record Glint(
			Object transform,
			java.util.function.Supplier<org.joml.Matrix4f> matrix,
			//? if >=26.4 {
			/*java.util.function.Supplier<TextureHandle> texture) {
			*///?} else {
			java.util.function.Supplier<AbstractTexture> texture) {
			//?}
	}

	private static final String SAMPLER0 = "Sampler0";

	private static final Set<String> GLINT_SHADERS = Set.of("core/glint", "core/rendertype_glint", "core/rendertype_armor_entity_glint");

	public static Optional<RenderLayerInfo> resolve(RenderType layer) {
		return resolve(layer, false);
	}

	/** @param background the text background quad: same layer as underlines, tinted on its own. */
	public static Optional<RenderLayerInfo> resolve(RenderType layer, boolean background) {
		// A layer with no texture is legitimate - the text background quad is one - so it is carried
		// as a null identifier and the shader is told to skip the sample rather than the whole mesh
		// being rejected.
		//? if >=1.21.11 {
		Identifier texture = textureOf(layer).orElse(null);
		//?} else {
		/*ResourceLocation texture = textureOf(layer).orElse(null);
		*///?}

		if (texture == null && !DroConfig.get().instancing.untexturedLayers) {
			return Optional.empty();
		}

		RenderPipeline pipeline;
		try {
			pipeline = pipelineOf(layer);
		} catch (Throwable ignored) {
			return Optional.empty();
		}

		// Our shader is a copy of vanilla's: a pack that replaces the layer's own shader would be applied to
		// the vanilla draw only, so the same display would look different depending on the path it takes.
		if (shaderOverridden(shaderPath(pipeline, true)) || shaderOverridden(shaderPath(pipeline, false))) {
			return Optional.empty();
		}
		// Before 26.3 our shader carries copies of these helpers instead of including them, so the same applies.
		//? if <26.3 {
		/*if (shaderOverridden("include/fog") || shaderOverridden("include/light")) {
			return Optional.empty();
		}
		*///?}

		// Raster state is taken from the layer's own pipeline and handed to ours unchanged, so
		// reverse-Z, blend functions and depth bias are whatever vanilla says rather than a copy of it.
		ColorTargetState color = RenderCompat.firstColorTarget(pipeline);
		if (color == null) color = ColorTargetState.DEFAULT;
		DepthStencilState depth = RenderCompat.depthState(pipeline);

		// The energy swirl adds its colour, and vanilla sorts its quads farthest first so that every one lands. An
		// instanced mesh keeps its quad order, so a front face writing depth would hide the faces behind it.
		boolean scroll = scrolls(layer);
		if (scroll && depth != null && hasFlag(pipeline, "EMISSIVE")) depth = RenderCompat.noDepthWrite(depth);

		Glint glint = null;
		//? if <26.3 {
		/*// core/glint; named per layer on 1.21.4 and older
		if (GLINT_SHADERS.contains(shaderPath(pipeline, true))) {
			// Only an item's or armour's own second pass. Others lie over geometry that stays vanilla.
			if (layer != RenderCompat.glintPass() && layer != RenderCompat.armorGlintPass()) return Optional.empty();
			glint = new Glint(layer, () -> RenderCompat.textureMatrix(layer), null);
			// loaded now: with everything glinting instanced vanilla never loads it, and the draw is too late to upload
			if (texture != null) net.minecraft.client.Minecraft.getInstance().getTextureManager().getTexture(texture);
		}
		*///?}
		//? if >=26.3 {
		// A pass over geometry drawn before it (a patterned shield's glint): it needs that exact depth, which
		// nothing orders for us. The item it belongs to stays vanilla as a whole.
		if (depth != null && depth.depthTest() == CompareOp.EQUAL) return Optional.empty();
		if (hasFlag(pipeline, "GLINT")) {
			// The special form (a compass's or clock's flat glint) reads another vertex attribute.
			if (hasFlag(pipeline, "GLINT_SPECIAL")) return Optional.empty();
			glint = glintOf(layer);
			if (glint == null) return Optional.empty();
		}
		//?}

		//? if >=26.4 {
		/*// Textures load on first use from 26.4 on, and the upload is refused once vanilla's pass is open: load it now.
		if (texture != null) net.minecraft.client.Minecraft.getInstance().getTextureManager().getTexture(texture);
		*///?}

		RenderLayerInfo info = new RenderLayerInfo(
				layer,
				texture,
				alphaCutoutOf(pipeline),
				alphaCutoutAfterTintOf(pipeline),
				isIntensityShader(pipeline),
				pipeline.isCull(),
				cardinalLightingOf(pipeline),
				color,
				depth,
				background,
				hasFlag(pipeline, "EMISSIVE"),
				hasFlag(pipeline, "NO_OVERLAY") || shaderPath(pipeline, true).equals(ITEM_ENTITY_SHADER),
				hasFlag(pipeline, "PER_FACE_LIGHTING"),
				samplerOverrideOf(layer),
				glint,
				scroll,
				isTextShader(shaderPath(pipeline, false)));

		logOnce(info, pipeline);
		return Optional.of(info);
	}

	//? if >=26.3 {
	private static Glint glintOf(RenderType layer) {
		try {
			RenderSetupAccessor setup = (RenderSetupAccessor) (Object) ((RenderTypeAccessor) (Object) layer).dro$setup();
			Object binding = setup.dro$textures().get("GlintSampler");
			if (binding == null) return null;
			Identifier id = ((TextureBindingAccessor) binding).dro$location();
			var transform = setup.dro$textureTransform();
			// loaded now: the first load uploads, which the encoder refuses once vanilla's pass is open
			Minecraft.getInstance().getTextureManager().getTexture(id);
			return new Glint(transform, transform::createMatrix, () -> Minecraft.getInstance().getTextureManager().getTexture(id));
		} catch (Throwable ignored) {
			return null;
		}
	}
	//?}

	/** The layer's pipeline: a public method from 1.21.9, a private field before. */
	static RenderPipeline pipelineOf(RenderType layer) {
		//? if >=26.4 {
		/*return ((RenderTypeAccessor) (Object) layer).dro$pipeline();
		*///?} else if >=1.21.9 {
		return layer.pipeline();
		//?} else if >=1.21.5 {
		/*return ((RenderTypeAccessor) (Object) layer).dro$pipeline();
		*///?} else {
		/*return RenderPipeline.of(layer);
		*///?}
	}

	private static final java.util.Map<String, Boolean> OVERRIDDEN = new java.util.concurrent.ConcurrentHashMap<>();

	/** Resource reload: which packs provide which shader may have changed. */
	public static void forgetShaderOverrides() {
		OVERRIDDEN.clear();
	}

	/** @param path a shader id path such as {@code core/entity}; true when a pack other than vanilla supplies its source. */
	private static boolean shaderOverridden(String path) {
		if (path.isEmpty()) return false;
		return OVERRIDDEN.computeIfAbsent(path, p -> {
			try {
				// .vsh/.fsh from 1.21.5, a .json program definition before.
				for (String ext : new String[] {".vsh", ".fsh", ".json", ".glsl"}) {
					//? if >=1.21.11 {
					Identifier id = Identifier.fromNamespaceAndPath("minecraft", "shaders/" + p + ext);
					//?} else {
					/*ResourceLocation id = ResourceLocation.fromNamespaceAndPath("minecraft", "shaders/" + p + ext);
					*///?}
					var resource = Minecraft.getInstance().getResourceManager().getResource(id);
					if (resource.isPresent() && !"vanilla".equals(resource.get().sourcePackId())) return true;
				}
			} catch (Throwable ignored) {
				// cannot tell: instance as before
			}
			return false;
		});
	}

	private static boolean hasFlag(RenderPipeline pipeline, String flag) {
		try {
			return pipeline.getShaderDefines().flags().contains(flag);
		} catch (Throwable ignored) {
			return false;
		}
	}

	private static final Logger LOGGER = LoggerFactory.getLogger("kfc-ultimate-entity-renderer/layers");
	private static final Set<RenderType> LOGGED = Collections.newSetFromMap(new WeakHashMap<>());

	/**
	 * One line per distinct layer the instanced path ever sees. There are only a handful, and every
	 * rendering difference chased so far came down to a property read wrong off the pipeline, so
	 * having them printed removes the guesswork.
	 */
	private static void logOnce(RenderLayerInfo info, RenderPipeline pipeline) {
		if (!DroConfig.get().debug.logRenderLayers) return;
		if (!LOGGED.add(info.layer())) return;

		LOGGER.info(
				"layer {} | vert={} frag={} | texture={} | cutout={} afterTint={} intensity={}"
						+ " | cull={} color={} depth={} | cardinal={} defines={}/{}",
				info.layer(),
				shaderPath(pipeline, true),
				shaderPath(pipeline, false),
				info.textureId(),
				info.alphaCutout(),
				info.alphaCutoutAfterTint(),
				info.intensityTexture(),
				info.cull(),
				info.colorTarget(),
				info.depth(),
				info.cardinalLighting(),
				safe(() -> pipeline.getShaderDefines().values().toString()),
				safe(() -> pipeline.getShaderDefines().flags().toString()));
	}

	private static String safe(java.util.function.Supplier<String> supplier) {
		try {
			return supplier.get();
		} catch (Throwable t) {
			return "?";
		}
	}

	private static String shaderPath(RenderPipeline pipeline, boolean vertex) {
		try {
			//? if >=1.21.11 {
			Identifier id = vertex ? RenderCompat.vertexShader(pipeline) : RenderCompat.fragmentShader(pipeline);
			//?} else {
			/*ResourceLocation id = vertex ? RenderCompat.vertexShader(pipeline) : RenderCompat.fragmentShader(pipeline);
			*///?}
			return id == null ? "" : id.getPath();
		} catch (Throwable ignored) {
			return "";
		}
	}

	/**
	 * Our shader is derived from vanilla's entity shader, which multiplies in directional lighting.
	 * Layers built on other shaders - text above all - do not do that, and applying it anyway
	 * darkens them by up to 60%, which reads as the display ignoring its brightness setting.
	 *
	 * @return true only for layers whose vertex shader is one of the entity ones and that have not
	 * opted out via NO_CARDINAL_LIGHTING.
	 */
	private static boolean cardinalLightingOf(RenderPipeline pipeline) {
		try {
			String path = shaderPath(pipeline, true);

			boolean lit = false;
			for (String candidate : CARDINAL_LIT_VERTEX_SHADERS) {
				if (path.equals(candidate)) {
					lit = true;
					break;
				}
			}
			if (!lit) return false;

			// NO_CARDINAL_LIGHTING is a bare #define, so it lives in flags(), not values().
			return !pipeline.getShaderDefines().flags().contains("NO_CARDINAL_LIGHTING");
		} catch (Throwable ignored) {
			return false;
		}
	}

	/** Every vanilla vertex shader that calls {@code minecraft_mix_light}. */
	private static final String[] CARDINAL_LIT_VERTEX_SHADERS = {
			"core/entity",
			"core/rendertype_entity_decal",
			"core/rendertype_item_entity_translucent_cull",
			// Block and item displays: the block/item sheets draw with this one.
			"core/item",
			// 1.21.4 and older name the entity shaders one by one.
			"core/rendertype_entity_solid",
			"core/rendertype_entity_cutout",
			"core/rendertype_entity_cutout_no_cull",
			"core/rendertype_entity_smooth_cutout",
			"core/rendertype_entity_translucent",
			"core/rendertype_entity_translucent_cull",
			"core/rendertype_entity_no_outline",
			"core/rendertype_armor_cutout_no_cull"};

	/** A scrolling texture on a layer that leaves the overlay slot free to carry the offset. */
	static boolean scrolls(RenderType layer) {
		try {
			RenderPipeline pipeline = pipelineOf(layer);
			return hasFlag(pipeline, "APPLY_TEXTURE_MATRIX") && hasFlag(pipeline, "NO_OVERLAY");
		} catch (Throwable ignored) {
			return false;
		}
	}

	/** A glint that is a pass of its own over the geometry (before 26.3), not part of the layer's shader. */
	public boolean separateGlint() {
		return glint != null && glint.texture() == null;
	}

	/**
	 * Whether this layer is vanilla's entity shader using only switches the instanced shader reproduces:
	 * per-face lighting, no cardinal lighting, emissive (no lightmap), no overlay, cutout, armour's glint (26.3), a
	 * scrolled texture without overlay (energy swirl, breeze wind). Anything else
	 * the entity shader can be switched to - dissolve - is not reproduced, and instancing one of those would draw
	 * it wrong, so they are refused.
	 *
	 * <p>Blending is allowed. A player model is made with {@code entityTranslucent} for the sake of the
	 * skin's overlay, so refusing blended layers would refuse every player; its pixels are all but binary
	 * (the cutout discards the transparent ones), so drawing it in the blended phase, which the caller's
	 * draw order places, is very close to vanilla's order-independent result.
	 */
	public boolean isPlainEntityLayer() {
		try {
			RenderPipeline pipeline = pipelineOf(layer);
			String vertex = shaderPath(pipeline, true);
			if (!vertex.equals(shaderPath(pipeline, false)) || !isEntityShader(vertex)) {
				return false;
			}
			for (String flag : pipeline.getShaderDefines().flags()) {
				if (!flag.equals("PER_FACE_LIGHTING") && !flag.equals("NO_CARDINAL_LIGHTING")
						&& !flag.equals("EMISSIVE") && !flag.equals("NO_OVERLAY") && !flag.equals("GLINT")
						&& !(flag.equals("APPLY_TEXTURE_MATRIX") && scrolls(layer))) {
					return false;
				}
			}
			// Of the models that glint in their own shader only armour (no overlay) is taken. A patterned shield's
			// base does too, but a separate glint pass follows it, which would lose the depth it matches.
			var flags = pipeline.getShaderDefines().flags();
			if (flags.contains("GLINT") && !flags.contains("NO_OVERLAY")) return false;
			for (String name : pipeline.getShaderDefines().values().keySet()) {
				if (!name.equals("ALPHA_CUTOUT")) return false;
			}
			return true;
		} catch (Throwable ignored) {
			return false;
		}
	}

	// What a faded (invisible teammate) mob draws with before 26.1: lit, cut out after the tint, no overlay.
	private static final String ITEM_ENTITY_SHADER = "core/rendertype_item_entity_translucent_cull";

	// 1.21.5 and later have one entity shader with switches; 1.21.4 and older have one per layer family. The
	// ones that are the entity shader's cutout, translucent, solid or armour variants, or the eyes layer.
	private static boolean isEntityShader(String path) {
		if (path.equals("core/entity") || path.equals(ITEM_ENTITY_SHADER)) return true;
		//? if <1.21.5 {
		/*return path.startsWith("core/rendertype_entity_")
				&& !path.contains("decal") && !path.contains("glint") && !path.contains("alpha") && !path.contains("shadow")
				&& !path.contains("outline") || path.equals("core/rendertype_armor_cutout_no_cull") || path.equals("core/rendertype_eyes");
		*///?} else {
		return false;
		//?}
	}

	/** The render type and the shader switches it carries, for the log when a layer is refused. */
	public String describePipeline() {
		try {
			RenderPipeline pipeline = pipelineOf(layer);
			return layer + " [vertex " + shaderPath(pipeline, true)
					+ ", fragment " + shaderPath(pipeline, false)
					+ ", flags " + pipeline.getShaderDefines().flags()
					+ ", values " + pipeline.getShaderDefines().values() + "]";
		} catch (Throwable e) {
			return String.valueOf(layer);
		}
	}

	public boolean blends() {
		return colorTarget.blendFunction().isPresent();
	}

	/** Armour, eyes and the like: entity layers without a hurt overlay of their own. */
	public boolean liesOverBody() {
		return hasFlag(pipelineOf(layer), "NO_OVERLAY");
	}

	private static boolean isTextShader(String path) {
		return path.startsWith("core/rendertype_text") || path.startsWith("core/text");
	}

	public boolean depthTest() {
		return depth != null && depth.depthTest() != CompareOp.ALWAYS_PASS;
	}

	/** Text drawn through walls. It writes no depth, so the order it is drawn in is the picture. */
	public boolean seeThrough() {
		return isTextLayer() && !depthTest();
	}

	public boolean writeDepth() {
		return depth != null && depth.writeDepth();
	}

	/**
	 * Everything about this layer's draw that has to match for two meshes to be poolable as one. The
	 * texture is part of it: a draw binds exactly one, skins included.
	 */
	public int poolStateKey() {
		int key = 17;
		key = key * 31 + (textureId == null ? 0 : textureId.hashCode());
		key = key * 31 + pipelineKey().hashCode();
		key = key * 31 + (background ? 1 : 0);
		// Same texture through a different sampler is a different draw, so it must not share a mesh.
		key = key * 31 + System.identityHashCode(samplerOverride);
		if (glint != null) key = key * 31 + System.identityHashCode(glint.transform());
		return key;
	}

	/**
	 * This layer drawn without writing depth. A sorted draw orders whole meshes by distance, not quad by quad as
	 * vanilla does, so a wrongly ordered pair must still blend: with depth written, a glass drawn first hid the
	 * text background behind it for good.
	 */
	public RenderLayerInfo withoutDepthWrite() {
		if (depth == null || !depth.writeDepth()) return this;
		return new RenderLayerInfo(layer, textureId, alphaCutout, alphaCutoutAfterTint, intensityTexture, cull, cardinalLighting,
				colorTarget, RenderCompat.noDepthWrite(depth), background, emissive, noOverlay, perFaceLighting, samplerOverride,
				glint, scroll, isTextLayer);
	}

	/** The part of this layer that lives in a pipeline rather than in a binding. */
	public PipelineKey pipelineKey() {
		return new PipelineKey(
				alphaCutout, alphaCutoutAfterTint, intensityTexture, hasTexture(), cull, cardinalLighting, colorTarget, depth,
				emissive, noOverlay, perFaceLighting, glint != null, scroll);
	}

	public record PipelineKey(
			float alphaCutout,
			boolean alphaCutoutAfterTint,
			boolean intensityTexture,
			boolean textured,
			boolean cull,
			boolean cardinalLighting,
			ColorTargetState colorTarget,
			DepthStencilState depth,
			boolean emissive,
			boolean noOverlay,
			boolean perFaceLighting,
			boolean glint,
			boolean scroll) {
	}

	/**
	 * The sampler this render type asks for in place of its texture's own, or null for none. Vanilla
	 * (RenderSetup#prepare) uses the override when there is one: fonts, for instance, pick their filter
	 * here, and ignoring it draws their glyphs through the wrong filter.
	 */
	static java.util.function.Supplier<GpuSampler> samplerOverrideOf(RenderType layer) {
		//? if >=1.21.11 {
		try {
			RenderSetupAccessor setup = (RenderSetupAccessor) (Object) ((RenderTypeAccessor) (Object) layer).dro$setup();
			Object binding = setup.dro$textures().get(SAMPLER0);
			return binding == null ? null : ((TextureBindingAccessor) binding).dro$sampler();
		} catch (Throwable ignored) {
			return null;
		}
		//?} else {
		/*return null;
		*///?}
	}

	//? if >=1.21.11 {
	static Optional<Identifier> textureOf(RenderType layer) {
	//?} else {
	/*static Optional<ResourceLocation> textureOf(RenderType layer) {
	*///?}
		//? if >=1.21.11 {
		try {
			RenderSetupAccessor setup = (RenderSetupAccessor) (Object) ((RenderTypeAccessor) (Object) layer).dro$setup();
			Object binding = setup.dro$textures().get(SAMPLER0);
			if (binding == null) return Optional.empty();
			return Optional.of(((TextureBindingAccessor) binding).dro$location());
		} catch (Throwable ignored) {
			return Optional.empty();
		}
		//?} else {
		/*try {
			var state = ((RenderTypeAccessor) (Object) layer).dro$state();
			var shard = ((CompositeStateAccessor) (Object) state).dro$textureState();
			return ((EmptyTextureShardAccessor) (Object) shard).dro$texture();
		} catch (Throwable ignored) {
			return Optional.empty();
		}
		*///?}
	}

	/**
	 * The entity shader takes its cutout from an {@code ALPHA_CUTOUT} define, so it can be read
	 * back. The text shader instead hardcodes {@code if (color.a < 0.1) discard} with no define at
	 * all, so reading defines alone would report "no cutout" and every glyph's transparent margin
	 * would go on to write depth.
	 */
	private static float alphaCutoutOf(RenderPipeline pipeline) {
		if (hasHardcodedCutout(pipeline)) return HARDCODED_ALPHA_CUTOUT;
		// The 1.21.4 entity shaders write their cutout inline, on the raw texel, with no define to read.
		String entityPath = shaderPath(pipeline, false);
		if ((entityPath.startsWith("core/rendertype_entity_") || entityPath.startsWith("core/rendertype_armor_"))
				&& (entityPath.contains("cutout") || entityPath.contains("translucent"))) {
			return HARDCODED_ALPHA_CUTOUT;
		}

		try {
			String value = pipeline.getShaderDefines().values().get("ALPHA_CUTOUT");
			return value == null ? 0.0F : Float.parseFloat(value);
		} catch (Throwable ignored) {
			return 0.0F;
		}
	}

	/** These shaders test alpha after the vertex colour is applied; the entity shader tests the raw texel first. */
	private static boolean alphaCutoutAfterTintOf(RenderPipeline pipeline) {
		return hasHardcodedCutout(pipeline) && cutoutAfterTint(pipeline);
	}

	/** Shaders that write {@code if (color.a < 0.1) discard;} inline instead of taking an {@code ALPHA_CUTOUT} define. */
	private static boolean hasHardcodedCutout(RenderPipeline pipeline) {
		String path = shaderPath(pipeline, false);

		// Text backgrounds have no cutout of their own.
		if (path.startsWith("core/rendertype_text") || path.startsWith("core/text")) return !path.contains("background");

		return path.startsWith("core/rendertype_item_entity_translucent_cull")
				|| path.startsWith("core/rendertype_entity_decal");
	}

	private static boolean cutoutAfterTint(RenderPipeline pipeline) {
		return !shaderPath(pipeline, false).startsWith("core/rendertype_entity_decal");
	}

	/** True for the grayscale font path, whose glyph texture holds a single channel sampled as .rrrr. */
	private static boolean isIntensityShader(RenderPipeline pipeline) {
		String path = shaderPath(pipeline, false);
		return path.contains("text_intensity") || path.contains("grayscale");
	}

	/** Every vanilla shader that hardcodes a cutout uses the same threshold. */
	private static final float HARDCODED_ALPHA_CUTOUT = 0.1F;

	/** False for layers that draw untextured geometry, such as the text background quad. */
	public boolean hasTexture() {
		return textureId != null;
	}


	/** @return this layer's texture, or null if it has none or it is not loaded right now */
	//? if >=26.4 {
	/*public TextureHandle resolveTexture() {
	*///?} else {
	public AbstractTexture resolveTexture() {
	//?}
		if (textureId == null) return null;
		return Minecraft.getInstance().getTextureManager().getTexture(textureId);
	}

	/** The sampler to read that texture with: the render type's own choice when it makes one, as vanilla does. */
	//? if >=26.4 {
	/*public GpuSampler samplerFor(TextureHandle texture) {
	*///?} else {
	public GpuSampler samplerFor(AbstractTexture texture) {
	//?}
		//? if >=1.21.11 {
		GpuSampler override = samplerOverride == null ? null : samplerOverride.get();
		return override != null ? override : RenderCompat.samplerOf(texture);
		//?} else if >=1.21.5 {
		/*// No samplers yet: the texture carries its filter, left by whatever set it up last. Sodium draws terrain
		// with the block atlas mipmapped, and with the entities instanced no vanilla setup resets it before our
		// draw (found in-game: grazing faces came out mipmapped). So the layer's own texture setup runs here.
		try {
			((CompositeStateAccessor) (Object) ((RenderTypeAccessor) (Object) layer).dro$state()).dro$textureState().setupRenderState();
		} catch (Throwable ignored) {
			// A layer whose state cannot be read keeps the texture as it is.
		}
		return null;
		*///?} else {
		/*return null;
		*///?}
	}
}
//?}
