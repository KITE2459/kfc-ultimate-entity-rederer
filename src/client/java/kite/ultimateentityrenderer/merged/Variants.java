package kite.ultimateentityrenderer.merged;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Picks the build that matches the running Minecraft version out of the single jar.
 *
 * <p>The single jar holds one build per group of versions, each moved into its own package (g0, g1,
 * ...), because the same class name holds different code on different versions. Which version belongs
 * to which group is written by the merge into {@code kfc-ultimate-entity-renderer-variants.properties}.
 * A jar built for one version has no such file and no groups: there the classes sit in their own
 * package and {@link #group()} answers null.
 *
 * <p>Everything in this package is the same on every version and must stay Java 21 and free of
 * Minecraft classes: one copy of it is shared by all the groups.
 */
public final class Variants {
	private static final String BASE = "kite.ultimateentityrenderer.";
	private static final String FILE = "kfc-ultimate-entity-renderer-variants.properties";

	private static Properties properties;
	private static String group;
	private static boolean resolved;

	private Variants() {
	}

	private static synchronized Properties properties() {
		if (properties == null) {
			Properties loaded = new Properties();
			try (InputStream in = Variants.class.getClassLoader().getResourceAsStream(FILE)) {
				if (in != null) loaded.load(in);
			} catch (IOException e) {
				throw new IllegalStateException(e);
			}
			properties = loaded;
		}
		return properties;
	}

	/** The group for this Minecraft version (g2, say), or null in a jar built for a single version. */
	public static synchronized String group() {
		if (resolved) return group;

		Properties p = properties();
		if (!p.isEmpty()) {
			String minecraft = FabricLoader.getInstance().getModContainer("minecraft")
					.orElseThrow().getMetadata().getVersion().getFriendlyString();
			group = p.getProperty(minecraft);
			// fabric.mod.json already lists the supported versions; this is the second line of defence.
			if (group == null) {
				throw new IllegalStateException("kfc-ultimate-entity-renderer does not support Minecraft " + minecraft);
			}
		}
		resolved = true;
		return group;
	}

	/** The fully qualified name, in the running build, of a class named relative to the mod's base package. */
	public static String className(String relative) {
		String g = group();
		return BASE + (g == null ? "" : g + ".") + relative;
	}

	/** The mixins of a group, named relative to that group's mixin package. */
	static List<String> mixins(String g) {
		List<String> out = new ArrayList<>();
		for (String mixin : properties().getProperty(g + ".mixins", "").split(",")) {
			if (!mixin.isBlank()) out.add(mixin.trim());
		}
		return out;
	}
}
