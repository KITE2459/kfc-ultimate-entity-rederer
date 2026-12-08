package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21 {

import com.mojang.blaze3d.platform.NativeImage;
import kite.ultimateentityrenderer.client.cache.CapturingVertexConsumer;
import kite.ultimateentityrenderer.client.mixin.SpriteContentsAccessor;
//? if >=26.1 {
import net.fabricmc.fabric.api.client.renderer.v1.sprite.SpriteFinder;
//?} else {
/*import net.fabricmc.fabric.api.renderer.v1.model.SpriteFinder;
*///?}
import net.minecraft.client.Minecraft;
//? if >=1.21.11 {
import net.minecraft.client.renderer.rendertype.RenderType;
//?} else {
/*import net.minecraft.client.renderer.RenderType;
*///?}
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlas;
//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}

/**
 * Finds which animated atlas sprites a captured layer samples.
 *
 * <p>Works off the captured UVs rather than the model, so it applies uniformly to block, item and
 * text displays without knowing which it is looking at: every quad's UV centre is resolved back to
 * its atlas sprite.
 *
 * <p>An animated sprite does not move within the atlas - the animation replaces the pixels of a
 * fixed region - so baked UVs stay correct and such a mesh can be instanced like any other. The one
 * thing it needs is for the sprite to keep being advanced, which is why these are collected rather
 * than merely counted.
 */
public final class AnimatedSpriteScan {
	private AnimatedSpriteScan() {
	}

	/** Returned when the atlas could not be inspected, so the caller must not assume anything. */
	public static final TextureAtlasSprite[] UNKNOWN = new TextureAtlasSprite[0];

	private static final TextureAtlasSprite[] NONE = new TextureAtlasSprite[0];

	/**
	 * @return the distinct animated sprites this layer samples, empty when there are none, or
	 * {@link #UNKNOWN} (identity-comparable) when the atlas could not be read.
	 */
	public static TextureAtlasSprite[] collect(RenderLayerInfo info, float[] floats, int vertexCount) {
		return collect(info.hasTexture() ? info.textureId() : null, floats, vertexCount);
	}

	/**
	 * As {@link #collect(RenderLayerInfo, float[], int)}, for callers holding only the layer.
	 *
	 * <p>Deliberately not routed through {@link RenderLayerInfo#resolve}: that reports a layer as
	 * undescribable based on instancing settings, which have no business deciding whether the CPU
	 * cache can tell an animated sprite from a static one.
	 */
	public static TextureAtlasSprite[] collect(RenderType layer, float[] floats, int vertexCount) {
		return collect(RenderLayerInfo.textureOf(layer).orElse(null), floats, vertexCount);
	}

	//? if >=1.21.11 {
	private static TextureAtlasSprite[] collect(Identifier textureId, float[] floats, int vertexCount) {
	//?} else {
	/*private static TextureAtlasSprite[] collect(ResourceLocation textureId, float[] floats, int vertexCount) {
	*///?}
		if (textureId == null) return NONE;

		SpriteFinder finder;
		try {
			// The lookup vanilla's texture phase makes, so a layer's id resolves here the way it
			// does when the layer draws. It never throws for an unknown id, so failing the type
			// test is a definite "not an atlas" rather than a lookup that did not work.
			TextureAtlas atlas = atlasOf(textureId);
			if (atlas == null) {
				// A standalone texture has no sprites, so nothing here can be sprite animated.
				return NONE;
			}

			// TextureAtlas implements FabricSpriteAtlasTexture, so this is the same lookup as
			// the deprecated SpriteFinder.get(atlas) without the warning.
			finder = finderOf(atlas);
		} catch (Throwable ignored) {
			return UNKNOWN;
		}

		int stride = CapturingVertexConsumer.FLOATS;
		java.util.Set<TextureAtlasSprite> found = null;

		for (int quad = 0; quad + 3 < vertexCount; quad += 4) {
			float u = 0.0F;
			float v = 0.0F;

			for (int corner = 0; corner < 4; corner++) {
				int offset = (quad + corner) * stride;
				u += floats[offset + 3];
				v += floats[offset + 4];
			}

			TextureAtlasSprite sprite = finder.find(u * 0.25F, v * 0.25F);
			if (sprite != null && isAnimated(sprite)) {
				// Allocated only once something animated turns up, which is almost never.
				if (found == null) found = new java.util.LinkedHashSet<>(2);
				found.add(sprite);
			}
		}

		return found == null ? NONE : found.toArray(new TextureAtlasSprite[0]);
	}

	private static SpriteFinder finderOf(TextureAtlas atlas) {
		//? if >=1.21.5 {
		return atlas.spriteFinder();
		//?} else {
		/*return SpriteFinder.get(atlas);
		*///?}
	}

	/** Per sprite or per standalone texture id; an item model asks about one sprite for every quad. */
	private static final java.util.Map<Object, Boolean> TRANSLUCENT = new java.util.HashMap<>();

	/** Resource reload: the pixels may be another pack's now. */
	public static void forgetTranslucency() {
		TRANSLUCENT.clear();
	}

	//? if >=26.4 {
	/*private static TextureAtlas atlasOf(Identifier textureId) {
		TextureAtlas[] found = new TextureAtlas[1];
		Minecraft.getInstance().getAtlasManager().forEach((id, atlas) -> {
			if (atlas.location().equals(textureId)) found[0] = atlas;
		});
		return found[0];
	}
	*///?} else if >=1.21.11 {
	private static TextureAtlas atlasOf(Identifier textureId) {
		return Minecraft.getInstance().getTextureManager().getTexture(textureId) instanceof TextureAtlas atlas ? atlas : null;
	}
	//?} else {
	/*private static TextureAtlas atlasOf(ResourceLocation textureId) {
		return Minecraft.getInstance().getTextureManager().getTexture(textureId) instanceof TextureAtlas atlas ? atlas : null;
	}
	*///?}

	/**
	 * Whether a blended layer samples a texture with half-transparent pixels. Those have to be sorted against
	 * each other and against water and glass, which vanilla does and one instanced draw cannot.
	 *
	 * <p>The pixels decide, not the layer: player models are built on a blended layer and are all but binary.
	 * A texture with no file or sprite behind it (a downloaded skin) cannot be read and counts as opaque.
	 */
	public static boolean translucent(RenderLayerInfo info, float[] floats, int vertexCount) {
		try {
			TextureAtlas atlas = atlasOf(info.textureId());
			if (atlas == null) {
				return TRANSLUCENT.computeIfAbsent(info.textureId(), id -> fileIsTranslucent(info, info.alphaCutout()));
			}
			SpriteFinder finder = finderOf(atlas);
			int stride = CapturingVertexConsumer.FLOATS;
			for (int quad = 0; quad + 3 < vertexCount; quad += 4) {
				float u = 0.0F;
				float v = 0.0F;
				for (int corner = 0; corner < 4; corner++) {
					int offset = (quad + corner) * stride;
					u += floats[offset + 3];
					v += floats[offset + 4];
				}
				TextureAtlasSprite sprite = finder.find(u * 0.25F, v * 0.25F);
				if (sprite != null && TRANSLUCENT.computeIfAbsent(sprite, s -> hasPartialAlpha(
						((SpriteContentsAccessor) (Object) sprite.contents()).dro$originalImage(), info.alphaCutout()))) {
					return true;
				}
			}
		} catch (Throwable ignored) {
			// cannot tell: instance as before
		}
		return false;
	}

	private static boolean fileIsTranslucent(RenderLayerInfo info, float cutout) {
		var resource = Minecraft.getInstance().getResourceManager().getResource(info.textureId());
		if (resource.isEmpty()) return false;
		try (var stream = resource.get().open(); NativeImage image = NativeImage.read(stream)) {
			return hasPartialAlpha(image, cutout);
		} catch (java.io.IOException ignored) {
			return false;
		}
	}

	/** A pixel the shader keeps (not below the cutout) that is visibly neither clear nor solid. */
	private static boolean hasPartialAlpha(NativeImage image, float cutout) {
		int lowest = Math.max(1, (int) Math.ceil(cutout * 255.0F));
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				// Alpha is the top byte in both pixel orders.
				//? if >=1.21.2 {
				int alpha = image.getPixel(x, y) >>> 24;
				//?} else {
				/*int alpha = image.getPixelRGBA(x, y) >>> 24;
				*///?}
				if (alpha >= lowest && alpha < 250) return true;
			}
		}
		return false;
	}

	private static boolean isAnimated(TextureAtlasSprite sprite) {
		try {
			// A sprite without an animation reports exactly one distinct frame.
			//? if >=26.2 {
			return sprite.isAnimated();
			//?} else if >=1.21.9 {
			/*return sprite.contents().isAnimated();
			*///?} else {
			/*return sprite.contents().createTicker() != null;
			*///?}
		} catch (Throwable ignored) {
			return true;
		}
	}
}
//?}
