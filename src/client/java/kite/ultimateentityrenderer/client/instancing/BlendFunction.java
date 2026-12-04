package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21 && <1.21.5 {
/*// GL blend factor constants, as 1.21.5's BlendFunction would carry them as enums.
public record BlendFunction(int sourceColor, int destColor, int sourceAlpha, int destAlpha) {
	static final int ONE = 1;
	static final int SRC_ALPHA = 0x302;
	static final int ONE_MINUS_SRC_ALPHA = 0x303;

	public static final BlendFunction TRANSLUCENT = new BlendFunction(SRC_ALPHA, ONE_MINUS_SRC_ALPHA, ONE, ONE_MINUS_SRC_ALPHA);
	public static final BlendFunction ADDITIVE = new BlendFunction(SRC_ALPHA, ONE, SRC_ALPHA, ONE);
	// source colour added to the destination, whose alpha is kept
	public static final BlendFunction GLINT = new BlendFunction(0x300, ONE, 0, ONE);
}
*///?}
