# Changelog

## 1.9.10

### Improved
- Very large numbers of standing displays (26.2 and newer): block and item displays that have not changed for two seconds are uploaded once per chunk section and left out of the per-frame entity loop and the client tick; displays beyond their view range are left out too. Test scene of 100000 displays (26.4.1, RTX 4050 laptop, 1280x720): 31 fps before, about 700 after standing still, about 680 flying through it.
- 26.1 and newer: a display that has not changed for two seconds is no longer ticked, and the position the server repeats for it every three seconds is ignored.
- Static display reuse now works on 1.21 - 1.21.11 as well (it was 26.1 and newer only). Test scene of 4000 displays that stand still, instancing on, reuse off and on: 1.21.11 217 to 522 fps, 1.21.8 234 to 557, 1.21.4 202 to 316.
- Texts are gathered into a few draws on every version, including texts that only one display shows and see-through texts, and can be reused while they stand still.

### Fixed
- 1.21.9 - 1.21.11: block displays of blocks with a special model (chests and the like) were not drawn correctly with instancing on.
- 26.1 and newer: see-through texts that several displays show were invisible against the sky.
- Depth-tested text displays now hide and blend like vanilla (since 1.9.4): large text panels could disappear behind each other, glass in front of a text panel could show only the background, and translucent blocks and items behind a text showed through it.
- 26.2: the game crashed ("Depth texture: size does not match expected attachment size") as soon as an item icon had to be drawn in the interface, for example an item on the hotbar or an advancement toast. The displays are now drawn only into the world.
- A display kept for reuse could vanish after being teleported a long way in one tick (since 1.9.9), and stayed invisible until the camera happened to show a spot away from it. The visibility box now moves with what is drawn.
- Clocks and compasses in item displays are no longer kept, so their needles move every frame again.
- Stutter with many kept displays (26.1 and newer): most of them could come due for a refresh in the same frame. Refreshes are now spread out. Largest refresh in one frame in a 11000 display test scene: 8624 displays before, 338 after.
- Formation K addon (26.3): wheel steering, wheel rolling and suspension tilt moved in jerks, because the addon poses those displays while drawing them without changing any entity data. Displays it animates are no longer kept for reuse.

## 1.9.10 (한국어)

### 개선
- 정지한 디스플레이가 아주 많을 때(26.2 이상): 2초 동안 바뀌지 않은 블록·아이템 디스플레이는 청크 구역별로 한 번만 GPU에 올리고, 매 프레임의 엔티티 순회와 클라이언트 틱에서 뺍니다. 표시 거리 밖의 디스플레이도 뺍니다. 디스플레이 10만 개 시험 장면(26.4.1, RTX 4050 노트북, 1280x720): 이전 31fps → 정지 상태 약 700fps, 사이를 날아다닐 때 약 680fps.
- 26.1 이상: 2초 동안 바뀌지 않은 디스플레이는 틱을 돌리지 않고, 서버가 3초마다 다시 보내는 같은 위치는 무시합니다.
- 정지 디스플레이 재사용이 1.21 - 1.21.11에서도 동작합니다(이전에는 26.1 이상만). 정지한 디스플레이 4000개 시험 장면에서 인스턴싱을 켠 채 재사용을 껐을 때와 켰을 때: 1.21.11 217 → 522fps, 1.21.8 234 → 557, 1.21.4 202 → 316.
- 모든 버전에서 텍스트를 몇 번의 그리기로 모아서 그립니다. 디스플레이 하나만 보여 주는 텍스트와 see-through 텍스트도 포함되며, 멈춰 있으면 재사용도 됩니다.

