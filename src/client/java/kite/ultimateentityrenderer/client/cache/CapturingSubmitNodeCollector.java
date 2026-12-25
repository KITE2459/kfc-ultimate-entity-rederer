package kite.ultimateentityrenderer.client.cache;

//? if >=1.21.11 && <26.1 {
/*import net.minecraft.client.renderer.rendertype.RenderType;
*///?} else if >=1.21.9 && <26.1 {
/*import net.minecraft.client.renderer.RenderType;
*///?}

//? if >=26.1 {

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.Direction;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.client.renderer.item.ItemStackRenderState;
//? if >=1.21.11 {
import net.minecraft.client.renderer.rendertype.RenderType;
//?} else {
/*import net.minecraft.client.renderer.RenderType;
*///?}
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
//? if >=26.3 {
import net.minecraft.client.renderer.texture.UvMapping;
//?} else {
/*import net.minecraft.client.renderer.texture.TextureAtlasSprite;
*///?}
import net.minecraft.client.resources.model.geometry.BakedQuad;
//? if >=26.3 {
import net.minecraft.client.resources.model.geometry.ItemQuads;
//?}
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
//? if >=1.21.11 {
import org.jspecify.annotations.Nullable;
//?} else {
/*import org.jetbrains.annotations.Nullable;
*///?}

/**
 * Replaces the vanilla submit collector while a display is being captured.
 *
 * <p>26.x no longer lets a renderer write vertices directly: it <em>submits</em> block models, item
 * quads, models and text, and a feature renderer turns those into vertices later in the frame. To
 * record a display's geometry we receive the same submits and run the same vertex-emitting code the
 * feature renderers run (copied from {@code BlockModelFeatureRenderer}, {@code ItemFeatureRenderer},
 * {@code ModelFeatureRenderer} and {@code TextFeatureRenderer}), writing into capture buffers.
 *
 * <p>Anything this class does not reproduce faithfully sets {@link #unsupported()}, and the mesh is
 * then refused so that display stays on the vanilla path. Dropping geometry silently is not an
 * option: it would look like a rendering bug rather than a missing optimisation.
 */
public final class CapturingSubmitNodeCollector implements SubmitNodeCollector {
	private static final Direction[] DIRECTIONS = Direction.values();

	private final LayerBuffers buffers;
	private final QuadInstance quadInstance = new QuadInstance();
	private String unsupportedReason;

	public CapturingSubmitNodeCollector(LayerBuffers buffers) {
		this.buffers = buffers;
		tracedParts = tracedQuads = tracedOther = 0;
	}

	public boolean unsupported() {
		return unsupportedReason != null;
	}

	public String unsupportedReason() {
		return unsupportedReason;
	}

	/** Why the last capture was refused; read straight after the capture, render thread only. */
	public static String lastRefusal = "";

	/** What the last capture received, for diagnosing an empty result: block parts and quads, item/model/text calls. */
	private static int tracedParts, tracedQuads, tracedOther;

	public static String trace() {
		return "blockParts=" + tracedParts + " quads=" + tracedQuads + " otherSubmits=" + tracedOther;
	}

	private void refuse(String reason) {
		lastRefusal = reason;
		if (unsupportedReason == null) unsupportedReason = reason;
	}

	@Override
	public OrderedSubmitNodeCollector order(int order) {
		return this;
	}

	// ------------------------------------------------------------------ Fabric mesh overloads

