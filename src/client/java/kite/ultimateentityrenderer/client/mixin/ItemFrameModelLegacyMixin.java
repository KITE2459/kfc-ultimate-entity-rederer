package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.2 && <1.21.5 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import kite.ultimateentityrenderer.client.DroConfig;
import kite.ultimateentityrenderer.client.DroStats;
import kite.ultimateentityrenderer.client.cache.CapturedBlockModel;
import kite.ultimateentityrenderer.client.cache.CapturingBufferSource;
import kite.ultimateentityrenderer.client.instancing.DisplayInstanceManager;
import kite.ultimateentityrenderer.client.instancing.DisplayMeshKey;
import kite.ultimateentityrenderer.client.instancing.EntityInstancing;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.OutlineBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.entity.ItemFrameRenderer;
import net.minecraft.client.renderer.entity.state.ItemFrameRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// The item frame's own model on 1.21.2 to 1.21.4: render() writes it straight into a buffer through the
// block model renderer. The state is remembered at the head so the redirect can key the mesh.
@Mixin(ItemFrameRenderer.class)
public abstract class ItemFrameModelLegacyMixin {
	private static final DisplayMeshKey[] DRO_FRAMES = {
			new DisplayMeshKey.Frame(false, false), new DisplayMeshKey.Frame(false, true),
			new DisplayMeshKey.Frame(true, false), new DisplayMeshKey.Frame(true, true)};
	private static ItemFrameRenderState dro$frameState;
	private static boolean dro$frameOutlined;

	@Inject(
			method = "render(Lnet/minecraft/client/renderer/entity/state/ItemFrameRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At("HEAD"),
			require = 0)
	private void dro$rememberFrame(ItemFrameRenderState state, PoseStack poseStack, MultiBufferSource buffer, int light, CallbackInfo ci) {
		dro$frameState = state;
		dro$frameOutlined = buffer instanceof OutlineBufferSource;
	}

	@Redirect(
			method = "render(Lnet/minecraft/client/renderer/entity/state/ItemFrameRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/client/renderer/block/ModelBlockRenderer;renderModel(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/client/resources/model/BakedModel;FFFII)V"),
			require = 0)
	private void dro$instanceFrame(
			ModelBlockRenderer renderer, PoseStack.Pose pose, VertexConsumer consumer, BlockState blockState, BakedModel model,
			float r, float g, float b, int light, int overlay) {
		ItemFrameRenderState state = dro$frameState;
		boolean enabled = DroConfig.get().instancing.placedEntities;
		if (state != null) {
			DisplayMeshKey key = DRO_FRAMES[(state.isGlowFrame ? 2 : 0) + (state.mapId != null ? 1 : 0)];
			int outline = dro$frameOutlined ? 1 : 0;
			DroStats.placedEntityRendered();
			int known = EntityInstancing.known("frame", enabled, key, pose, light, overlay, outline);
			boolean instanced = known != DisplayInstanceManager.KNOWN_UNBUILT
					? known == DisplayInstanceManager.KNOWN_INSTANCED
					: EntityInstancing.submit(
					"frame", enabled, key,
					(captureStack, buffers) -> {
						CapturingBufferSource source = new CapturingBufferSource(buffers);
						renderer.renderModel(
								captureStack.last(),
								source.getBuffer(RenderType.entitySolidZOffsetForward(TextureAtlas.LOCATION_BLOCKS)),
								blockState, model, r, g, b, CapturedBlockModel.CAPTURE_LIGHT, OverlayTexture.NO_OVERLAY);
						return true;
					},
					pose, light, overlay, outline);
			if (instanced) {
				DroStats.placedEntityInstanced();
				return;
			}
		}
		renderer.renderModel(pose, consumer, blockState, model, r, g, b, light, overlay);
	}
}
*///?}
//? if >=1.21 && <1.21.2 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import kite.ultimateentityrenderer.client.DroConfig;
import kite.ultimateentityrenderer.client.DroStats;
import kite.ultimateentityrenderer.client.cache.CapturedBlockModel;
import kite.ultimateentityrenderer.client.cache.CapturingBufferSource;
import kite.ultimateentityrenderer.client.instancing.DisplayInstanceManager;
import kite.ultimateentityrenderer.client.instancing.DisplayMeshKey;
import kite.ultimateentityrenderer.client.instancing.EntityInstancing;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.OutlineBufferSource;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.entity.ItemFrameRenderer;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.Items;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// The item frame's own model on 1.21 and 1.21.1 (no render state, so the entity is what is remembered): render() writes it straight into a buffer through the
// block model renderer. The state is remembered at the head so the redirect can key the mesh.
@Mixin(ItemFrameRenderer.class)
public abstract class ItemFrameModelLegacyMixin {
	private static final DisplayMeshKey[] DRO_FRAMES = {
			new DisplayMeshKey.Frame(false, false), new DisplayMeshKey.Frame(false, true),
			new DisplayMeshKey.Frame(true, false), new DisplayMeshKey.Frame(true, true)};
	private static ItemFrame dro$frameState;
	private static boolean dro$frameOutlined;

	@Inject(
			method = "render(Lnet/minecraft/world/entity/decoration/ItemFrame;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At("HEAD"),
			require = 0)
	private void dro$rememberFrame(ItemFrame state, float yaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int light, CallbackInfo ci) {
		dro$frameState = state;
		dro$frameOutlined = buffer instanceof OutlineBufferSource;
	}

	@Redirect(
			method = "render(Lnet/minecraft/world/entity/decoration/ItemFrame;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/client/renderer/block/ModelBlockRenderer;renderModel(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/client/resources/model/BakedModel;FFFII)V"),
			require = 0)
	private void dro$instanceFrame(
			ModelBlockRenderer renderer, PoseStack.Pose pose, VertexConsumer consumer, BlockState blockState, BakedModel model,
			float r, float g, float b, int light, int overlay) {
		ItemFrame state = dro$frameState;
		boolean enabled = DroConfig.get().instancing.placedEntities;
		if (state != null) {
			DisplayMeshKey key = DRO_FRAMES[(state.getType() == EntityType.GLOW_ITEM_FRAME ? 2 : 0) + (state.getItem().is(Items.FILLED_MAP) ? 1 : 0)];
			int outline = dro$frameOutlined ? 1 : 0;
			DroStats.placedEntityRendered();
			int known = EntityInstancing.known("frame", enabled, key, pose, light, overlay, outline);
			boolean instanced = known != DisplayInstanceManager.KNOWN_UNBUILT
					? known == DisplayInstanceManager.KNOWN_INSTANCED
					: EntityInstancing.submit(
					"frame", enabled, key,
					(captureStack, buffers) -> {
						CapturingBufferSource source = new CapturingBufferSource(buffers);
						renderer.renderModel(
								captureStack.last(),
								source.getBuffer(Sheets.solidBlockSheet()),
								blockState, model, r, g, b, CapturedBlockModel.CAPTURE_LIGHT, OverlayTexture.NO_OVERLAY);
						return true;
					},
					pose, light, overlay, outline);
			if (instanced) {
				DroStats.placedEntityInstanced();
				return;
			}
		}
		renderer.renderModel(pose, consumer, blockState, model, r, g, b, light, overlay);
	}
}
*///?}