### 수정
- 1.21.9 - 1.21.11: 상자처럼 특수 모델을 쓰는 블록의 블록 디스플레이가 인스턴싱을 켜면 제대로 그려지지 않던 문제를 고쳤습니다.
- 26.1 이상: 여러 디스플레이가 같은 글을 보여 주는 see-through 텍스트가 하늘을 배경으로 하면 보이지 않던 문제를 고쳤습니다.
- 깊이 검사를 하는 텍스트 디스플레이가 바닐라처럼 가리고 섞이게 했습니다(1.9.4부터의 문제). 큰 텍스트 판끼리 겹치면 한쪽이 사라지거나, 텍스트 판 앞의 유리 자리에 뒤 배경만 보이거나, 텍스트 뒤의 반투명 블록·아이템이 비쳐 보였습니다.
- 26.2: 핫바의 아이템이나 발전 과제 알림처럼 화면 UI에 아이템 아이콘을 그려야 할 때 게임이 튕기던 문제("Depth texture: size does not match expected attachment size")를 고쳤습니다. 이제 디스플레이는 월드에만 그립니다.
- 재사용 중인 디스플레이가 한 틱에 멀리 순간이동한 뒤 사라질 수 있던 문제(1.9.9부터)를 고쳤습니다. 화면 안에 있어도 계속 안 보이다가, 카메라가 엉뚱한 곳을 비춰야 다시 나타났습니다. 이제 화면 안인지 판단하는 상자가 그려지는 위치를 따라갑니다.
- 아이템 디스플레이의 시계와 나침반은 재사용하지 않습니다. 바늘이 다시 매 프레임 움직입니다.
- 재사용 중인 디스플레이가 많을 때 끊기던 문제(26.1 이상): 대부분이 한 프레임에 한꺼번에 갱신될 수 있었습니다. 이제 갱신을 나눠서 합니다. 디스플레이 1만 1천 개 시험 장면에서 한 프레임 최대 갱신 수: 8624개 → 338개.
- Formation K 애드온(26.3): 바퀴 조향·회전과 서스펜션 기울기가 뚝뚝 끊기던 문제를 고쳤습니다. 애드온은 엔티티 데이터를 바꾸지 않고 그리는 순간에 자세를 바꾸는데, 그렇게 움직이는 디스플레이는 이제 재사용하지 않습니다.

## 1.9.9

### Improved
- Static display reuse (26.1 and newer) now covers displays that move without turning, including ones riding another entity: what was kept is drawn where the display is now. 10000 riding displays on moving entities (26.4.1 test scene): 42 fps before, 89 after, 21 in vanilla. Displays riding a minecart are still processed every frame.
- Kept displays are refreshed about every half second instead of every few frames. Light on a kept display can therefore follow a change up to a second late.
- The culling box radius is worked out again only when the display's data changes (or every 10 ticks), not every tick.

### Added
- The F3 static display line now says how many displays could not be kept, and why (interpolating, facing camera, shadow, riding, moving, ...).

## 1.9.9 (한국어)

### 개선
- 정지 디스플레이 재사용(26.1 이상)이 회전하지 않고 움직이는 디스플레이, 즉 다른 엔티티에 올라탄 것도 처리합니다. 만들어 둔 것을 지금 위치에 그립니다. 움직이는 엔티티에 올라탄 디스플레이 1만 개(26.4.1 시험 장면): 42fps → 89fps (바닐라 21). 마인카트에 탄 디스플레이는 이전처럼 매 프레임 처리합니다.
- 재사용 중인 디스플레이는 몇 프레임마다가 아니라 약 0.5초마다 갱신합니다. 그래서 재사용 중인 디스플레이의 밝기는 주변 변화를 최대 1초 늦게 따라갈 수 있습니다.
- 컬링 상자의 반지름은 매 틱이 아니라 디스플레이 데이터가 바뀔 때(또는 10틱마다)만 다시 계산합니다.

### 추가
- F3의 정지 디스플레이 줄에 재사용하지 못한 디스플레이가 몇 개이고 왜인지 보이게 했습니다(보간 중, 카메라를 향함, 그림자, 올라탐, 움직임 등).

## 1.9.8

