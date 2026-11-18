package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21.6 {
//?} else if >=1.21.5 {
/*import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.textures.GpuTexture;

import java.util.Map;
import java.util.WeakHashMap;

// 1.21.5 binds a GpuTexture, and the raw GL draw needs its GL name; this carries it. One per texture,
// so draws can be grouped by comparing views.
public final class GpuTextureView {
	private static final Map<GpuTexture, GpuTextureView> VIEWS = new WeakHashMap<>();

	final int glId;
	private final GlTexture texture;

	private GpuTextureView(GlTexture texture) {
		this.glId = texture.glId();
		this.texture = texture;
	}

	static GpuTextureView of(GpuTexture texture) {
		return VIEWS.computeIfAbsent(texture, t -> new GpuTextureView((GlTexture) t));
	}

	// 1.21.5 keeps a texture's filter and wrap modes on the object and only writes them to GL when its own
	// encoder binds the texture. A texture that only we draw (once instancing has taken it over) would otherwise
	// keep GL's defaults, bilinear magnification included. The texture must be bound.
	void flush() {
		texture.flushModeChanges();
	}
}
*///?} else if >=1.21 {
/*import java.util.HashMap;
import java.util.Map;

// 1.21.4 has plain GL texture ids; this carries one. One per id, so draws can be grouped by comparing views.
public final class GpuTextureView {
	private static final Map<Integer, GpuTextureView> VIEWS = new HashMap<>();

	final int glId;

	private GpuTextureView(int glId) {
		this.glId = glId;
	}

	static GpuTextureView of(int glId) {
		return VIEWS.computeIfAbsent(glId, GpuTextureView::new);
	}

	// 1.21.4 and older set a texture's parameters on the GL object when they change; nothing to apply here.
	void flush() {
	}
}
*///?}
