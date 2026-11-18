package kite.ultimateentityrenderer.client.duck;

/**
 * Casts a vanilla object to an interface Mixin gave it at runtime.
 *
 * <p>An accessor or duck interface is declared with {@code @Mixin} and only becomes a supertype of
 * its target once Mixin has transformed the class. Nothing in the source says so, so a direct cast
 * does not compile against an unrelated interface, and the usual workaround - going through
 * {@code (Object)} first - compiles but makes every IDE warn that it can only ever throw
 * {@code ClassCastException}. On a final target such as {@code RenderLayer.MultiPhaseParameters}
 * that reads as a certainty rather than a guess, because {@code instanceof} is not even legal there.
 *
 * <p>Routing it through a generic parameter costs nothing at runtime - erasure emits exactly the
 * same checkcast - and turns the warning into the ordinary unchecked one, suppressed here once
 * rather than argued with at every call site.
 */
public final class Ducks {
	private Ducks() {
	}

	/**
	 * @param value a vanilla object whose class carries the mixin; never null
	 * @param <T> the interface the mixin applied; inferred from the assignment target
	 *
	 * <p>Rejects null rather than passing it through. A duck cast of nothing has no meaning, and
	 * stating that here makes the result provably non-null, so callers can dereference it without
	 * every one of them being flagged. Callers that can legitimately see null check for it first.
	 */
	@SuppressWarnings("unchecked")
	public static <T> T cast(Object value) {
		return (T) java.util.Objects.requireNonNull(value, "mixin duck cast of null");
	}
}