### Fixed
- With more than 2048 different meshes on screen (many text displays, for example) every mesh was thrown away and built again every frame: 3000 text displays ran at 14 fps. The limit now counts only meshes that are not being drawn.
- On 26.1 and newer, a text that only one display shows is now drawn by vanilla: instancing it cost a draw call per display and was slower than vanilla. Texts shown by two or more displays are still instanced.

### Improved
- Half-transparent displays (glass, ice, slime, text backgrounds) are kept by static display reuse again (26.1 and newer). Displays at exactly one distance are now ordered by what they are, not by when they were collected, so the flicker that had them excluded in 1.9.2 does not return.

## 1.9.8 (한국어)

### 수정
- 화면에 서로 다른 메시가 2048개를 넘으면(텍스트 디스플레이가 많은 경우 등) 매 프레임 전부 버리고 다시 만들던 문제를 고쳤습니다. 텍스트 3000개에서 14fps였습니다. 이제 한도는 그려지지 않는 메시에만 적용합니다.
- 26.1 이상에서 디스플레이 하나만 쓰는 텍스트는 바닐라가 그립니다. 인스턴싱하면 디스플레이마다 드로우 콜이 생겨 바닐라보다 느렸습니다. 두 개 이상이 같은 텍스트를 쓰면 계속 인스턴싱합니다.

### 개선
- 반투명 디스플레이(유리, 얼음, 슬라임, 텍스트 배경)도 다시 정지 디스플레이 재사용을 씁니다(26.1 이상). 거리가 정확히 같은 디스플레이는 이제 수집한 순서가 아니라 내용으로 순서를 정하므로, 1.9.2에서 제외하게 만들었던 깜빡임은 다시 생기지 않습니다.

## 1.9.7

### Added
- Minecraft 26.4.1 is supported (the same build as 26.4; all mixin targets checked against 26.4.1).

## 1.9.7 (한국어)

### 추가
- 마인크래프트 26.4.1을 지원합니다(26.4와 같은 빌드이며, 믹스인 대상은 26.4.1 기준으로 모두 확인했습니다).

## 1.9.6

### Fixed
- 1.9.5 only: your own model (third person) and other players or mobs could vanish while their held items still showed. When the mesh cache was full and dropped unused meshes, the model plans still pointed at the dropped ones. The plans are now dropped together with them.

## 1.9.6 (한국어)

### 수정
- 1.9.5에서만 생기던 문제: 3인칭에서 내 모습이나 다른 플레이어·몹이 안 보이고 들고 있는 아이템만 보이던 문제를 고쳤습니다. 메시 캐시가 가득 차서 안 쓰는 메시를 버릴 때, 엔티티 모델 계획이 버려진 메시를 계속 가리키고 있었습니다. 이제 함께 버립니다.

## 1.9.5