	/**
	 * Fabric's renderer API sends a model that carries a {@code Mesh} through this overload. Its
	 * default implementation drops the mesh and forwards only the vanilla parts - which for a mesh-only
	 * model is an empty list - so without this override that geometry would be lost without a sound and
	 * the capture would look like an empty model.
	 *
	 * <p>The mesh is reproduced the way Fabric's own moving-block renderer does it: each quad goes
	 * through a quad emitter whose consumer tints it, lights it and buffers it. This is a
	 * reimplementation of what the renderer does for such a submit, so it is behind
	 * {@code instancing.fabricMeshes}; with that off, a mesh is refused and the display is drawn by
	 * the vanilla path, which does draw it.
	 */
	//? if >=26.1.1 {
	@Override
	public void submitBlockModel(
			PoseStack poseStack, java.util.function.Function<net.minecraft.client.renderer.chunk.ChunkSectionLayer, RenderType> renderTypeFunction,
			boolean translucent, List<BlockStateModelPart> parts,
			net.fabricmc.fabric.api.client.renderer.v1.mesh.@Nullable Mesh mesh, int[] tintLayers, int lightCoords,
			int overlayCoords, int outlineColor) {
		submitMeshedBlockModel(poseStack, renderTypeFunction, parts, mesh, tintLayers, lightCoords, overlayCoords, outlineColor);
	}
	//?} else {
	/*// The Fabric API that ships for 26.1 itself has this older overload, with one render type for every layer.
	@Override
	public void submitBlockModel(
			PoseStack poseStack, RenderType renderType, List<BlockStateModelPart> parts,
			net.fabricmc.fabric.api.client.renderer.v1.mesh.@Nullable Mesh mesh, int[] tintLayers, int lightCoords,
			int overlayCoords, int outlineColor) {
		submitMeshedBlockModel(poseStack, layer -> renderType, parts, mesh, tintLayers, lightCoords, overlayCoords, outlineColor);
	}
	*///?}

	private void submitMeshedBlockModel(
			PoseStack poseStack, java.util.function.Function<net.minecraft.client.renderer.chunk.ChunkSectionLayer, RenderType> renderTypeFunction,
			List<BlockStateModelPart> parts,
			net.fabricmc.fabric.api.client.renderer.v1.mesh.@Nullable Mesh mesh, int[] tintLayers, int lightCoords,
			int overlayCoords, int outlineColor) {
		boolean hasMesh = mesh != null && mesh.size() > 0;
		if (hasMesh && !kite.ultimateentityrenderer.client.DroConfig.get().instancing.fabricMeshes) {
			refuse("fabric mesh (block), instancing.fabricMeshes is off");
			return;
		}
		if (outlineColor != 0) {
			refuse("outline");
			return;
		}

		quadInstance.setLightCoords(lightCoords);
		quadInstance.setOverlayCoords(overlayCoords);
		PoseStack.Pose pose = poseStack.last();

		// The function maps a quad's layer to a render type and answers null for one that is not drawn.
		for (BlockStateModelPart part : parts) {
			tracedParts++;
			for (Direction direction : DIRECTIONS) {
				for (BakedQuad quad : part.getQuads(direction)) {
					putPartQuad(pose, quad, tintLayers, renderTypeFunction);
				}
			}
			for (BakedQuad quad : part.getQuads(null)) {
				putPartQuad(pose, quad, tintLayers, renderTypeFunction);
			}
		}

		if (!hasMesh) return;

		net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter emitter =
				net.fabricmc.fabric.api.client.renderer.v1.Renderer.get().quadEmitter(quad -> {
					RenderType type = renderTypeFunction.apply(quad.chunkLayer());
					if (type == null) return;
					tracedQuads++;

					int tintIndex = quad.tintIndex();
					if (tintIndex >= 0 && tintIndex < tintLayers.length) quad.multiplyColor(tintLayers[tintIndex]);

					// An emissive quad ignores the surroundings; anything else takes the larger of the
					// submitted light and its own, which at capture time is zero so the instance supplies it.
					for (int vertex = 0; vertex < 4; vertex++) {
						quad.lightmap(vertex, quad.emissive()
								? net.minecraft.util.LightCoordsUtil.FULL_BRIGHT
								: net.minecraft.util.LightCoordsUtil.max(lightCoords, quad.lightmap(vertex)));
					}
					quad.buffer(overlayCoords, pose, buffers.getBuffer(type));
				});
		mesh.forEach(source -> emitter.copyFrom(source).emit());
	}

