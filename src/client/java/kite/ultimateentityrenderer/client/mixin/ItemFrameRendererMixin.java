package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.4 {

import kite.ultimateentityrenderer.client.duck.DroKeyHolder;
import kite.ultimateentityrenderer.client.instancing.DisplayMeshKey;
import kite.ultimateentityrenderer.client.instancing.ItemEntityKeys;
//? if >=1.21.11 && <26.1 {
/*import net.minecraft.client.renderer.rendertype.RenderType;
*///?} else if >=1.21.9 && <26.1 {
/*import net.minecraft.client.renderer.RenderType;
*///?}
import net.minecraft.client.renderer.entity.ItemFrameRenderer;
import net.minecraft.client.renderer.entity.state.ItemFrameRenderState;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tags both things an item frame draws: the item inside it (the ordinary item path) and the frame's own
 * block model. A framed map goes through the map renderer and never reaches the item submit at all.
 */
@Mixin(ItemFrameRenderer.class)
public abstract class ItemFrameRendererMixin {

	@Inject(
			method = "extractRenderState(Lnet/minecraft/world/entity/decoration/ItemFrame;Lnet/minecraft/client/renderer/entity/state/ItemFrameRenderState;F)V",
			at = @At("RETURN"))
	private void dro$recordKey(ItemFrame entity, ItemFrameRenderState state, float partialTicks, CallbackInfo ci) {
		ItemEntityKeys.tag(state.item, entity.getItem(), ItemDisplayContext.FIXED);

		//? if >=26.1 {
		// An invisible frame has an empty model and nothing to draw.
		((DroKeyHolder) state.frameModel).dro$setKey(
				state.frameModel.isEmpty() ? null : new DisplayMeshKey.Frame(state.isGlowFrame, state.mapId != null));
		//?}
	}

	//? if >=1.21.11 {
	private static final String DRO_FRAME_TARGET = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitBlockModel(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;Lnet/minecraft/client/renderer/block/model/BlockStateModel;FFFIII)V";
	//?} else if >=1.21.9 {
	/*private static final String DRO_FRAME_TARGET = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitBlockModel(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/RenderType;Lnet/minecraft/client/renderer/block/model/BlockStateModel;FFFIII)V";
	*///?}

	//? if >=1.21.9 && <26.1 {
	/*// Before 26.1 the frame is not a render-state object: submit() hands its block model straight to the
	// collector. The state is remembered here so the redirect below can key the mesh.
	private static final DisplayMeshKey[] DRO_FRAMES = {
			new DisplayMeshKey.Frame(false, false), new DisplayMeshKey.Frame(false, true),
			new DisplayMeshKey.Frame(true, false), new DisplayMeshKey.Frame(true, true)};
	private static ItemFrameRenderState dro$state;

	@Inject(
			method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemFrameRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
			at = @At("HEAD"))
	private void dro$rememberState(ItemFrameRenderState state, com.mojang.blaze3d.vertex.PoseStack poseStack,
			net.minecraft.client.renderer.SubmitNodeCollector collector,
			net.minecraft.client.renderer.state.CameraRenderState camera, CallbackInfo ci) {
		dro$state = state;
	}

	// Fabric's renderer API @Redirects this same call (to draw mesh models), and a second @Redirect of one call
	// cannot be applied; @WrapOperation composes with it and wraps whatever the call has become.
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(
			method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemFrameRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
			at = @At(
					value = "INVOKE",
					target = DRO_FRAME_TARGET),
			require = 0)
	private void dro$instanceFrame(
			net.minecraft.client.renderer.SubmitNodeCollector collector, com.mojang.blaze3d.vertex.PoseStack poseStack,
			RenderType renderType,
			net.minecraft.client.renderer.block.model.BlockStateModel model,
			float r, float g, float b, int light, int overlay, int outline,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
		ItemFrameRenderState state = dro$state;
		boolean enabled = kite.ultimateentityrenderer.client.DroConfig.get().instancing.placedEntities;
		if (state != null) {
			DisplayMeshKey key = DRO_FRAMES[(state.isGlowFrame ? 2 : 0) + (state.mapId != null ? 1 : 0)];
			kite.ultimateentityrenderer.client.DroStats.placedEntityRendered();
			int known = kite.ultimateentityrenderer.client.instancing.EntityInstancing.known(
					"frame", enabled, key, poseStack.last(), light, overlay, outline);
			boolean instanced = known != kite.ultimateentityrenderer.client.instancing.DisplayInstanceManager.KNOWN_UNBUILT
					? known == kite.ultimateentityrenderer.client.instancing.DisplayInstanceManager.KNOWN_INSTANCED
					: kite.ultimateentityrenderer.client.instancing.EntityInstancing.submit(
					"frame", enabled, key,
					(captureStack, buffers) -> {
						kite.ultimateentityrenderer.client.cache.CapturingSubmitNodeCollector capture =
								new kite.ultimateentityrenderer.client.cache.CapturingSubmitNodeCollector(buffers);
						capture.submitBlockModel(captureStack, renderType, model, r, g, b,
								kite.ultimateentityrenderer.client.cache.CapturedBlockModel.CAPTURE_LIGHT,
								net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, 0);
						return !capture.unsupported();
					},
					poseStack.last(), light, overlay, outline);
			if (instanced) {
				kite.ultimateentityrenderer.client.DroStats.placedEntityInstanced();
				return;
			}
		}
		original.call(collector, poseStack, renderType, model, r, g, b, light, overlay, outline);
	}
	*///?}

	//? if >=1.21.5 && <1.21.9 {
	/*private static final DisplayMeshKey[] DRO_FRAMES = {
			new DisplayMeshKey.Frame(false, false), new DisplayMeshKey.Frame(false, true),
			new DisplayMeshKey.Frame(true, false), new DisplayMeshKey.Frame(true, true)};
	private static ItemFrameRenderState dro$state;
	private static com.mojang.blaze3d.vertex.PoseStack dro$poseStack;
	private static int dro$light;
	private static boolean dro$outlined;

	// Immediate mode: render() fetches one buffer for the frame's model and writes the model into it. Fabric's
	// renderer API already redirects that write (to draw mesh models), and two redirects of one call cannot
	// coexist, so the buffer fetch is what is taken over: when the frame is instanced, the model is written
	// into a buffer that discards it. The pose is already set up when the buffer is fetched.
	// ponytail: the model is still walked into the discarding buffer, so only the GPU side is saved; stopping
	// the walk would need the call Fabric holds.
	@Inject(
			method = "render(Lnet/minecraft/client/renderer/entity/state/ItemFrameRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At("HEAD"),
			require = 0)
	private void dro$rememberState(ItemFrameRenderState state, com.mojang.blaze3d.vertex.PoseStack poseStack,
			net.minecraft.client.renderer.MultiBufferSource buffer, int light, CallbackInfo ci) {
		dro$state = state;
		dro$poseStack = poseStack;
		dro$light = light;
		dro$outlined = buffer instanceof net.minecraft.client.renderer.OutlineBufferSource;
	}

	@Inject(
			method = "render(Lnet/minecraft/client/renderer/entity/state/ItemFrameRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At("RETURN"),
			require = 0)
	private void dro$forgetState(ItemFrameRenderState state, com.mojang.blaze3d.vertex.PoseStack poseStack,
			net.minecraft.client.renderer.MultiBufferSource buffer, int light, CallbackInfo ci) {
		dro$state = null;
		dro$poseStack = null;
	}

	@org.spongepowered.asm.mixin.injection.Redirect(
			method = "render(Lnet/minecraft/client/renderer/entity/state/ItemFrameRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/client/renderer/MultiBufferSource;getBuffer(Lnet/minecraft/client/renderer/RenderType;)Lcom/mojang/blaze3d/vertex/VertexConsumer;"),
			require = 0)
	private com.mojang.blaze3d.vertex.VertexConsumer dro$frameBuffer(
			net.minecraft.client.renderer.MultiBufferSource buffer, net.minecraft.client.renderer.RenderType type) {
		ItemFrameRenderState state = dro$state;
		com.mojang.blaze3d.vertex.PoseStack poseStack = dro$poseStack;
		if (state == null || poseStack == null) return buffer.getBuffer(type);
		dro$state = null;

		boolean enabled = kite.ultimateentityrenderer.client.DroConfig.get().instancing.placedEntities;
		DisplayMeshKey key = DRO_FRAMES[(state.isGlowFrame ? 2 : 0) + (state.mapId != null ? 1 : 0)];
		com.mojang.blaze3d.vertex.PoseStack.Pose pose = poseStack.last();
		int light = dro$light;
		int outline = dro$outlined ? 1 : 0;
		kite.ultimateentityrenderer.client.DroStats.placedEntityRendered();
		int known = kite.ultimateentityrenderer.client.instancing.EntityInstancing.known(
				"frame", enabled, key, pose, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, outline);
		boolean instanced = known != kite.ultimateentityrenderer.client.instancing.DisplayInstanceManager.KNOWN_UNBUILT
				? known == kite.ultimateentityrenderer.client.instancing.DisplayInstanceManager.KNOWN_INSTANCED
				: kite.ultimateentityrenderer.client.instancing.EntityInstancing.submit(
				"frame", enabled, key,
				(captureStack, buffers) -> {
					var source = new kite.ultimateentityrenderer.client.cache.CapturingBufferSource(buffers);
					net.minecraft.client.renderer.block.model.BlockStateModel model = net.minecraft.client.Minecraft.getInstance()
							.getBlockRenderer()
							.getBlockModel(net.minecraft.client.resources.model.BlockStateDefinitions.getItemFrameFakeState(state.isGlowFrame, state.mapId != null));
					net.minecraft.client.renderer.block.ModelBlockRenderer.renderModel(
							captureStack.last(), source.getBuffer(type), model, 1.0F, 1.0F, 1.0F,
							kite.ultimateentityrenderer.client.cache.CapturedBlockModel.CAPTURE_LIGHT,
							net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
					return true;
				},
				pose, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, outline);
		if (instanced) {
			kite.ultimateentityrenderer.client.DroStats.placedEntityInstanced();
			return kite.ultimateentityrenderer.client.cache.NullVertexConsumer.INSTANCE;
		}
		return buffer.getBuffer(type);
	}
	*///?}
}
//?}