### Fixed
- Displays could flicker every so often, at irregular intervals and even when standing still, and turning off static display reuse stopped it. When many displays had item or text data that changes while the picture stays the same (a counter in the item's data, for example), the mesh cache filled up again and again and was then emptied completely, so every kept static display had to be redone at once. Past the limit the cache now drops only the meshes that were not drawn last frame, and a static display whose mesh was dropped is redone by itself.
- Player heads whose skin never loads (a head with no profile) are still tried again now and then; this is unchanged, only noted here as the other source of rebuilds seen while checking.

## 1.9.5 (한국어)

### 수정
- 디스플레이가 불규칙한 간격으로, 가만히 서 있어도 깜빡이던 문제를 고쳤습니다(정지한 디스플레이 재사용을 끄면 사라지던 증상). 아이템 데이터 등이 계속 달라지지만 모양은 같은 디스플레이가 많으면 메시 캐시가 계속 가득 차서 통째로 비워졌고, 그때마다 재사용 중이던 모든 정지 디스플레이가 한꺼번에 다시 만들어졌습니다. 이제 한도를 넘으면 직전 프레임에 그려지지 않은 메시만 버리고, 메시가 버려진 정지 디스플레이는 그것만 다시 만듭니다.
- 스킨이 끝내 불러와지지 않는 플레이어 머리(프로필 없는 머리)는 이전처럼 가끔 다시 시도합니다. 확인 중 본 또 다른 재생성 원인이라 적어 둡니다.

## 1.9.4

### Fixed
- A large translucent display (a glass wall, a dimming plane) in front of a text display could hide the text's background completely, and the text with it where the background is dark, instead of tinting it. Half-transparent displays are now ordered by where their model is, not by their origin, and are drawn without writing depth, so a pair that ends up in the wrong order still blends.
- Honey and slime blocks lost their inner cube when displayed (a paler block than in vanilla). The inner quads are drawn first now.

### Notes
- Checked against vanilla on 26.3 with a set of glass, ice, slime, honey, tinted glass and item displays in front of and behind text displays of different backgrounds, stacked and tilted glass, text over text, and large dimming planes, from three camera positions, in both transparency modes. Improved Transparency: identical. Classic: the remaining differences are small colour shifts, and cases where vanilla itself hides a display behind a text background that writes depth. Other versions are compile-checked only.

## 1.9.4 (한국어)

### 수정
- 큰 반투명 디스플레이(유리 벽, 화면을 어둡게 하는 평면)가 텍스트 디스플레이 앞에 있을 때 텍스트 배경이 완전히 사라지고, 배경이 어두우면 글자까지 사라지던 문제를 고쳤습니다(살짝 비쳐 보여야 합니다). 반투명 디스플레이는 이제 기준점이 아니라 모델이 있는 위치로 순서를 정하고 깊이를 쓰지 않고 그리므로, 순서가 어긋난 경우에도 가려지지 않고 섞여 보입니다.
- 꿀 블록과 슬라임 블록을 디스플레이로 놓으면 안쪽 상자가 사라져 바닐라보다 연하게 보이던 문제를 고쳤습니다. 안쪽 면을 먼저 그립니다.

### 참고
- 26.3에서 바닐라와 비교해 확인했습니다. 유리, 얼음, 슬라임, 꿀, 틴티드 글라스, 아이템 디스플레이를 배경이 다른 텍스트 디스플레이의 앞과 뒤에 놓은 경우, 겹쳐 쌓거나 기울인 유리, 글자 위의 글자, 큰 어두운 평면을 카메라 세 곳에서 두 투명도 모드로 봤습니다. 향상된 투명도 모드는 바닐라와 같고, 클래식 모드는 색이 조금 다른 정도입니다. 바닐라가 깊이를 쓰는 텍스트 배경 때문에 스스로 디스플레이를 가리는 경우만 다릅니다. 다른 버전은 컴파일만 확인했습니다.

## 1.9.3

### Fixed
- Pieces of text could go missing from a text display on a wall and change slightly with every camera movement (seen with star glyphs on 1.9.1 and 1.9.2, not on 1.9.0). Glyphs are drawn as in 1.9.0 again; only text backgrounds are drawn farthest first with the other translucent displays, which keeps the 1.9.1 fix for displays behind a translucent text display.

### Notes
- This could not be reproduced in the test scene, so the change follows from the report (fine on 1.9.0, broken from 1.9.1 on) and is not confirmed against the original scene. A half-transparent glyph in front of another display may hide it again, as on 1.9.0.

## 1.9.3 (한국어)

### 수정
- 벽에 붙은 텍스트 디스플레이의 글자 일부가 사라지고 카메라를 움직일 때마다 조금씩 달라지던 문제를 고쳤습니다(별 글자에서 확인된 증상으로, 1.9.1과 1.9.2에서 생겼고 1.9.0에서는 없었습니다). 글자는 다시 1.9.0과 같은 방식으로 그리고, 텍스트 배경만 다른 반투명 디스플레이와 함께 먼 것부터 그립니다. 반투명 텍스트 디스플레이 뒤의 디스플레이가 사라지던 1.9.1의 수정은 그대로 유지됩니다.

### 참고
- 테스트 장면에서는 이 증상을 재현하지 못해서, 이번 수정은 제보 내용(1.9.0은 정상, 1.9.1부터 문제)에 근거한 것이며 원래 장면에서 해결되는지는 확인되지 않았습니다. 반투명 글자가 다른 디스플레이 앞에 있을 때 그 뒤를 다시 가릴 수 있습니다(1.9.0과 같습니다).

## 1.9.2

### Fixed
- Half-transparent displays, text displays included, could flicker in scenes with many of them: a display reused from the last tick and one drawn again swapped places in the draw order every tick.

### Notes
- Displays with half-transparent layers (depth-tested text displays among them) are no longer covered by the static display optimisation.

## 1.9.2 (한국어)

### 수정
- 반투명 디스플레이(텍스트 디스플레이 포함)가 많은 곳에서 깜빡일 수 있던 문제를 고쳤습니다. 이전 틱의 값을 재사용한 디스플레이와 새로 그린 디스플레이의 그리기 순서가 틱마다 서로 바뀌었습니다.

### 참고
- 반투명 레이어가 있는 디스플레이(벽에 가려지는 텍스트 디스플레이 포함)는 이제 정지한 디스플레이 최적화를 적용받지 않습니다.

## 1.9.1

### Fixed
- Displays behind a translucent text display could disappear: text behind a see-through or half-transparent text background was not drawn, and neither were stained glass and other half-transparent displays. Text displays are now drawn farthest first together with the other translucent displays.

## 1.9.1 (한국어)

### 수정
- 투명한 텍스트 디스플레이 너머의 디스플레이가 보이지 않을 수 있던 문제를 고쳤습니다. 투명·반투명 텍스트 배경 뒤의 글자, 스테인드글라스 같은 반투명 디스플레이가 사라졌습니다. 이제 텍스트 디스플레이도 다른 반투명 디스플레이와 함께 먼 것부터 그립니다.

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

## 1.9.0 (한국어)

### 새 기능
- **Minecraft 26.4 지원.** jar 하나로 1.21부터 26.4까지 지원합니다. 개발 클라이언트와 실제 게임, Sodium 0.9.4, Vulkan에서 확인했습니다. (26.4용 Iris가 아직 없어 셰이더 팩은 확인하지 못했습니다.)
- **정지한 디스플레이 최적화 (26.1 - 26.4).** 가만히 있는 디스플레이는 매 프레임 다시 추출·제출하지 않고, 저장해 둔 인스턴스 데이터를 재사용합니다. 디스플레이 약 4900개 기준 26.3은 171→382, 26.2는 163→384, 26.1.2는 175→360, 26.4는 164→225 fps입니다. 움직이거나 데이터가 바뀌는 디스플레이, 빌보드, 시야 밖 디스플레이는 이전과 같게 처리합니다. 설정: `instancing.staticDisplays` (기본 켜짐, Mod Menu에서도 변경 가능).
- 26.4에서도 F3에 `[UER]` 블록이 표시됩니다.

### 수정
- 26.3에서 Iris가 설치되어 있으면(셰이더 팩이 꺼져 있어도) 반투명 정렬 그리기에서 `NullPointerException ... bufferView is null`로 게임이 꺼지던 문제를 고쳤습니다. 스테인드글라스, 얼음, 슬라임 등 반투명 디스플레이가 보일 때 발생했습니다. 이제 바닐라 유니폼 버퍼를 모드가 직접 묶습니다.

### 참고
- 정지한 디스플레이 최적화는 1.21.x에서는 지원하지 않습니다(해당 버전은 디스플레이를 즉시 모드로 그립니다).
- 블록 엔티티는 계속 바닐라가 그립니다.