	private void putPartQuad(
			PoseStack.Pose pose, BakedQuad quad, int[] tintLayers,
			java.util.function.Function<net.minecraft.client.renderer.chunk.ChunkSectionLayer, RenderType> renderTypeFunction) {
		RenderType type = renderTypeFunction.apply(quad.materialInfo().layer());
		if (type == null) return;
		tracedQuads++;
		putBlockQuad(pose, quad, tintLayers, buffers.getBuffer(type));
	}

	/**
	 * The item twin of the block-mesh overload above, with the same switch. Each mesh quad names its own
	 * item render type, is tinted by its tint index and lit like a block quad's. Enchant glint is
	 * refused: a mesh quad names no glint render type.
	 */
	@Override
	public void submitItem(
			PoseStack poseStack, ItemDisplayContext displayContext, int lightCoords, int overlayCoords,
			int outlineColor, int[] tintLayers,
			//? if >=26.3 {
			ItemQuads quads,
			//?} else {
			/*java.util.List<BakedQuad> quads,
			*///?}
			//? if >=26.4 {
			/*net.fabricmc.fabric.api.client.renderer.v1.mesh.Mesh mesh, ItemStackRenderState.FoilType foilType) {
			*///?} else {
			net.fabricmc.fabric.api.client.renderer.v1.mesh.MeshView mesh, ItemStackRenderState.FoilType foilType) {
			//?}
		boolean hasMesh = mesh != null && mesh.size() > 0;
		if (hasMesh && !kite.ultimateentityrenderer.client.DroConfig.get().instancing.fabricMeshes) {
			refuse("fabric mesh (item), instancing.fabricMeshes is off");
			return;
		}

		// A mesh quad names no glint render type.
		if (hasMesh && foilType != ItemStackRenderState.FoilType.NONE) {
			refuse("foil on a fabric mesh");
			return;
		}

		// The vanilla quads first, exactly as the plain overload does them (outline refused there).
		submitItem(poseStack, displayContext, lightCoords, overlayCoords, outlineColor, tintLayers, quads, foilType);
		if (!hasMesh || unsupported()) return;

		PoseStack.Pose pose = poseStack.last();
		net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter emitter =
				net.fabricmc.fabric.api.client.renderer.v1.Renderer.get().quadEmitter(quad -> {
					tracedQuads++;

					int tintIndex = quad.tintIndex();
					if (tintIndex >= 0 && tintIndex < tintLayers.length) quad.multiplyColor(tintLayers[tintIndex]);

					for (int vertex = 0; vertex < 4; vertex++) {
						quad.lightmap(vertex, quad.emissive()
								? net.minecraft.util.LightCoordsUtil.FULL_BRIGHT
								: net.minecraft.util.LightCoordsUtil.max(lightCoords, quad.lightmap(vertex)));
					}
					quad.buffer(overlayCoords, pose, buffers.getBuffer(quad.itemRenderType()));
				});
		mesh.forEach(source -> emitter.copyFrom(source).emit());
	}

	// ------------------------------------------------------------------ blocks

	@Override
	public void submitBlockModel(
			PoseStack poseStack, RenderType renderType, List<BlockStateModelPart> parts, int[] tintLayers,
			int lightCoords, int overlayCoords, int outlineColor) {
		if (outlineColor != 0) {
			refuse("outline");
			return;
		}

		VertexConsumer buffer = buffers.getBuffer(renderType);
		quadInstance.setLightCoords(lightCoords);
		quadInstance.setOverlayCoords(overlayCoords);
		PoseStack.Pose pose = poseStack.last();

		for (BlockStateModelPart part : parts) {
			tracedParts++;
			for (Direction direction : DIRECTIONS) {
				for (BakedQuad quad : part.getQuads(direction)) {
					tracedQuads++;
					putBlockQuad(pose, quad, tintLayers, buffer);
				}
			}
			for (BakedQuad quad : part.getQuads(null)) {
				tracedQuads++;
				putBlockQuad(pose, quad, tintLayers, buffer);
			}
		}
	}

