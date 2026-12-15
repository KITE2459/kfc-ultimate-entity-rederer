# Changelog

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
