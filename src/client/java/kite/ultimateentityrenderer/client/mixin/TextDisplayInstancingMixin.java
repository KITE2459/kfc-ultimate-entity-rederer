package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21 {

import com.mojang.blaze3d.vertex.PoseStack;
import kite.ultimateentityrenderer.client.DroConfig;
import kite.ultimateentityrenderer.client.DroStats;
import kite.ultimateentityrenderer.client.cache.CapturedBlockModel;
//? if >=1.21.9 {
import kite.ultimateentityrenderer.client.cache.CapturingSubmitNodeCollector;
//?} else {
/*import kite.ultimateentityrenderer.client.cache.CapturingBufferSource;
*///?}
import kite.ultimateentityrenderer.client.cache.CapturingVertexConsumer;
import kite.ultimateentityrenderer.client.duck.Ducks;
import kite.ultimateentityrenderer.client.instancing.DisplayInstanceManager;
import kite.ultimateentityrenderer.client.instancing.DisplayInstancing;
import kite.ultimateentityrenderer.client.instancing.DisplayMeshKey;
//? if >=1.21 {
import kite.ultimateentityrenderer.client.instancing.StaticDisplays;
//?}
import kite.ultimateentityrenderer.client.instancing.RenderLayerInfo;
import net.minecraft.client.Minecraft;
//? if >=1.21.9 {
import net.minecraft.client.renderer.SubmitNodeCollector;
//?} else {
/*import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.OutlineBufferSource;
*///?}
import net.minecraft.client.renderer.entity.DisplayRenderer;
//? if >=1.21.2 {
import net.minecraft.client.renderer.entity.state.TextDisplayEntityRenderState;
//?}
//? if >=1.21.11 {
import net.minecraft.client.renderer.rendertype.RenderType;
//?} else {
/*import net.minecraft.client.renderer.RenderType;
*///?}
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Text displays instance too, with one wrinkle the other two do not have.
 *
 * <p>A text display bakes two things into its vertex colours that change every frame: the glyph
 * opacity and the background colour, both interpolated. Freezing them into the mesh would freeze the
 * fade. So the capture is flattened - glyphs to full alpha, the background quad to white - and the
 * real colours are supplied per instance, per layer. Two signs showing the same words then share one
 * mesh even while fading at different rates.
 *
 * <p>Batching is weaker here than for blocks and items, because displays rarely share wording. The
 * win is elsewhere: vanilla walks the string and rebuilds every glyph quad on every frame, and that
 * becomes a one-off.
 */
@Mixin(DisplayRenderer.TextDisplayRenderer.class)
public abstract class TextDisplayInstancingMixin {

	@Unique
	private static boolean dro$capturing;

	//? if >=1.21.9 {
	@Inject(
			method = "submitInner(Lnet/minecraft/client/renderer/entity/state/TextDisplayEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IF)V",
			at = @At("HEAD"),
			cancellable = true)
	private void dro$instance(
			TextDisplayEntityRenderState state,
			PoseStack poseStack,
			SubmitNodeCollector collector,
			int lightCoords,
			float progress,
			CallbackInfo ci) {
	//?} else if >=1.21.2 {
	/*@Inject(
			method = "renderInner(Lnet/minecraft/client/renderer/entity/state/TextDisplayEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IF)V",
			at = @At("HEAD"),
			cancellable = true)
	private void dro$instance(
			TextDisplayEntityRenderState state,
			PoseStack poseStack,
			MultiBufferSource bufferSource,
			int lightCoords,
			float progress,
			CallbackInfo ci) {
	*///?} else {
	/*@Inject(
			method = "renderInner(Lnet/minecraft/world/entity/Display$TextDisplay;Lnet/minecraft/world/entity/Display$TextDisplay$TextRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IF)V",
			at = @At("HEAD"),
			cancellable = true)
	private void dro$instance(
			Display.TextDisplay entity,
			Display.TextDisplay.TextRenderState sub,
			PoseStack poseStack,
			MultiBufferSource bufferSource,
			int lightCoords,
			float progress,
			CallbackInfo ci) {
	*///?}
		if (dro$capturing) return;
		DroStats.textDisplayRendered();

		if (!DisplayInstancing.isActive()) {
			DisplayInstancing.manager().cache().countSkip("text: instancing inactive");
			return;
		}
		if (!DroConfig.get().instancing.textDisplays) return;
		//? if >=1.21.9 {
		if (state.outlineColor != 0) {
			DisplayInstancing.manager().cache().countSkip("text: glowing");
			return;
		}
		//?} else {
		/*if (bufferSource instanceof OutlineBufferSource) {
			DisplayInstancing.manager().cache().countSkip("text: glowing");
			return;
		}
		*///?}

		//? if >=1.21.2 {
		Display.TextDisplay.TextRenderState data = state.textRenderState;
		if (data == null || state.cachedInfo == null) {
		//?} else {
		/*Display.TextDisplay.TextRenderState data = sub;
		if (data == null) {
		*///?}
			DisplayInstancing.manager().cache().countSkip("text: no data");
			return;
		}

		// text_opacity is a byte. Vanilla does (byte) get(), then (opacity << 24) | 0xFFFFFF, so the
		// common value of -1 means fully opaque - clamping it as a plain int would read as zero and
		// the text would vanish outright.
		int glyphAlpha = ((byte) data.textOpacity().get(progress)) & 0xFF;
		// Vanilla routes this through Font's transparency tweak, which forces full alpha when the top
		// six bits are clear, so opacity 0-3 draws opaque rather than vanishing.
		if (glyphAlpha < 4) glyphAlpha = 0xFF;
		int glyphTint = (glyphAlpha << 24) | 0x00FFFFFF;

		int backgroundColor = dro$backgroundColor(data, progress);
		boolean visibleBackground = (backgroundColor >>> 24) != 0;

		//? if >=26.2 {
		// 26.3 vanilla sorts the background and glyph quads of a text together by distance, so faded glyphs farther from
		// the camera than the middle of their background are drawn without it. That takes a sort per quad per frame
		// to reproduce; vanilla draws these itself. 26.2 under Improved Transparency loses the background there too.
		// A blank panel has no glyphs. Under Improved Transparency faded glyphs are vanilla's with or without one.
		boolean vanillaFaded = true;
		//? if <26.3 {
		/*vanillaFaded = Minecraft.getInstance().options.improvedTransparency().get();
		*///?}
		if (vanillaFaded && glyphAlpha < 255
				&& (visibleBackground || Minecraft.getInstance().options.improvedTransparency().get()) && !data.text().getString().isBlank()) {
			DisplayInstancing.manager().cache().countSkip("text: faded over a background");
			return;
		}
		//?}

		DisplayRenderer.TextDisplayRenderer self = Ducks.cast(this);

		// Keyed on whether a background quad exists at all: vanilla gates it on the whole colour being
		// non-zero, so the key has to use the same test.
		DisplayMeshKey key = new DisplayMeshKey.TextContent(data.text(), data.lineWidth(), data.flags(), backgroundColor != 0);

		// Almost always the mesh was decided on an earlier frame; only a first sighting needs a capture built.
		int known = DisplayInstancing.manager().submitKnown(
				key, poseStack.last(), lightCoords, OverlayTexture.NO_OVERLAY, glyphTint, backgroundColor);
		boolean instanced = known != DisplayInstanceManager.KNOWN_UNBUILT
				? known == DisplayInstanceManager.KNOWN_INSTANCED
				: DisplayInstancing.manager().submit(
				key,
				(captureStack, buffers) -> {
					//? if >=1.21.9 {
					CapturingSubmitNodeCollector capture = new CapturingSubmitNodeCollector(buffers);
					dro$capturing = true;
					try {
						self.submitInner(state, captureStack, capture, CapturedBlockModel.CAPTURE_LIGHT, progress);
					} finally {
						dro$capturing = false;
					}
					return !capture.unsupported();
					//?} else if >=1.21.2 {
					/*CapturingBufferSource capture = new CapturingBufferSource(buffers);
					dro$capturing = true;
					try {
						self.renderInner(state, captureStack, capture, CapturedBlockModel.CAPTURE_LIGHT, progress);
					} finally {
						dro$capturing = false;
					}
					return true;
					*///?} else {
					/*CapturingBufferSource capture = new CapturingBufferSource(buffers);
					dro$capturing = true;
					try {
						self.renderInner(entity, sub, captureStack, capture, CapturedBlockModel.CAPTURE_LIGHT, progress);
					} finally {
						dro$capturing = false;
					}
					return true;
					*///?}
				},
				TextDisplayInstancingMixin::dro$flattenColors,
				// A fully transparent background still produces a quad in vanilla, and that quad
				// writes depth. It contributes no colour, so drop it outright.
				info -> !(dro$isBackground(info) && !visibleBackground),
				poseStack.last(),
				lightCoords,
				OverlayTexture.NO_OVERLAY,
				glyphTint,
				backgroundColor);

		if (instanced) {
			DroStats.textDisplayInstanced();
			//? if >=1.21 {
			StaticDisplays.instanced();
			//?}
			ci.cancel();
		}
	}

	/**
	 * Mirrors vanilla: with the default-background flag the colour comes from the player's chat
	 * background opacity option rather than the entity, so it can change without the entity changing.
	 */
	@Unique
	private static int dro$backgroundColor(Display.TextDisplay.TextRenderState data, float progress) {
		boolean useDefault = (data.flags() & Display.TextDisplay.FLAG_USE_DEFAULT_BACKGROUND) != 0;

		if (useDefault) {
			//? if >=26.2 {
			float opacity = Minecraft.getInstance().gameRenderer.gameRenderState().optionsRenderState.getBackgroundOpacity(0.25F);
			//?} else {
			/*float opacity = Minecraft.getInstance().options.getBackgroundOpacity(0.25F);
			*///?}
			return (int) (opacity * 255.0F) << 24;
		}

		return data.backgroundColor().get(progress);
	}

	/** The background quad is captured as a layer of its own; see {@code LayerBuffers#getBackgroundBuffer}. */
	@Unique
	private static boolean dro$isBackground(RenderLayerInfo info) {
		return info.background();
	}

	@Unique
	private static void dro$flattenColors(RenderType layer, boolean background, int[] packedColors, int vertexCount) {

		for (int vertex = 0; vertex < vertexCount; vertex++) {
			int offset = vertex * CapturingVertexConsumer.INTS;
			packedColors[offset] = background
					? 0xFFFFFFFF
					: (packedColors[offset] | 0xFF000000);
		}
	}
}
//?}
