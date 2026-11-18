package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21.5 && <1.21.6 {
/*import com.mojang.blaze3d.opengl.GlStateManager;
*///?} else if >=1.21 && <1.21.5 {
/*import com.mojang.blaze3d.platform.GlStateManager;
*///?}
//? if >=1.21 && <1.21.6 {
/*// GlStateManager moved from blaze3d.platform to blaze3d.opengl in 1.21.5; the raw GL draw goes through this.
final class GlApi {
	private GlApi() {
	}

	static void _glBindBuffer(int target, int buffer) {
		GlStateManager._glBindBuffer(target, buffer);
	}

	static void _glBufferData(int target, java.nio.ByteBuffer data, int usage) {
		GlStateManager._glBufferData(target, data, usage);
	}

	static void _glBufferData(int target, long size, int usage) {
		GlStateManager._glBufferData(target, size, usage);
	}

	static void _glUseProgram(int program) {
		GlStateManager._glUseProgram(program);
	}

	static void _glBindVertexArray(int vao) {
		GlStateManager._glBindVertexArray(vao);
	}

	static void _activeTexture(int unit) {
		GlStateManager._activeTexture(unit);
	}

	static void _bindTexture(int id) {
		GlStateManager._bindTexture(id);
	}

	static void _enableBlend() {
		GlStateManager._enableBlend();
	}

	static void _disableBlend() {
		GlStateManager._disableBlend();
	}

	static void _blendFuncSeparate(int a, int b, int c, int d) {
		GlStateManager._blendFuncSeparate(a, b, c, d);
	}

	static void _colorMask(boolean r, boolean g, boolean b, boolean a) {
		GlStateManager._colorMask(r, g, b, a);
	}

	static void _enableDepthTest() {
		GlStateManager._enableDepthTest();
	}

	static void _disableDepthTest() {
		GlStateManager._disableDepthTest();
	}

	static void _depthFunc(int f) {
		GlStateManager._depthFunc(f);
	}

	static void _depthMask(boolean m) {
		GlStateManager._depthMask(m);
	}

	static void _polygonOffset(float a, float b) {
		GlStateManager._polygonOffset(a, b);
	}

	static void _enablePolygonOffset() {
		GlStateManager._enablePolygonOffset();
	}

	static void _disablePolygonOffset() {
		GlStateManager._disablePolygonOffset();
	}

	static void _enableCull() {
		GlStateManager._enableCull();
	}

	static void _disableCull() {
		GlStateManager._disableCull();
	}
}
*///?}