	private void putBlockQuad(PoseStack.Pose pose, BakedQuad quad, int[] tintLayers, VertexConsumer buffer) {
		int tintIndex = quad.materialInfo().tintIndex();
		boolean useTintLayer = tintIndex != -1 && tintIndex < tintLayers.length;
		quadInstance.setColor(useTintLayer ? ARGB.multiply(-1, tintLayers[tintIndex]) : -1);
		buffer.putBakedQuad(pose, quad, quadInstance);
	}

	// ------------------------------------------------------------------ items

	@Override
	public void submitItem(
			PoseStack poseStack, ItemDisplayContext displayContext, int lightCoords, int overlayCoords,
			int outlineColor, int[] tintLayers,
			//? if >=26.3 {
			ItemQuads itemQuads,
			//?} else {
			/*java.util.List<BakedQuad> itemQuads,
			*///?}
			ItemStackRenderState.FoilType foilType) {
		//? if >=26.3 {
		java.util.List<BakedQuad> quads = itemQuads.all();
		//?} else {
		/*java.util.List<BakedQuad> quads = itemQuads;
		*///?}
		tracedOther++;
		// 26.3 draws the plain glint inside the item's own shader; before that it is a second pass over the same
		// quads. The special form needs a second set of UVs and stays vanilla.
		boolean glint = foilType == ItemStackRenderState.FoilType.STANDARD;
		if (!glint && foilType != ItemStackRenderState.FoilType.NONE) {
			refuse("foil");
			return;
		}
		if (outlineColor != 0) {
			refuse("outline");
			return;
		}

		quadInstance.setLightCoords(lightCoords);
		quadInstance.setOverlayCoords(overlayCoords);
		PoseStack.Pose pose = poseStack.last();

		for (BakedQuad quad : quads) {
			BakedQuad.MaterialInfo material = quad.materialInfo();
			int color = -1;
			if (material.isTinted()) {
				int layer = material.tintIndex();
				if (layer >= 0 && layer < tintLayers.length) color = tintLayers[layer];
			}
			quadInstance.setColor(color);
			RenderType type = material.itemRenderType();
			//? if >=26.3 {
			if (glint) type = material.itemGlintRenderType();
			//?}
			buffers.getBuffer(type).putBakedQuad(pose, quad, quadInstance);
			// Null where the item's own shader draws the glint (26.3).
			RenderType pass = glint ? kite.ultimateentityrenderer.client.instancing.RenderCompat.glintPass() : null;
			if (pass != null) buffers.getBuffer(pass).putBakedQuad(pose, quad, quadInstance);
		}
	}

	// ------------------------------------------------------------------ models (heads, banners, ...)

	@Override
	public <S> void submitModel(
			Model<? super S> model, S state, PoseStack poseStack, RenderType renderType, int lightCoords,
			int overlayCoords, int tintedColor,
			//? if >=26.3 {
			@Nullable UvMapping uvMapping, int outlineColor) {
			//?} else {
			/*@Nullable TextureAtlasSprite uvMapping, int outlineColor,
			ModelFeatureRenderer.@Nullable CrumblingOverlay crumblingOverlay) {
		if (crumblingOverlay != null) {
			refuse("crumbling");
			return;
		}
		*///?}
		tracedOther++;
		if (outlineColor != 0) {
			refuse("outline");
			return;
		}

		VertexConsumer buffer = buffers.getBuffer(renderType);
		buffer = kite.ultimateentityrenderer.client.instancing.RenderCompat.wrapUv(buffer, uvMapping);

		model.setupAnim(state);
		model.renderToBuffer(poseStack, buffer, lightCoords, overlayCoords, tintedColor);
	}

