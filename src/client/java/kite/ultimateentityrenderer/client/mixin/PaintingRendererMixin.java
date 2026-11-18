package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.9 {

import com.mojang.blaze3d.vertex.PoseStack;
import kite.ultimateentityrenderer.client.DroConfig;
import kite.ultimateentityrenderer.client.DroStats;
import kite.ultimateentityrenderer.client.cache.CapturingSubmitNodeCollector;
import kite.ultimateentityrenderer.client.instancing.DisplayInstanceManager;
import kite.ultimateentityrenderer.client.instancing.DisplayInstancing;
import kite.ultimateentityrenderer.client.instancing.DisplayMesh;
import kite.ultimateentityrenderer.client.instancing.DisplayMeshKey;
import kite.ultimateentityrenderer.client.instancing.EntityInstancing;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.PaintingRenderer;
//? if >=1.21.11 {
import net.minecraft.client.renderer.rendertype.RenderType;
//?} else {
/*import net.minecraft.client.renderer.RenderType;
*///?}
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Paintings. Vanilla writes every vertex of every block of the picture each frame; here the picture is
 * captured once per variant and drawn as an instance.
 *
 * <p>The vanilla call takes one light value per block of the painting, and a large painting can span
 * blocks lit differently. One instance has one light, so an evenly lit painting is one instance, and an
 * unevenly lit one is one instance per block (see {@link #dro$instanceSegments}).
 */
@Mixin(PaintingRenderer.class)
public abstract class PaintingRendererMixin {

	/** Capturing means calling {@code renderPainting} again; this stops that call re-entering us. */
	@Unique
	private static boolean dro$capturing;

	@Invoker("renderPainting")
	abstract void dro$renderPainting(
			PoseStack poseStack,
			SubmitNodeCollector collector,
			RenderType renderType,
			int[] lightCoordsMap,
			int width,
			int height,
			TextureAtlasSprite front,
			TextureAtlasSprite back);

	@Inject(
		//? if >=1.21.11 {
			method = "renderPainting(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/rendertype/RenderType;[IIILnet/minecraft/client/renderer/texture/TextureAtlasSprite;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V",
		//?} else {
		/*method = "renderPainting(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/RenderType;[IIILnet/minecraft/client/renderer/texture/TextureAtlasSprite;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V",
		*///?}
			at = @At("HEAD"),
			cancellable = true)
	private void dro$instance(
			PoseStack poseStack,
			SubmitNodeCollector collector,
			RenderType renderType,
			int[] lightCoordsMap,
			int width,
			int height,
			TextureAtlasSprite front,
			TextureAtlasSprite back,
			CallbackInfo ci) {
		if (dro$capturing) return;
		DroStats.placedEntityRendered();

		int light = lightCoordsMap.length == 0 ? 0 : lightCoordsMap[0];
		boolean uniform = true;
		for (int value : lightCoordsMap) {
			if (value != light) {
				uniform = false;
				break;
			}
		}

		if (!uniform) {
			// One mesh per block of the picture, each with its own light.
			if (dro$instanceSegments(poseStack, renderType, lightCoordsMap, width, height, front, back)) {
				DroStats.placedEntityInstanced();
				ci.cancel();
			}
			return;
		}

		DisplayMeshKey key = new DisplayMeshKey.Painting(front.contents().name(), width, height);
		// Almost always the mesh was decided on an earlier frame; only a first sighting needs a capture built.
		int known = EntityInstancing.known(
				"painting", DroConfig.get().instancing.placedEntities, key, poseStack.last(), light, OverlayTexture.NO_OVERLAY, 0);
		boolean instanced = known != DisplayInstanceManager.KNOWN_UNBUILT
				? known == DisplayInstanceManager.KNOWN_INSTANCED
				: EntityInstancing.submit(
				"painting",
				DroConfig.get().instancing.placedEntities,
				key,
				(captureStack, buffers) -> {
					CapturingSubmitNodeCollector capture = new CapturingSubmitNodeCollector(buffers);
					dro$capturing = true;
					try {
						// Zero light in the vertices means "take the instance's", which is the shared value.
						dro$renderPainting(captureStack, capture, renderType, new int[lightCoordsMap.length], width, height, front, back);
					} finally {
						dro$capturing = false;
					}
					return !capture.unsupported();
				},
				poseStack.last(),
				light,
				// The packed "no hurt" cell. A plain 0 is the red hurt flash at full strength.
				OverlayTexture.NO_OVERLAY,
				0);

		if (instanced) {
			DroStats.placedEntityInstanced();
			ci.cancel();
		}
	}

	/**
	 * A painting lit unevenly across its blocks: each block is its own mesh (that block's part of the
	 * picture, with the back and any edge), instanced with that block's light. The meshes are captured
	 * from one call to the vanilla renderer in which each block is lit with a distinct marker value, and
	 * then split by it. All or nothing: if any block will not capture, the whole painting stays vanilla.
	 */
	@Unique
	private boolean dro$instanceSegments(
			PoseStack poseStack,
			RenderType renderType,
			int[] lightCoordsMap,
			int width,
			int height,
			TextureAtlasSprite front,
			TextureAtlasSprite back) {
		DisplayInstanceManager manager = DisplayInstancing.manager();
		if (!EntityInstancing.allowed("painting", DroConfig.get().instancing.placedEntities, 0)) return false;
		if (!manager.isCollecting()) return false;

		DisplayMesh[] meshes = new DisplayMesh[lightCoordsMap.length];
		for (int i = 0; i < meshes.length; i++) {
			final int segment = i;
			DisplayMeshKey key = new DisplayMeshKey.PaintingSegment(front.contents().name(), width, height, i);
			DisplayMesh known = manager.cache().known(key);
			if (known != null) {
				// Decided on an earlier frame: the mesh, or the placeholder for "will not capture".
				meshes[i] = known.isSupported() ? known : null;
			} else meshes[i] = manager.cache().get(
					key,
					(captureStack, buffers) -> {
						CapturingSubmitNodeCollector capture = new CapturingSubmitNodeCollector(buffers);
						int[] markers = new int[lightCoordsMap.length];
						for (int j = 0; j < markers.length; j++) markers[j] = j + 1;

						dro$capturing = true;
						try {
							dro$renderPainting(captureStack, capture, renderType, markers, width, height, front, back);
						} finally {
							dro$capturing = false;
						}
						buffers.keepOnlyLight(segment + 1);
						return !capture.unsupported();
					});
			if (meshes[i] == null) {
				manager.cache().countSkip("painting: a block of it did not capture");
				return false;
			}
		}

		for (int i = 0; i < meshes.length; i++) {
			manager.submitMesh(
					meshes[i], poseStack.last(), lightCoordsMap[i], OverlayTexture.NO_OVERLAY, DisplayInstanceManager.NO_TINT);
		}
		return true;
	}
}
//?}
//? if >=1.21.2 && <1.21.9 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import kite.ultimateentityrenderer.client.DroConfig;
import kite.ultimateentityrenderer.client.DroStats;
import kite.ultimateentityrenderer.client.cache.CapturingBufferSource;
import kite.ultimateentityrenderer.client.instancing.DisplayInstanceManager;
import kite.ultimateentityrenderer.client.instancing.DisplayInstancing;
import kite.ultimateentityrenderer.client.instancing.DisplayMesh;
import kite.ultimateentityrenderer.client.instancing.DisplayMeshKey;
import kite.ultimateentityrenderer.client.instancing.EntityInstancing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.OutlineBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.PaintingRenderer;
import net.minecraft.client.renderer.entity.state.PaintingRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Paintings, immediate mode (1.21.5 to 1.21.8): renderPainting writes every vertex into a buffer the
// renderer got from the buffer source. Same scheme as the submit version: one mesh per variant, or one per
// block when the blocks are lit unevenly, since an instance carries one light.
@Mixin(PaintingRenderer.class)
public abstract class PaintingRendererMixin {

	@Unique
	private static boolean dro$capturing;

	// Whether this painting is being drawn into the outline pass's buffer source (a glowing painting).
	@Unique
	private static boolean dro$outlined;

	@Invoker("renderPainting")
	abstract void dro$renderPainting(
			PoseStack poseStack, VertexConsumer consumer, int[] lightCoordsMap, int width, int height, TextureAtlasSprite front, TextureAtlasSprite back);

	@Inject(
			method = "render(Lnet/minecraft/client/renderer/entity/state/PaintingRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At("HEAD"))
	private void dro$rememberBuffer(PaintingRenderState state, PoseStack poseStack, MultiBufferSource buffer, int light, CallbackInfo ci) {
		dro$outlined = buffer instanceof OutlineBufferSource;
	}

	// The layer vanilla asks for in render(): the back sprite's atlas, drawn solid with a small depth offset.
	@Unique
	private static RenderType dro$layer() {
		return RenderType.entitySolidZOffsetForward(Minecraft.getInstance().getPaintingTextures().getBackSprite().atlasLocation());
	}

	@Inject(
			method = "renderPainting(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;[IIILnet/minecraft/client/renderer/texture/TextureAtlasSprite;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V",
			at = @At("HEAD"),
			cancellable = true)
	private void dro$instance(
			PoseStack poseStack,
			VertexConsumer consumer,
			int[] lightCoordsMap,
			int width,
			int height,
			TextureAtlasSprite front,
			TextureAtlasSprite back,
			CallbackInfo ci) {
		if (dro$capturing) return;
		DroStats.placedEntityRendered();

		int light = lightCoordsMap.length == 0 ? 0 : lightCoordsMap[0];
		boolean uniform = true;
		for (int value : lightCoordsMap) {
			if (value != light) {
				uniform = false;
				break;
			}
		}

		int outline = dro$outlined ? 1 : 0;
		if (!uniform) {
			if (dro$instanceSegments(poseStack, lightCoordsMap, width, height, front, back, outline)) {
				DroStats.placedEntityInstanced();
				ci.cancel();
			}
			return;
		}

		DisplayMeshKey key = new DisplayMeshKey.Painting(front.contents().name(), width, height);
		int known = EntityInstancing.known(
				"painting", DroConfig.get().instancing.placedEntities, key, poseStack.last(), light, OverlayTexture.NO_OVERLAY, outline);
		boolean instanced = known != DisplayInstanceManager.KNOWN_UNBUILT
				? known == DisplayInstanceManager.KNOWN_INSTANCED
				: EntityInstancing.submit(
				"painting",
				DroConfig.get().instancing.placedEntities,
				key,
				(captureStack, buffers) -> {
					CapturingBufferSource source = new CapturingBufferSource(buffers);
					dro$capturing = true;
					try {
						// Zero light in the vertices means "take the instance's", which is the shared value.
						dro$renderPainting(captureStack, source.getBuffer(dro$layer()), new int[lightCoordsMap.length], width, height, front, back);
					} finally {
						dro$capturing = false;
					}
					return true;
				},
				poseStack.last(),
				light,
				OverlayTexture.NO_OVERLAY,
				outline);

		if (instanced) {
			DroStats.placedEntityInstanced();
			ci.cancel();
		}
	}

	@Unique
	private boolean dro$instanceSegments(
			PoseStack poseStack, int[] lightCoordsMap, int width, int height, TextureAtlasSprite front, TextureAtlasSprite back, int outline) {
		DisplayInstanceManager manager = DisplayInstancing.manager();
		if (!EntityInstancing.allowed("painting", DroConfig.get().instancing.placedEntities, outline)) return false;
		if (!manager.isCollecting()) return false;

		DisplayMesh[] meshes = new DisplayMesh[lightCoordsMap.length];
		for (int i = 0; i < meshes.length; i++) {
			final int segment = i;
			DisplayMeshKey key = new DisplayMeshKey.PaintingSegment(front.contents().name(), width, height, i);
			DisplayMesh known = manager.cache().known(key);
			if (known != null) {
				meshes[i] = known.isSupported() ? known : null;
			} else meshes[i] = manager.cache().get(
					key,
					(captureStack, buffers) -> {
						CapturingBufferSource source = new CapturingBufferSource(buffers);
						int[] markers = new int[lightCoordsMap.length];
						for (int j = 0; j < markers.length; j++) markers[j] = j + 1;

						dro$capturing = true;
						try {
							dro$renderPainting(captureStack, source.getBuffer(dro$layer()), markers, width, height, front, back);
						} finally {
							dro$capturing = false;
						}
						buffers.keepOnlyLight(segment + 1);
						return true;
					});
			if (meshes[i] == null) {
				manager.cache().countSkip("painting: a block of it did not capture");
				return false;
			}
		}

		for (int i = 0; i < meshes.length; i++) {
			manager.submitMesh(
					meshes[i], poseStack.last(), lightCoordsMap[i], OverlayTexture.NO_OVERLAY, DisplayInstanceManager.NO_TINT);
		}
		return true;
	}
}
*///?}
//? if >=1.21 && <1.21.2 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import kite.ultimateentityrenderer.client.DroConfig;
import kite.ultimateentityrenderer.client.DroStats;
import kite.ultimateentityrenderer.client.cache.CapturingBufferSource;
import kite.ultimateentityrenderer.client.instancing.DisplayInstanceManager;
import kite.ultimateentityrenderer.client.instancing.DisplayInstancing;
import kite.ultimateentityrenderer.client.instancing.DisplayMesh;
import kite.ultimateentityrenderer.client.instancing.DisplayMeshKey;
import kite.ultimateentityrenderer.client.instancing.EntityInstancing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.OutlineBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.PaintingRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.level.BlockAndTintGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Paintings on 1.21 and 1.21.1. renderPainting takes the entity and looks each block's light up itself, so the
// lookup is redirected: the first time a painting is drawn (by vanilla) the block positions are recorded, and
// from then on the lights are read from those positions directly; while capturing, the lookup answers with zero
// (one mesh, the instance's light) or with one marker per block (one mesh per block), as on the later versions.
@Mixin(PaintingRenderer.class)
public abstract class PaintingRendererMixin {

	@Unique
	private static boolean dro$capturing;
	// While capturing: false answers 0 for every block, true answers 1, 2, 3, ... in lookup order.
	@Unique
	private static boolean dro$markers;
	@Unique
	private static int dro$nextMarker;
	@Unique
	private static boolean dro$outlined;
	@Unique
	private static List<BlockPos> dro$recording;
	// Paintings never move, so the blocks their lights come from are fixed.
	@Unique
	private static final Map<Painting, BlockPos[]> DRO_POSITIONS = new WeakHashMap<>();

	@Invoker("renderPainting")
	abstract void dro$renderPainting(
			PoseStack poseStack, VertexConsumer consumer, Painting painting, int width, int height, TextureAtlasSprite front, TextureAtlasSprite back);

	@Inject(
			method = "render(Lnet/minecraft/world/entity/decoration/Painting;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At("HEAD"),
			require = 0)
	private void dro$rememberBuffer(Painting painting, float yaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int light, CallbackInfo ci) {
		dro$outlined = buffer instanceof OutlineBufferSource;
	}

	@Redirect(
			method = "renderPainting(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/world/entity/decoration/Painting;IILnet/minecraft/client/renderer/texture/TextureAtlasSprite;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/client/renderer/LevelRenderer;getLightColor(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;)I"),
			require = 0)
	private int dro$light(BlockAndTintGetter level, BlockPos pos) {
		if (dro$capturing) return dro$markers ? ++dro$nextMarker : 0;
		if (dro$recording != null) dro$recording.add(pos.immutable());
		return LevelRenderer.getLightColor(level, pos);
	}

	@Unique
	private static RenderType dro$layer() {
		return RenderType.entitySolid(Minecraft.getInstance().getPaintingTextures().getBackSprite().atlasLocation());
	}

	@Inject(
			method = "renderPainting(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/world/entity/decoration/Painting;IILnet/minecraft/client/renderer/texture/TextureAtlasSprite;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V",
			at = @At("RETURN"),
			require = 0)
	private void dro$recorded(
			PoseStack poseStack, VertexConsumer consumer, Painting painting, int width, int height,
			TextureAtlasSprite front, TextureAtlasSprite back, CallbackInfo ci) {
		if (dro$recording != null) {
			DRO_POSITIONS.put(painting, dro$recording.toArray(new BlockPos[0]));
			dro$recording = null;
		}
	}

	@Inject(
			method = "renderPainting(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/world/entity/decoration/Painting;IILnet/minecraft/client/renderer/texture/TextureAtlasSprite;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V",
			at = @At("HEAD"),
			cancellable = true,
			require = 0)
	private void dro$instance(
			PoseStack poseStack,
			VertexConsumer consumer,
			Painting painting,
			int width,
			int height,
			TextureAtlasSprite front,
			TextureAtlasSprite back,
			CallbackInfo ci) {
		if (dro$capturing) return;
		DroStats.placedEntityRendered();

		BlockPos[] positions = DRO_POSITIONS.get(painting);
		if (positions == null) {
			// First sighting: vanilla draws it, and the redirect above records where its light comes from.
			dro$recording = new ArrayList<>();
			return;
		}
		int[] lightCoordsMap = new int[positions.length];
		for (int i = 0; i < positions.length; i++) lightCoordsMap[i] = LevelRenderer.getLightColor(painting.level(), positions[i]);

		int light = lightCoordsMap.length == 0 ? 0 : lightCoordsMap[0];
		boolean uniform = true;
		for (int value : lightCoordsMap) {
			if (value != light) {
				uniform = false;
				break;
			}
		}

		int outline = dro$outlined ? 1 : 0;
		if (!uniform) {
			if (dro$instanceSegments(poseStack, painting, lightCoordsMap, width, height, front, back, outline)) {
				DroStats.placedEntityInstanced();
				ci.cancel();
			}
			return;
		}

		DisplayMeshKey key = new DisplayMeshKey.Painting(front.contents().name(), width, height);
		int known = EntityInstancing.known(
				"painting", DroConfig.get().instancing.placedEntities, key, poseStack.last(), light, OverlayTexture.NO_OVERLAY, outline);
		boolean instanced = known != DisplayInstanceManager.KNOWN_UNBUILT
				? known == DisplayInstanceManager.KNOWN_INSTANCED
				: EntityInstancing.submit(
				"painting",
				DroConfig.get().instancing.placedEntities,
				key,
				(captureStack, buffers) -> {
					CapturingBufferSource source = new CapturingBufferSource(buffers);
					dro$capturing = true;
					dro$markers = false;
					try {
						dro$renderPainting(captureStack, source.getBuffer(dro$layer()), painting, width, height, front, back);
					} finally {
						dro$capturing = false;
					}
					return true;
				},
				poseStack.last(),
				light,
				OverlayTexture.NO_OVERLAY,
				outline);

		if (instanced) {
			DroStats.placedEntityInstanced();
			ci.cancel();
		}
	}

	@Unique
	private boolean dro$instanceSegments(
			PoseStack poseStack, Painting painting, int[] lightCoordsMap, int width, int height,
			TextureAtlasSprite front, TextureAtlasSprite back, int outline) {
		DisplayInstanceManager manager = DisplayInstancing.manager();
		if (!EntityInstancing.allowed("painting", DroConfig.get().instancing.placedEntities, outline)) return false;
		if (!manager.isCollecting()) return false;

		DisplayMesh[] meshes = new DisplayMesh[lightCoordsMap.length];
		for (int i = 0; i < meshes.length; i++) {
			final int segment = i;
			DisplayMeshKey key = new DisplayMeshKey.PaintingSegment(front.contents().name(), width, height, i);
			DisplayMesh known = manager.cache().known(key);
			if (known != null) {
				meshes[i] = known.isSupported() ? known : null;
			} else meshes[i] = manager.cache().get(
					key,
					(captureStack, buffers) -> {
						CapturingBufferSource source = new CapturingBufferSource(buffers);
						dro$capturing = true;
						dro$markers = true;
						dro$nextMarker = 0;
						try {
							dro$renderPainting(captureStack, source.getBuffer(dro$layer()), painting, width, height, front, back);
						} finally {
							dro$capturing = false;
						}
						buffers.keepOnlyLight(segment + 1);
						return true;
					});
			if (meshes[i] == null) {
				manager.cache().countSkip("painting: a block of it did not capture");
				return false;
			}
		}

		for (int i = 0; i < meshes.length; i++) {
			manager.submitMesh(
					meshes[i], poseStack.last(), lightCoordsMap[i], OverlayTexture.NO_OVERLAY, DisplayInstanceManager.NO_TINT);
		}
		return true;
	}
}
*///?}
