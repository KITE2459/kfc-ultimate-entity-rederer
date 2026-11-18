package kite.ultimateentityrenderer.client;

/**
 * Where the frame goes, split by the stages this mod owns.
 *
 * <p>Exists because the answer changes as the mod does. Instancing removed the per-vertex work that
 * used to dominate, so whatever is slowest now is not what was slowest before, and guessing at it
 * has a poor record. These numbers say which stage to look at before any of it is touched.
 *
 * <p>Off by default. When enabled it calls {@code System.nanoTime} twice per display per stage,
 * which is a real cost at several hundred displays - fine for a measurement, not for playing.
 */
public final class DroProfiler {
	private DroProfiler() {
	}

	public enum Section {
		/** Deciding whether a display is on screen, and building the box that decides it. */
		CULLING("cull"),
		/** Capturing a display's geometry and uploading it. Should fall to zero once warm. */
		MESH_BUILD("build"),
		/** Cache lookup plus writing one instance per layer. The per-display cost of instancing. */
		SUBMIT("submit"),
		/** Uploading this frame's instance records and issuing the instanced draws. */
		GPU_DRAW("draw");

		private final String label;

		Section(String label) {
			this.label = label;
		}
	}

	private static final Section[] SECTIONS = Section.values();

	/**
	 * Averaged over this many frames before being reported. A single frame's split jitters far too
	 * much to read while the game is moving.
	 */
	private static final int WINDOW = 30;

	private static boolean enabled;

	private static final long[] frameNanos = new long[SECTIONS.length];
	private static final long[] windowNanos = new long[SECTIONS.length];
	private static final double[] reportedMillis = new double[SECTIONS.length];
	private static int framesInWindow;

	/** Read once per frame rather than per call, so the hot path never touches the config. */
	public static void setEnabled(boolean value) {
		if (enabled == value) return;
		enabled = value;

		java.util.Arrays.fill(frameNanos, 0L);
		java.util.Arrays.fill(windowNanos, 0L);
		java.util.Arrays.fill(reportedMillis, 0.0);
		framesInWindow = 0;
	}

	public static boolean isEnabled() {
		return enabled;
	}

	/** @return a start stamp to hand back to {@link #end}, or 0 when profiling is off. */
	public static long begin() {
		return enabled ? System.nanoTime() : 0L;
	}

	public static void end(Section section, long start) {
		if (!enabled) return;
		frameNanos[section.ordinal()] += System.nanoTime() - start;
	}

	/** Called once per rendered frame, from the same place the counters roll. */
	public static void rollFrame() {
		if (!enabled) return;

		for (int i = 0; i < SECTIONS.length; i++) {
			windowNanos[i] += frameNanos[i];
			frameNanos[i] = 0L;
		}

		if (++framesInWindow < WINDOW) return;

		for (int i = 0; i < SECTIONS.length; i++) {
			reportedMillis[i] = windowNanos[i] / (double) framesInWindow / 1_000_000.0;
			windowNanos[i] = 0L;
		}
		framesInWindow = 0;
	}

	/**
	 * @return one line of milliseconds per frame per stage.
	 *
	 * <p>Nested rather than exclusive: a mesh build happens inside a submit, so its time is counted
	 * in both. Reading build as a share of submit is the point - it should be near zero once the
	 * scene has settled, and anything else means geometry is being rebuilt that should be cached.
	 */
	public static String line() {
		StringBuilder text = new StringBuilder("[UER] ms/frame:");
		for (int i = 0; i < SECTIONS.length; i++) {
			text.append(i == 0 ? " " : ", ")
					.append(SECTIONS[i].label)
					.append(' ')
					.append(String.format("%.2f", reportedMillis[i]));
		}
		return text.toString();
	}
}