	@Override
	public void submitCustomGeometry(
			PoseStack poseStack, RenderType renderType, SubmitNodeCollector.CustomGeometryRenderer renderer) {
		tracedOther++;
		// A text display draws its background as custom geometry in a text background layer (from 1.21.9; 26.3
		// has submitTextBackground). It is tinted on its own, so it goes to the background slot, as there.
		// Matched by name: the layer's factory moved between versions. Capture time only.
		boolean background = String.valueOf(renderType).contains("text_background");
		renderer.render(poseStack.last(), background ? buffers.getBackgroundBuffer(renderType) : buffers.getBuffer(renderType));
	}

	// ------------------------------------------------------------------ text

	@Override
	public void submitText(
			PoseStack poseStack, float x, float y, FormattedCharSequence string, boolean dropShadow,
			Font.DisplayMode displayMode, int lightCoords, int color, int backgroundColor, int outlineColor) {
		tracedOther++;
		if (outlineColor != 0) {
			refuse("text-outline");
			return;
		}

		Font font = Minecraft.getInstance().font;
		Font.PreparedText text = font.prepareText(string, x, y, color, dropShadow, false, backgroundColor);
		Matrix4fc pose = poseStack.last().pose();
		text.visit(new Font.GlyphVisitor() {
			//? if >=26.3 {
			@Override
			public void acceptRenderable(TextRenderable renderable) {
				emit(renderable, pose, displayMode, lightCoords);
			}
			//?} else {
			/*// ponytail: before 26.3 there is no separate background submit; the background quad is the first
			// effect the text visits. Taken on that assumption so it can be tinted on its own - verify in-game,
			// since underline and strikethrough are effects too.
			private boolean backgroundSeen = backgroundColor == 0;

			@Override
			public void acceptGlyph(TextRenderable.Styled glyph) {
				emit(glyph, pose, displayMode, lightCoords);
			}

			@Override
			public void acceptEffect(TextRenderable effect) {
				if (!backgroundSeen) {
					backgroundSeen = true;
					effect.render(pose, buffers.getBackgroundBuffer(effect.renderType(displayMode)), lightCoords, false);
					return;
				}
				emit(effect, pose, displayMode, lightCoords);
			}
			*///?}
		});
	}

	//? if >=26.3 {
	@Override
	public void submitTextBackground(
			PoseStack poseStack, float x0, float y0, float x1, float y1, int color, Font.DisplayMode displayMode,
			int lightCoords) {
		Font font = Minecraft.getInstance().font;
		TextRenderable background = font.prepareBackground(x0, y0, x1, y1, color);
		background.render(poseStack.last().pose(), buffers.getBackgroundBuffer(background.renderType(displayMode)), lightCoords, false);
	}

	//?}

	private void emit(TextRenderable renderable, Matrix4fc pose, Font.DisplayMode mode, int light) {
		renderable.render(pose, buffers.getBuffer(renderable.renderType(mode)), light, false);
	}

	// ------------------------------------------------------------------ not capturable

	@Override
	public void submitShadow(PoseStack poseStack, float radius, List<EntityRenderState.ShadowPiece> pieces) {
		refuse("shadow");
	}

	@Override
	public void submitNameTag(
			//? if >=26.2 {
			PoseStack poseStack, @Nullable Vec3 nameTagAttachment, int offset, Component name, boolean seeThrough,
			int lightCoords, CameraRenderState camera) {
			//?} else {
			/*PoseStack poseStack, @Nullable Vec3 nameTagAttachment, int offset, Component name, boolean seeThrough,
			int lightCoords, double distanceToCameraSq, CameraRenderState camera) {
			*///?}
		refuse("nametag");
	}

	@Override
	public void submitFlame(PoseStack poseStack, EntityRenderState renderState, Quaternionf rotation) {
		refuse("flame");
	}

	@Override
	public void submitLeash(PoseStack poseStack, EntityRenderState.LeashState leashState) {
		refuse("leash");
	}

