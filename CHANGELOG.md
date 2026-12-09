# Changelog

## 1.9.0

### New
- **Minecraft 26.4 support.** One jar now covers 1.21 to 26.4. Checked in a dev client and in the real game, with Sodium 0.9.4 and on Vulkan. (There is no Iris build for 26.4 yet, so shader packs there are untested.)
- **Static displays (26.1 - 26.4).** A display that stands still is no longer extracted and submitted again every frame: its instance data is kept and replayed. With about 4900 displays in view this took 171 to 382 fps on 26.3, 163 to 384 on 26.2, 175 to 360 on 26.1.2 and 164 to 225 on 26.4. Displays that move, change data, billboard, or sit outside view are handled as before. Setting: `instancing.staticDisplays` (on by default; also in Mod Menu).
- The `[UER]` F3 block is shown on 26.4 too.

### Fixed
- Crash on 26.3 (`NullPointerException ... bufferView is null`, in the sorted translucent draw) when Iris is installed, even with no shader pack. It showed up with stained glass, ice, slime or other half-transparent displays in view. The draw now binds the vanilla uniform blocks itself instead of assuming the pass has them.

### Notes
- Static displays are not available on 1.21.x (those versions draw display entities in immediate mode).
- Block entities are still drawn by vanilla.
