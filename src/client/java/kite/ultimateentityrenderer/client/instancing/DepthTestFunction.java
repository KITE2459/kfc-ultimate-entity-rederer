package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21 && <1.21.5 {
/*// 1.21.4 has no pipelines: layers are described by their render state shards, and these stand-ins carry
// what a 1.21.5 pipeline would have said, under the names the shared code uses.
public enum DepthTestFunction {
	NO_DEPTH_TEST(519),
	EQUAL_DEPTH_TEST(514),
	LEQUAL_DEPTH_TEST(515),
	LESS_DEPTH_TEST(513),
	GREATER_DEPTH_TEST(516);

	final int gl;

	DepthTestFunction(int gl) {
		this.gl = gl;
	}
}
*///?}