	//? if >=26.3 {
	@Override
	public <S> void submitCrumblingOverlay(
			Model<? super S> model, S state, PoseStack poseStack, RenderType renderType, int lightCoords,
			int overlayCoords, int tintedColor, ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
		refuse("crumbling");
	}
	//?}

	@Override
	//? if >=26.2 {
	public void submitMovingBlock(PoseStack poseStack, MovingBlockRenderState state, int outlineColor) {
	//?} else {
	/*public void submitMovingBlock(PoseStack poseStack, MovingBlockRenderState state) {
	*///?}
		refuse("moving-block");
	}

	@Override
	public void submitBreakingBlockModel(
			//? if >=26.3 {
			PoseStack poseStack, List<BlockStateModelPart> parts, int progress, boolean isBlockTranslucent) {
			//?} else if >=26.2 {
			/*PoseStack poseStack, List<BlockStateModelPart> parts, int progress) {
			*///?} else {
			/*PoseStack poseStack, net.minecraft.client.renderer.block.dispatch.BlockStateModel model, long seed, int progress) {
			*///?}
		refuse("breaking-block");
	}

	//? if >=26.2 {
	@Override
	public void submitShapeOutline(
			PoseStack poseStack, VoxelShape shape, RenderType renderType, int color, float width,
			boolean afterTerrain) {
		refuse("shape-outline");
	}

	@Override
	public void submitQuadParticleGroup(QuadParticleRenderState particles) {
		refuse("particles");
	}

	@Override
	public void submitGizmoPrimitives(DrawableGizmoPrimitives.Group group, CameraRenderState camera, boolean onTop) {
		refuse("gizmos");
	}
	//?} else {
	/*@Override
	public void submitParticleGroup(SubmitNodeCollector.ParticleGroupRenderer particles) {
		refuse("particles");
	}

	// Before 26.2 a model part is submitted on its own (it is abstract here; later versions route it
	// through submitModel). It is a part tree rendered under the pose, like a model without the animation.
	@Override
	public void submitModelPart(
			net.minecraft.client.model.geom.ModelPart modelPart, PoseStack poseStack, RenderType renderType, int lightCoords,
			int overlayCoords, @Nullable TextureAtlasSprite sprite, boolean sheeted, boolean hasFoil, int tintedColor,
			ModelFeatureRenderer.@Nullable CrumblingOverlay crumblingOverlay, int outlineColor) {
		tracedOther++;
		if (outlineColor != 0) {
			refuse("outline");
			return;
		}
		if (crumblingOverlay != null) {
			refuse("crumbling");
			return;
		}
		if (hasFoil) {
			refuse("foil");
			return;
		}

		VertexConsumer buffer = buffers.getBuffer(renderType);
		if (sprite != null) buffer = new net.minecraft.client.renderer.SpriteCoordinateExpander(buffer, sprite);
		modelPart.render(poseStack, buffer, lightCoords, overlayCoords, tintedColor);
	}
	*///?}
}
//?} else if >=1.21.9 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import kite.ultimateentityrenderer.client.instancing.RenderCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SpriteCoordinateExpander;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

// Replaces the vanilla submit collector while a display is being captured, on 1.21.9-1.21.11.
//
// These versions already submit instead of writing vertices, but with a different vocabulary from
// 26.1 and later: a block display submits a block state (or a model with a colour), an item submits
// its quads together with the render type, and quads are written with putBulkData. The collector
// receives the same submits and writes the vertices the vanilla feature renderers would.
//
// Anything it does not reproduce sets unsupported(), and the mesh is then refused so the display stays
// on the vanilla path. Dropping geometry silently is not an option: it would look like a rendering bug.
// ponytail: written against the signatures of 1.21.11 and never run.
public final class CapturingSubmitNodeCollector extends CollectorBase implements SubmitNodeCollector {
	private final LayerBuffers buffers;
	private String unsupportedReason;

