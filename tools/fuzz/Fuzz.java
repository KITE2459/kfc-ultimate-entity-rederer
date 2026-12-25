import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Test only (compiled by fuzz.py): plays a script on the integrated server. A line is a command, or
 * {@code @wait ms}, {@code @shot name}, {@code @static true|false}. Commands between two waits run in one tick.
 */
public class Fuzz implements ClientModInitializer {
	public void onInitializeClient() {
		Thread t = new Thread(() -> {
			try {
				Minecraft m;
				while ((m = Minecraft.getInstance()) == null || m.player == null) Thread.sleep(500);
				Minecraft mc = m;
				Thread.sleep(8000);
				var server = mc.getSingleplayerServer();
				var batch = new java.util.ArrayList<String>();
				for (String line : Files.readAllLines(Path.of(System.getenv("UER_SCRIPT")))) {
					if (!line.startsWith("@")) {
						batch.add(line);
						continue;
					}
					var run = java.util.List.copyOf(batch);
					batch.clear();
					if (!run.isEmpty()) server.submit(() -> {
						for (String c : run) server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), c);
					}).get();
					String[] a = line.split(" ");
					if (a[0].equals("@wait")) {
						Thread.sleep(Long.parseLong(a[1]));
					} else if (a[0].equals("@static")) {
						Object cfg = Class.forName("kite.ultimateentityrenderer.client.DroConfig").getMethod("get").invoke(null);
						Object instancing = cfg.getClass().getField("instancing").get(cfg);
						instancing.getClass().getField("staticDisplays").setBoolean(instancing, Boolean.parseBoolean(a[1]));
					} else if (a[0].equals("@shot")) {
						String name = a[1] + ".png";
						mc.submit(() -> Screenshot.grab(mc.gameDirectory, name, mc.gameRenderer.mainRenderTarget(), 1, x -> {})).get();
						Thread.sleep(200);
					}
				}
				Thread.sleep(3000);
				System.out.println("FUZZDONE");
				mc.execute(mc::stop);
			} catch (Exception e) {
				e.printStackTrace();
				System.out.println("FUZZFAIL");
			}
		});
		t.setDaemon(true);
		t.start();
	}
}
