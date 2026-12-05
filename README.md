# KFC Ultimate Entity Renderer

**[한국어](#한국어) | [English](#english)**

---

<a id="한국어"></a>
## 🇰🇷 한국어

**엔티티가 많은 장면의 렌더링을 크게 빠르게 해 주는 클라이언트 전용 Fabric 모드입니다.** 파일 하나로 **1.21부터 26.3까지** 모든 버전을 지원합니다.

디스플레이 엔티티, 아이템 액자, 떨어진 아이템, 몹이 한곳에 많이 모이면(건축물, 맵아트, 홀로그램, 로비, 농장) 보통 FPS가 크게 떨어집니다. 바닐라는 엔티티를 매 프레임 하나씩 따로 그리기 때문입니다. 이 모드는 같은 모델끼리 묶어 GPU가 몇 번의 호출로 한꺼번에 그리게 합니다.

### 왜 FPS가 떨어질까요?

병목은 GPU가 아니라 **CPU**입니다. 바닐라는 엔티티 하나하나에 대해 **매 프레임 CPU가 정점 데이터를 새로 만들고**, 엔티티마다 따로 그리기 명령을 보냅니다. 똑같이 생긴 엔티티가 수천 개여도 같은 계산을 수천 번 되풀이하고, 그동안 GPU는 CPU가 일감을 넘겨주기를 기다립니다. 엔티티가 늘수록 렌더 스레드(CPU 한 코어)가 한계에 닿고 프레임이 급격히 떨어집니다.

이 모드는 같은 모델의 정점을 **한 번만** 만들어 GPU에 올려 두고, 매 프레임에는 위치 같은 인스턴스 정보만 넘겨서 이 반복 작업을 없앱니다.

### 무엇을 하나요

#### 🚀 GPU 인스턴싱
엔티티를 처음 볼 때 바닐라 렌더러가 그리는 모양 그대로 모델을 한 번 캡처합니다. 그 뒤로는 같은 모델을 GPU *인스턴스*로 그려서, 똑같은 블록 디스플레이 천 개도 그리기 호출 몇 번 정도의 비용으로 처리합니다.

인스턴싱 대상:
- **디스플레이 엔티티**: 블록, 아이템, 텍스트 디스플레이
- **엔티티 모델**: 플레이어와 몹. 부위별로 처리하고 애니메이션도 그대로 나옵니다
- **아이템**: 떨어진 아이템, 던진 아이템(눈덩이, 엔더 진주, 포션), 아이템 액자 속 아이템
- **손에 든 아이템**: 몹과 플레이어(3인칭)
- **아이템 액자와 그림**

#### 👁️ 디스플레이 프러스텀 컬링
크기가 지정되지 않은 디스플레이 엔티티는 바닐라가 컬링하지 않아서, 등 뒤에 있어도 그려집니다. 이 모드가 바운딩 박스를 만들어 주므로 화면 밖의 디스플레이는 건너뜁니다.

#### 💡 광원 조회 캐시
광원 값을 틱마다 한 번만 조회해서 재사용합니다. 디스플레이마다 같은 조회를 반복하지 않습니다.

### 얼마나 빨라지나요?

테스트 장면은 디스플레이 엔티티 약 4,900개와 몹 200마리, 해상도 1280×720입니다. 버전마다 모드 설치 후 인스턴싱 켬, 모드 설치 후 인스턴싱 끔, 모드 없음의 세 가지로 측정했습니다.

| 버전 | 인스턴싱 켬 | 인스턴싱 끔 | 모드 없음 |
|---|---|---|---|
| 1.21 – 1.21.1 | 108 – 115 FPS | 14 – 15 FPS | 15 – 16 FPS |
| 1.21.2 – 1.21.4 | 172 – 178 FPS | 12 – 15 FPS | 15 – 16 FPS |
| 1.21.5 | 151 FPS | 30 FPS | 18 FPS |
| 1.21.6 – 1.21.8 | 102 – 114 FPS | 25 – 28 FPS | 22 – 26 FPS |
| 1.21.9 – 1.21.11 | 116 – 141 FPS | 35 – 45 FPS | 31 – 45 FPS |
| 26.1 – 26.1.2 | 109 – 125 FPS | 37 – 38 FPS | 39 – 41 FPS |
| 26.2 / 26.3 | 112 / 103 FPS | 29 / 42 FPS | 31 / 41 FPS |

**엔티티가 많은 장면에서 대략 2.5배에서 12배 빨라집니다.**

> 화면에 엔티티가 많을수록 효과가 커집니다. 엔티티가 몇 개뿐인 장면은 바닐라도 이미 빨라서 차이가 작습니다. 실제 수치는 하드웨어에 따라 다릅니다.

### 바닐라와 똑같이 보입니다

모든 버전을 게임 안에서 인스턴싱을 켜고 끈 상태로 스크린샷을 찍어 **픽셀 단위로 비교**했습니다. 다른 부분은 두 장을 찍는 사이에 움직이는 것(회전하는 아이템, 팔 흔들림)뿐이었습니다.

이 모드가 정확히 재현하지 못하는 것은 **바닐라가 대신 그립니다**. 그래서 사라지거나 다르게 보이는 것은 없습니다. 다음은 항상 바닐라가 그립니다.
- 인챈트 반짝임 일부(아이템과 갑옷 반짝임은 대부분 이 모드가 그립니다)
- 발광 외곽선(분광 화살, 발광 효과). 26.2 이상에서 발광 중인 몹의 몸은 이 모드가 그리고 외곽선만 바닐라가 그립니다
- 1.21.8 이하의 에너지 소용돌이 레이어(충전된 크리퍼, 브리즈 바람)
- 엔더 드래곤 사망 시 사라지는 효과
- 블록 엔티티(상자, 표지판, 현수막 등)
- 1인칭 손

### 호환성

| 모드 | 상태 |
|---|---|
| **Sodium** | ✅ 함께 테스트함 |
| **ImmediatelyFast** | ✅ 함께 테스트함 |
| **Iris** | ✅ 동작함. **셰이더 팩을 켜면** 인스턴싱은 자동으로 꺼지고, 컬링과 광원 캐시는 계속 동작합니다. 26.3에서는 블록·아이템 디스플레이의 정점을 재사용해 계속 빠르게 그립니다 |
| **Mod Menu** | ✅ 설정 화면 연결 |
| **Vulkan** (26.x) | ✅ 같은 코드로 동작 (26.3 Vulkan에서 확인) |

> ⚠️ 26.3에서 Iris를 쓴다면 **Sodium 정식 버전**(예: 0.9.2)을 쓰세요. Iris는 Sodium 0.9.3 베타와 함께 로드되지 않습니다. Sodium과 Iris 사이의 문제이고, 이 모드와는 무관합니다.

**필요 모드:** Fabric Loader, Fabric API. 클라이언트 전용이라 서버에는 설치할 필요가 없습니다. Mod Menu는 선택입니다.

### 설정

**Mod Menu가 있으면 모드 목록에서 이 모드의 "설정(Configure)" 버튼으로 켜고 끄는 스위치를 게임 안에서 바꿀 수 있습니다.** 바꾼 값은 바로 적용되고 화면을 닫을 때 저장됩니다. 숫자 값(반지름, 메시 상한 등)은 설정 파일에서만 바꿉니다.

설정 파일은 `config/kfc-ultimate-entity-renderer.json`입니다. 처음 실행할 때 기본값으로 만들어지고, 게임을 시작할 때 읽습니다. Mod Menu 없이 이 파일만 고쳐도 됩니다.

```json
{
  "enabled": true,
  "instancing": {
    "enabled": true,
    "blockDisplays": true,
    "itemDisplays": true,
    "textDisplays": true,
    "itemEntities": true,
    "placedEntities": true,
    "entityModels": true,
    "heldItems": true
  },
  "light": { "enabled": true },
  "culling": { "enabled": true },
  "debug": { "hudLines": false }
}
```

| 옵션 | 설명 |
|---|---|
| `instancing.enabled` | GPU 인스턴싱 전체 |
| `blockDisplays` / `itemDisplays` / `textDisplays` | 디스플레이 엔티티 종류별 |
| `entityModels` | 플레이어와 몹 |
| `itemEntities` | 떨어진 아이템, 던진 아이템, 액자 속 아이템 |
| `placedEntities` | 아이템 액자와 그림 |
| `heldItems` | 몹과 플레이어가 손에 든 아이템 |
| `culling.enabled` | 디스플레이 프러스텀 컬링 |
| `light.enabled` | 광원 조회 캐시 |
| `debug.hudLines` | F3 화면에 이 모드의 통계 표시 |

**화면이 이상하게 보이면:** 종류별 옵션을 하나씩 꺼 보면서 어느 쪽이 원인인지 찾은 다음, `latest.log`와 함께 알려 주세요. 끈 항목은 바닐라가 그대로 그립니다.

### F3 디버그 정보

`debug.hudLines`를 `true`로 바꾸면 F3 화면에 `[UER]` 줄이 추가됩니다. 인스턴싱된 엔티티 수, 그리기 호출 수, 바닐라에 맡긴 이유를 보여 줍니다.

---

<a id="english"></a>
## 🇺🇸 English

**Client-side Fabric mod that makes entity-heavy scenes render much faster.** One jar covers every version from **1.21 to 26.3**.

Lots of display entities, item frames, dropped items or mobs in one place (builds, map art, holograms, lobbies, farms) usually make FPS collapse. Vanilla draws each entity one by one, every frame. This mod draws all copies of the same model together on the GPU in a few calls.

### Why does FPS drop?

The bottleneck is the **CPU**, not the GPU. For every single entity, vanilla **rebuilds the vertex data on the CPU every frame** and sends a separate draw command. A few thousand identical entities mean the same work repeated a few thousand times, while the GPU sits waiting for the CPU to hand it work. As the entity count grows, the render thread (one CPU core) hits its limit and FPS collapses.

This mod builds the vertices of each model **once**, keeps them on the GPU, and each frame only sends small per-instance data such as the position, which removes that repeated work.

### What it does

#### 🚀 GPU instancing
The first time the mod sees an entity, it captures the model exactly as the vanilla renderer draws it. Every copy after that is drawn as one GPU *instance*, so a thousand identical block displays cost about the same as a handful of draw calls.

Instanced:
- **Display entities**: block, item and text displays
- **Entity models**: players and mobs, part by part, animations included
- **Items**: dropped items, thrown items (snowballs, pearls, potions), items in item frames
- **Hand-held items** on mobs and players (third person)
- **Item frames and paintings**

#### 👁️ Frustum culling for displays
Vanilla never culls display entities that have no explicit size, so they are drawn even when they are behind you. The mod gives them a bounding box, so off-screen displays are skipped.

#### 💡 Light lookup cache
Each tick, light values are looked up once and reused, so lookups are not repeated for every display.

### How much faster?

The test scene had about 4,900 display entities and 200 mobs, at 1280×720. Each version was run three ways: mod installed with instancing on, mod installed with instancing off, and no mod.

| Version | Instancing on | Instancing off | No mod |
|---|---|---|---|
| 1.21 – 1.21.1 | 108 – 115 FPS | 14 – 15 FPS | 15 – 16 FPS |
| 1.21.2 – 1.21.4 | 172 – 178 FPS | 12 – 15 FPS | 15 – 16 FPS |
| 1.21.5 | 151 FPS | 30 FPS | 18 FPS |
| 1.21.6 – 1.21.8 | 102 – 114 FPS | 25 – 28 FPS | 22 – 26 FPS |
| 1.21.9 – 1.21.11 | 116 – 141 FPS | 35 – 45 FPS | 31 – 45 FPS |
| 26.1 – 26.1.2 | 109 – 125 FPS | 37 – 38 FPS | 39 – 41 FPS |
| 26.2 / 26.3 | 112 / 103 FPS | 29 / 42 FPS | 31 / 41 FPS |

**Roughly 2.5× to 12× faster in entity-heavy scenes.**

> The gain grows with the number of entities on screen. With only a few entities around, the difference is small, because vanilla is already fast there. Your numbers will depend on your hardware.

### It looks exactly like vanilla

Every version was checked in-game by taking screenshots with instancing on and off and comparing them **pixel by pixel**. The only differences were things that move between captures, such as spinning items and arm sway.

Anything the mod cannot reproduce exactly is **drawn by vanilla instead**, so nothing disappears or looks wrong. These are always drawn by vanilla:
- Some enchantment glint (the mod draws most item and armour glint itself)
- Glowing outline (Spectral Arrow / Glowing effect). On 26.2 and newer the mod draws a glowing mob's body and vanilla draws only the outline
- Energy swirl layers (charged creeper, breeze wind) on 1.21.8 and older
- The ender dragon's death dissolve
- Block entities (chests, signs, banners…)
- The first-person hand

### Compatibility

| Mod | Status |
|---|---|
| **Sodium** | ✅ Tested together |
| **ImmediatelyFast** | ✅ Tested together |
| **Iris** | ✅ Works. While a **shader pack is on**, instancing switches itself off; culling and the light cache keep working. On 26.3, block and item displays stay faster by reusing their geometry |
| **Mod Menu** | ✅ Settings screen is hooked in |
| **Vulkan** (26.x) | ✅ Same code path (checked on 26.3 Vulkan) |

> ⚠️ With Iris on 26.3, use a **stable Sodium release** (e.g. 0.9.2). Iris refuses to load with Sodium 0.9.3 betas; that is a Sodium/Iris issue, not this mod.

**Requirements:** Fabric Loader, Fabric API. Client-side only: servers don't need it. Mod Menu is optional.

### Configuration

**With Mod Menu installed, open this mod's "Configure" button to change the on/off switches in-game.** Changes apply immediately and are saved when you close the screen. Numeric values are only editable in the config file.

The file is `config/kfc-ultimate-entity-renderer.json`. It is created with defaults on first launch and read at startup. You can also just edit it without Mod Menu.

```json
{
  "enabled": true,
  "instancing": {
    "enabled": true,
    "blockDisplays": true,
    "itemDisplays": true,
    "textDisplays": true,
    "itemEntities": true,
    "placedEntities": true,
    "entityModels": true,
    "heldItems": true
  },
  "light": { "enabled": true },
  "culling": { "enabled": true },
  "debug": { "hudLines": false }
}
```

| Option | What it does |
|---|---|
| `instancing.enabled` | GPU instancing as a whole |
| `blockDisplays` / `itemDisplays` / `textDisplays` | Display entities by type |
| `entityModels` | Players and mobs |
| `itemEntities` | Dropped, thrown and framed items |
| `placedEntities` | Item frames and paintings |
| `heldItems` | Items held by mobs and players |
| `culling.enabled` | Frustum culling for displays |
| `light.enabled` | Light lookup cache |
| `debug.hudLines` | Adds the mod's counters to the F3 screen |

**If something looks off:** switch the per-type options off one at a time to find which part causes it, then report it with your `latest.log`. Anything you switch off is simply drawn by vanilla.

### F3 debug info

Set `debug.hudLines` to `true` to add `[UER]` lines to the F3 screen. They show how many entities are instanced, how many draw calls are used, and why anything was left to vanilla.

---

**라이선스 / License:** All Rights Reserved. See [LICENSE](LICENSE). 개발용 설계 문서(한국어)는 [docs/DESIGN.md](docs/DESIGN.md)에 있습니다. / Design notes (Korean): [docs/DESIGN.md](docs/DESIGN.md).