	public CapturingSubmitNodeCollector(LayerBuffers buffers) {
		this.buffers = buffers;
		tracedParts = tracedQuads = tracedOther = 0;
	}

	public boolean unsupported() {
		return unsupportedReason != null;
	}

	public String unsupportedReason() {
		return unsupportedReason;
	}

	// Why the last capture was refused; read straight after the capture, render thread only.
	public static String lastRefusal = "";

	// What the last capture received, for diagnosing an empty result.
	private static int tracedParts, tracedQuads, tracedOther;

	public static String trace() {
		return "blockParts=" + tracedParts + " quads=" + tracedQuads + " otherSubmits=" + tracedOther;
	}

	private void refuse(String reason) {
		lastRefusal = reason;
		if (unsupportedReason == null) unsupportedReason = reason;
	}

	@Override
	public OrderedSubmitNodeCollector order(int order) {
		return this;
	}

	// ------------------------------------------------------------------ blocks

	// A block is captured by calling the very method the vanilla feature renderer calls, with buffers that
	// record instead of drawing. That keeps tinting, shading and Fabric's mesh models exactly as the
	// game does them, with nothing reimplemented here.
	@Override
	public void submitBlock(PoseStack poseStack, BlockState state, int lightCoords, int overlayCoords, int outlineColor) {
		if (outlineColor != 0) {
			refuse("outline");
			return;
		}
		tracedParts++;
		Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
				state, poseStack, renderType -> buffers.getBuffer(renderType), lightCoords, overlayCoords);
		// Vanilla's collector also submits the block's special model (chests, heads, banners) from here.
		CollectorBase.specialBlocks().renderByBlock(
				state.getBlock(), ItemDisplayContext.NONE, poseStack, this, lightCoords, overlayCoords, outlineColor);
	}

	@Override
	public void submitBlockModel(
			PoseStack poseStack, RenderType renderType, BlockStateModel model, float red, float green, float blue,
			int lightCoords, int overlayCoords, int outlineColor) {
		if (outlineColor != 0) {
			refuse("outline");
			return;
		}
		tracedParts++;
		ModelBlockRenderer.renderModel(poseStack.last(), buffers.getBuffer(renderType), model, red, green, blue, lightCoords, overlayCoords);
	}

	// ------------------------------------------------------------------ items

	@Override
	public void submitItem(
			PoseStack poseStack, ItemDisplayContext displayContext, int lightCoords, int overlayCoords,
			int outlineColor, int[] tintLayers, List<BakedQuad> quads, RenderType renderType,
			ItemStackRenderState.FoilType foilType) {
		tracedOther++;
		// The plain glint is a second pass over the same quads, captured as a layer of its own.
		boolean glint = foilType == ItemStackRenderState.FoilType.STANDARD;
		if (!glint && foilType != ItemStackRenderState.FoilType.NONE) {
			refuse("foil");
			return;
		}
		if (outlineColor != 0) {
			refuse("outline");
			return;
		}

		VertexConsumer buffer = buffers.getBuffer(renderType);
		PoseStack.Pose pose = poseStack.last();
		for (BakedQuad quad : quads) {
			tracedQuads++;
			int color = -1;
			if (quad.isTinted()) {
				int layer = quad.tintIndex();
				if (layer >= 0 && layer < tintLayers.length) color = tintLayers[layer];
			}
			buffer.putBulkData(pose, quad,
					(color >> 16 & 255) / 255.0F, (color >> 8 & 255) / 255.0F, (color & 255) / 255.0F, (color >>> 24) / 255.0F,
					lightCoords, overlayCoords);
		}
		if (!glint) return;
		VertexConsumer foil = buffers.getBuffer(kite.ultimateentityrenderer.client.instancing.RenderCompat.glintPass());
		for (BakedQuad quad : quads) {
			foil.putBulkData(pose, quad, 1.0F, 1.0F, 1.0F, 1.0F, lightCoords, overlayCoords);
		}
	}

	// ------------------------------------------------------------------ models (heads, banners, ...)

	@Override
	public <S> void submitModel(
			Model<? super S> model, S state, PoseStack poseStack, RenderType renderType, int lightCoords,
			int overlayCoords, int tintedColor, TextureAtlasSprite sprite, int outlineColor,
			ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
		tracedOther++;
		if (outlineColor != 0) {
			refuse("outline");
			return;
		}
		if (crumblingOverlay != null) {
			refuse("crumbling");
			return;
		}

		VertexConsumer buffer = RenderCompat.wrapUv(buffers.getBuffer(renderType), sprite);
		model.setupAnim(state);
		model.renderToBuffer(poseStack, buffer, lightCoords, overlayCoords, tintedColor);
	}

	@Override
	public void submitModelPart(
			ModelPart modelPart, PoseStack poseStack, RenderType renderType, int lightCoords, int overlayCoords,
			TextureAtlasSprite sprite, boolean sheeted, boolean hasFoil, int tintedColor,
			ModelFeatureRenderer.CrumblingOverlay crumblingOverlay, int outlineColor) {
		tracedOther++;
		if (outlineColor != 0) {
			refuse("outline");
			return;
		}
		if (crumblingOverlay != null) {
			refuse("crumbling");
			return;
		}
		if (hasFoil) {
			refuse("foil");
			return;
		}

		VertexConsumer buffer = RenderCompat.wrapUv(buffers.getBuffer(renderType), sprite);
		modelPart.render(poseStack, buffer, lightCoords, overlayCoords, tintedColor);
	}

	@Override
	public void submitCustomGeometry(
			PoseStack poseStack, RenderType renderType, SubmitNodeCollector.CustomGeometryRenderer renderer) {
		tracedOther++;
		// A text display draws its background as custom geometry in a text background layer (from 1.21.9; 26.3
		// has submitTextBackground). It is tinted on its own, so it goes to the background slot, as there.
		// Matched by name: the layer's factory moved between versions. Capture time only.
		boolean background = String.valueOf(renderType).contains("text_background");
		renderer.render(poseStack.last(), background ? buffers.getBackgroundBuffer(renderType) : buffers.getBuffer(renderType));
	}

	// ------------------------------------------------------------------ text

	@Override
	public void submitText(
			PoseStack poseStack, float x, float y, FormattedCharSequence string, boolean dropShadow,
			Font.DisplayMode displayMode, int lightCoords, int color, int backgroundColor, int outlineColor) {
		tracedOther++;
		if (outlineColor != 0) {
			refuse("text-outline");
			return;
		}

		TextCapture.submit(buffers, poseStack, x, y, string, dropShadow, displayMode, lightCoords, color, backgroundColor);
	}

	// ------------------------------------------------------------------ not capturable

	@Override
	public void submitShadow(PoseStack poseStack, float radius, List<EntityRenderState.ShadowPiece> pieces) {
		refuse("shadow");
	}

	@Override
	public void submitNameTag(
			PoseStack poseStack, Vec3 nameTagAttachment, int offset, Component name, boolean seeThrough,
			int lightCoords, double distanceToCameraSq, CameraRenderState camera) {
		refuse("nametag");
	}

	@Override
	public void submitFlame(PoseStack poseStack, EntityRenderState renderState, org.joml.Quaternionf rotation) {
		refuse("flame");
	}

	@Override
	public void submitLeash(PoseStack poseStack, EntityRenderState.LeashState leashState) {
		refuse("leash");
	}

	@Override
	public void submitMovingBlock(PoseStack poseStack, MovingBlockRenderState state) {
		refuse("moving-block");
	}

	@Override
	public void submitParticleGroup(SubmitNodeCollector.ParticleGroupRenderer particles) {
		refuse("particles");
	}
}
*///?}
