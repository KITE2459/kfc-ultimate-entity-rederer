package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21.11 {
//?} else {
/*// 1.21.9 and 1.21.10 have no sampler objects: a texture carries its own filter. This stands in so the
// shared code can still carry a "sampler", which is always null here.
public final class GpuSampler {
	private GpuSampler() {
	}
}
*///?}
