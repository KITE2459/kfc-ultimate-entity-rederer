# kfc-ultimate-entity-renderer

디스플레이 엔티티(block / item / text display)의 **클라이언트 렌더링 성능만** 개선하는 Fabric 모드입니다.

| | |
| --- | --- |
| Minecraft | 26.3 |
| Fabric Loader | 0.20.1 이상 |
| Java | 25 |
| 필수 모드 | Fabric API |
| 그래픽 API | OpenGL, Vulkan 모두 지원 |

서버에는 설치할 필요가 없고, 월드 데이터나 디스플레이의 생김새를 바꾸지 않습니다.
`"environment": "client"` 로 선언되어 있어 서버 측에 들어가도 로드되지 않습니다.

---

## 무엇을 하는가

디스플레이 200개짜리 카트가 여러 대 붙어서 달리는 환경 — 즉 **거의 모든 디스플레이가 가까이 있고,
카메라 뒤에 있는 것도 많은** 상황을 기준으로 만들었습니다. 그래서 거리 기반 컬링은 넣지 않았습니다.

세 가지가 있고, 서로 독립적입니다.

| 기능 | 하는 일 | 설정 |
| --- | --- | --- |
| 프러스텀 컬링 | 화면 밖의 디스플레이를 건너뜀 | `culling` |
| GPU 인스턴싱 | 같은 모양의 디스플레이를 드로우 콜 하나로 그림 | `instancing` |
| 광원 조회 메모 | 같은 좌표의 광원 조회를 틱 단위로 재사용 | `light` |

인스턴싱이 처리하지 못하는 디스플레이는 **바닐라 렌더러가 그대로 그립니다.** 이 모드는 "못 그리면
빼먹는" 일이 없도록 만들어져 있고, 그릴 수 없다고 판단하면 항상 바닐라로 넘깁니다.

---

## 1. 프러스텀 컬링 (`culling`)

바닐라의 디스플레이 렌더러는 `width == 0 || height == 0` 인 디스플레이를 **"절대 컬링하지 않는다"** 로
취급합니다. `width`/`height` 를 지정하지 않은 디스플레이(기본값 0)는 **카메라 뒤에 있어도 매 프레임
렌더러로 넘어갑니다.** 카트 여러 대가 트랙에 흩어져 있으면 이게 가장 큰 낭비입니다.

이 모드는 그런 디스플레이에 실제 크기에 맞는 바운딩 박스를 만들어 주고 컬링을 허용합니다
(`DisplayEntityRendererMixin` 이 `affectedByCulling` 과 `getBoundingBoxForCulling` 을 대신합니다).
박스의 반지름은 `|translation| + baseRadius × max(scale) + margin` 입니다. 회전과 무관하게 항상
실제 지오메트리를 포함하는 보수적인 값이고, 축소 애니메이션 중에 튀어나오지 않도록 반지름은 즉시
커지고 천천히 줄어듭니다.

- `width`/`height` 를 직접 지정한 디스플레이는 **건드리지 않습니다.** 제작자가 의도한 값입니다.
- **거리 컬링이 아닙니다.** 화면 밖에 있는 것만 건너뜁니다.

## 2. 광원 조회 메모 (`light`)

디스플레이마다 매 프레임 월드 광원을 조회합니다. 한 카트에 붙은 수백 개의 디스플레이는 결국 몇 개
안 되는 블록 좌표로 수렴하므로, 틱 단위로 좌표별 결과를 기억합니다. 캐시 수명이 1틱이라 바닐라와
시각적으로 같습니다. `brightness` 오버라이드가 걸린 디스플레이는 애초에 월드를 조회하지 않으므로 이
경로를 타지 않습니다.

## 3. GPU 인스턴싱 (`instancing`)

인스턴싱은 **일의 양 자체를 바꿉니다.** 프레임당 비용이 정점 수에 비례하던 것이 디스플레이 수에
비례하게 됩니다.

- 같은 모양의 메시를 **한 번만** GPU에 올립니다.
- 매 프레임 디스플레이마다 쓰는 것은 **행렬 + 법선 행렬 + light/overlay + tint, 112바이트**뿐입니다.
- 같은 메시를 쓰는 디스플레이는 전부 **드로우 콜 1회**로 그려집니다.

### 동작 방식

26.x 의 렌더러는 정점을 직접 쓰지 않고, 그릴 것을 `SubmitNodeCollector` 에 **제출**합니다. 인스턴싱은
이 구조에 맞춰져 있습니다.

1. **가로채기** — `Block/Item/TextDisplayInstancingMixin` 이 각 디스플레이 렌더러의 `submitInner` 를
   가로챕니다. 이 시점에 빌보드 회전과 보간된 변환이 이미 `PoseStack` 에 올라가 있어서,
   `poseStack.last()` 가 그대로 카메라 기준 모델 행렬입니다.
2. **캡처** — 메시가 아직 없으면 같은 `submitInner` 를 **녹화용 수집기**(`CapturingSubmitNodeCollector`)
   에 대고 한 번 다시 실행합니다. 수집기는 바닐라 피처 렌더러가 하는 정점 생성을 그대로 따라 해서
   레이어별 정점을 기록합니다. 무엇을 그리는지 알 필요가 없으므로 block / item / text 가 같은 코드를
   씁니다.
3. **키** — 메시는 블록 상태 / 아이템 스택 + 표시 컨텍스트 / 텍스트 내용으로 구분합니다. 키는
   렌더 상태를 만드는 시점에 기록해 둡니다(제출 시점에는 엔티티가 이미 없기 때문입니다).
4. **풀링** — 정점 바이트가 같은 메시는 하나로 합칩니다. 키가 다른 디스플레이라도 모양이 같으면
   GPU 버퍼 하나를 씁니다. 풀의 키는 **해시가 아니라 정점 바이트 자체**입니다. 해시 충돌이 서로 다른
   모델을 조용히 하나로 합치기 때문입니다.
5. **수집** — 엔티티가 제출되는 동안 디스플레이마다 인스턴스 기록 하나를 씁니다
   (`LevelExtractionEvents.END_EXTRACTION` 에서 시작합니다. 제출이 프레임 그래프보다 먼저
   일어나기 때문입니다).
6. **그리기** — `FeatureRenderDispatcher.PreparedFrame#executeSolid` 끝에서, 바닐라가 열어 둔 **월드의
   솔리드 렌더 패스** 안에 인스턴스 드로우를 추가합니다(`PreparedFrameMixin`). 이 패스에는 월드 타깃,
   투영 행렬, 안개, 조명이 이미 묶여 있어서 따로 만들 것이 없고, 값이 바닐라와 어긋날 수도 없습니다.

| 타입 | 메시 키 | 배칭 효율 |
| --- | --- | --- |
| Block | 블록 상태 | 매우 높음 |
| Item | 아이템 + 개수 + 컴포넌트 + 컨텍스트 | 매우 높음 |
| Text | 문장 + 줄 너비 + 플래그 + 배경 유무 | 낮음 (문장이 다르면 메시도 따로) |

### 렌더 패스 API 만 사용합니다

그리기는 `com.mojang.renderpearl` 의 렌더 패스 API 로만 합니다(원시 GL 호출 없음). 정점 바인딩 1번을
스텝 레이트 1 로 선언해 인스턴스 기록을 싣습니다. 그래서 **같은 코드가 OpenGL 과 Vulkan 에서 모두
돌고**, 같은 API 위에 있는 Sodium 0.9 이상과 상태를 두고 다투지 않습니다.

- **파이프라인** — `DisplayPipelines` 가 래스터 상태 조합마다 `RenderPipeline` 을 하나씩 만듭니다.
  색상 타깃(블렌드), 깊이 상태(리버스 Z 비교 포함), 컬링은 **바닐라 레이어의 파이프라인에서 그대로
  복사**합니다. 추측하지 않으므로 바닐라가 바뀌어도 따라갑니다.
- **등록하지 않습니다** — 바닐라 `RenderPipelines` 에 등록한 파이프라인은 컴파일에 실패하면 리소스
  리로드 전체가 죽습니다. 이 모드의 파이프라인은 첫 사용 시 컴파일하고, **메시를 만드는 시점에
  미리 컴파일**해서 실패하면 그 메시를 "지원 안 함"으로 처리합니다. 화면에서 사라지는 대신 바닐라로
  그려집니다.
- **셰이더** — `display_instanced.vsh/.fsh` 는 바닐라의 `fog.glsl`, `light.glsl`,
  `projection.glsl`, `dynamictransforms.glsl` 을 `#include` 합니다. 알파 컷아웃, 텍스트 컷아웃 시점,
  단일 채널 글리프(unifont), 무텍스처 레이어, 방향 조명은 파이프라인별 `#define` 으로 켭니다.
- **그리는 순서** — 불투명 → 블렌드 → 깊이 테스트 없는 레이어(비치는 텍스트) 순입니다.

### 텍스트

텍스트의 글자 투명도와 배경색은 매 프레임 보간되는 값이라 메시에 구울 수 없습니다. 그래서 캡처를
**평탄화**합니다. 글자는 알파 255 로, 배경 쿼드는 흰색으로 구워 두고, 실제 색은 레이어별 인스턴스
`tint` 로 넘깁니다. 같은 문장을 다른 속도로 페이드 중인 두 표지판도 메시 하나를 공유합니다.

배경 쿼드는 **밑줄·취소선과 같은 `RenderType`** 을 씁니다(둘 다 폰트 아틀라스의 "이펙트 글리프"
입니다). 레이어로는 구분할 수 없어서, 캡처할 때 배경을 **별도 레이어로 분리해서** 기록합니다
(`LayerBuffers#getBackgroundBuffer`). 그래야 배경이 자기 색과 투명도로만 틴트됩니다.

### 애니메이션 텍스처 (불, 바다랜턴, 용암, 네더 포탈 …) — `animatedTextures`

애니메이션 스프라이트는 아틀라스 안에서 **자리를 옮기지 않습니다.** 그 영역의 픽셀이 교체될 뿐이라 구워 둔
UV 는 계속 유효합니다. 남는 문제는 스프라이트가 계속 넘어가게 하는 일뿐이고, 원인은 **Sodium** 입니다.

- 바닐라는 애니메이션 스프라이트를 무조건 전부 넘깁니다. Sodium 은 이걸 **on-demand** 로 바꿔서, 그
  프레임에 "사용됨"으로 표시된 스프라이트만 넘깁니다. 표시는 원래 렌더 경로가 `BakedQuad` 를 읽을 때
  일어납니다.
- 인스턴싱된 메시는 `BakedQuad` 를 읽지 않으므로 표시되지 않고, 텍스처가 **한 프레임에서 멈춥니다.**

그래서 캡처할 때 `SpriteFinder` 로 UV 를 아틀라스 스프라이트에 역매핑해 그 메시가 쓰는 **애니메이션
스프라이트만** 골라 두고, **틱당 한 번** Sodium 의 `SpriteUtil.markSpriteActive` 로 표시합니다.
Sodium 에 컴파일 의존 없이 리플렉션으로 연결하며, 구버전(static)과 신버전(`INSTANCE`) API 를 모두
지원합니다. 이 연결이 잡히는지는 F3 의 `sodium sprite bridge: on / MISSING / n/a` 로 보입니다.

| `animatedTextures` | 동작 |
| --- | --- |
| `AUTO` (기본) | 표시할 수 있으면 인스턴싱. Sodium 이 있는데 API 를 못 찾으면 그 디스플레이는 바닐라로 |
| `CACHE` | 항상 인스턴싱. 멈출 수 있음을 감수 |
| `BYPASS` | 애니메이션이 있을 수 있는 건 인스턴싱하지 않음 |

### 인스턴싱하지 않는 경우

판단은 자동이고, 해당하는 디스플레이만 바닐라 렌더러로 갑니다. 이유는 F3 에 한 줄씩 나옵니다
(아래 "F3 디버그 줄" 참고).

| 경우 | 이유 |
| --- | --- |
| 셰이더 팩이 켜져 있을 때 | 자체 파이프라인이라 Iris 의 그림자·G-buffer 패스에 보이지 않습니다. `IrisApi` 를 매 프레임 확인하므로 Iris 를 깔아 두고 팩을 꺼 두면 인스턴싱이 돕니다 |
| 발광(glowing) 외곽선이 있는 디스플레이 | 외곽선은 별도 피처 패스에서 그려지는데 그 패스에는 이 모드의 그리기가 참여하지 않습니다 |
| 인챈트 광택(foil) 아이템 | 26.3 미만은 광택이 별도 패스라 재현하지 않습니다. 26.3 은 아이템 셰이더 안에서 그려져 인스턴싱합니다(나침반·시계의 특수 광택, 무늬 방패는 제외) |
| 그림자·네임태그·불꽃·끌줄·블록 파괴·이동 블록·도형 외곽선·파티클·기즈모 제출 | 재현하지 않으므로 수집기가 **명시적으로 거부**합니다 |
| **Fabric 메시** 를 가진 블록·아이템 모델 | 아래 참고 |
| 애니메이션이 있는 아이템(`isAnimated()`) | 구우면 멈춥니다 |
| (참고) 시계·나침반처럼 **모델이 바뀌는** 아이템 | 바닐라에 맡기지 않습니다. 모델이 알려 주는 식별 요소를 키에 넣어 모양마다 메시를 따로 둡니다(1.21.6 이상, 그 아래는 이름으로 제외) |
| 기본 글꼴이 아닌 텍스트 (`defaultFontOnly`) | 아래 "알려진 제한" 참고 |
| 플레이어 머리인데 스킨이 아직 오지 않음 | 스킨이 오면 그때 인스턴싱합니다 |
| 메시가 `maxVerticesPerMesh` 보다 큼 | 폭주한 모델을 막는 안전장치 |

**Fabric 메시를 거부하는 이유.** Fabric 렌더러 API 는 모델이 `Mesh`(QuadEmitter 로 만든 쿼드)를
가지면 `submitBlockModel(…, Mesh, …)` 라는 **별도 오버로드**로 보냅니다. 이 오버로드의 기본 구현은
메시를 버리고 빈 부품 목록으로 바닐라 메서드를 호출합니다. 수집기가 이걸 모르면 지오메트리가
**조용히 사라지고**, 부품과 메시가 함께 있는 모델은 **부품만 캡처된 불완전한 메시**가 바닐라 그리기를
대체해서 모델 일부가 없어집니다. 그래서 메시가 있으면 이유를 밝히고 거부해서 바닐라(Fabric/Sodium)가
그리게 합니다.

**`instancing.fabricMeshes` (기본 켜짐).** 메시를 직접 캡처합니다. Fabric 자신의 이동 블록
렌더러와 같은 방식으로, 쿼드를 `QuadEmitter` 에 흘려서 틴트를 곱하고 조명을 넣고(발광 쿼드는 최대
밝기) 렌더 타입 함수가 고른 버퍼에 씁니다. 다만 이건 렌더러가 이 제출에 하는 일을 **다시 구현한
것**이라 Fabric/Sodium 의 실제 동작과 어긋날 수 있고, 어긋나면 시각 차이가 됩니다. Sodium 0.9.2 에서
불과 아이템 액자 틀이 바닐라와 같게 나오는 것을 확인했고, 다르게 보이는 모델을 만나면 이 옵션을 끄면
됩니다. greedy-meshing 같은 모드가 바닐라 모델을
메시로 바꾸면 불, 아이템 액자 틀 같은 흔한 것들이 모두 여기에 걸립니다.

---

## 호환성

| | |
| --- | --- |
| **Sodium** 0.9.x | 함께 동작을 확인했습니다. Sodium 0.9 부터는 렌더링 전체가 같은 Blaze3D API 위에 있고, 이 모드도 원시 GL 상태를 건드리지 않습니다. 애니메이션 스프라이트는 위의 `SpriteUtil` 연결로 유지합니다 |
| **Iris / 셰이더 팩** | 팩이 켜져 있으면 인스턴싱이 자동으로 꺼집니다. 컬링과 광원 메모는 그대로 동작합니다 |
| **ImmediatelyFast** | 함께 동작을 확인했습니다. `CapturingVertexConsumer does not support optimized vertex writing code paths` 경고가 한 번 뜨는데, 메시를 만들 때만 쓰는 클래스라 매 프레임 비용과는 무관합니다 |
| **Vulkan** | 같은 코드로 동작합니다. 비디오 설정의 그래픽 API 에서 고릅니다. Sodium 의 Vulkan 지원은 실험적입니다 |

---

## 설정

`config/kfc-ultimate-entity-renderer.json` — 최초 실행 시 기본값으로 생성되고, 시작할 때 읽습니다. **Mod Menu 가 있으면 이 모드의 Configure 버튼에서 켜고 끄는 스위치를 바로 바꿀 수 있고**(바로 적용되고 화면을 닫을 때 저장), 숫자 값(반지름, 메시 상한 등)은 이 파일에서만 바꿉니다.

```json
{
  "enabled": true,
  "animatedTextures": "AUTO",
  "instancing": {
    "enabled": true,
    "blockDisplays": true,
    "itemDisplays": true,
    "textDisplays": true,
    "itemEntities": true,
    "placedEntities": true,
    "fabricMeshes": true,
    "entityModels": true,
    "heldItems": true,
    "untexturedLayers": true,
    "translucentTextures": false,
    "defaultFontOnly": false,
    "maxMeshes": 2048,
    "maxVerticesPerMesh": 16384
  },
  "light": {
    "enabled": true,
    "cacheEntries": 4096
  },
  "culling": {
    "enabled": true,
    "margin": 1.0,
    "blockBaseRadius": 2.5,
    "itemBaseRadius": 2.5,
    "textBaseRadius": 3.0,
    "radiusShrinkPerTick": 0.1
  },
  "debug": {
    "hudLines": false,
    "logOnStartup": true,
    "logNotInstanced": true,
    "profile": false,
    "logRenderLayers": false
  }
}
```

| 키 | 설명 |
| --- | --- |
| `enabled` | 마스터 스위치. `false` 면 바닐라와 같게 동작 |
| `animatedTextures` | `AUTO` / `CACHE` / `BYPASS`. 위의 표 참고 |
| `instancing.enabled` | GPU 인스턴싱 전체 |
| `instancing.blockDisplays` `itemDisplays` `textDisplays` | 타입별 스위치. 시각 버그의 **이분법**에 가장 빠릅니다 |
| `instancing.fabricMeshes` | Fabric `Mesh` 를 가진 블록 모델(greedy-meshing 같은 모드가 바닐라 모델을 바꾸면 불이나 아이템 액자 틀이 여기에 해당)을 인스턴싱합니다. 화면이 바닐라와 다르게 보이는 모델이 있으면 끄세요. 그러면 바닐라가 그립니다 |
| `instancing.entityModels` | 엔티티 모델(플레이어, 몹, 갑옷, 배 등 모델 부위 트리로 그리는 것 전부)을 **부위별로** 인스턴싱합니다. 부위는 고정된 상자 묶음이고 애니메이션은 부위를 움직일 뿐이라, 부위를 한 번 캡처해 두고 엔티티마다 부위 행렬만 넘깁니다. 발광 외곽선·반짝임(26.3 의 장식 없는 갑옷은 예외)·디졸브·텍스처 행렬 레이어와 캡처되지 않는 부위가 있는 모델은 통째로 바닐라가 그립니다. 이미시브(눈 발광), 오버레이 없는 레이어(갑옷), 면별 조명, UV 매핑(갑옷 장식)은 재현합니다. 플레이어 모델은 스킨 겉옷 때문에 반투명 렌더 타입을 쓰므로 **기본 엔티티 셰이더의 반투명 레이어는 허용**하고, 블렌드 단계(솔리드 패스 끝)에서 그립니다 |
| `instancing.placedEntities` | 아이템 액자의 틀과 그림. 조명이 균일한 그림은 인스턴스 하나이고, 블록마다 조명이 다른 큰 그림은 **블록 하나가 인스턴스 하나**입니다(인스턴스 하나에는 조명이 하나뿐이라서). 후자는 바닐라 렌더러를 한 번 호출하되 블록마다 구분 값을 조명으로 넣어 캡처하고, 그 값으로 블록별 메시를 쪼갭니다 |
| `instancing.heldItems` | 엔티티가 3인칭에서 손에 든 아이템. 손 아이템 상태에 표식을 달고, 제출 시점에 **아이템이 실제로 풀린 모델**(쿼드·변환·틴트)로 키를 만듭니다. 활의 당김 단계나 방패 막기처럼 든 사람에 따라 모델이 달라지기 때문입니다. 머리·방패·현수막(전용 렌더러)은 렌더러 객체와 스택 데이터(값 비교)를 키에 넣어 함께 인스턴싱하고, 아이템 반짝임은 1.21.9 이상에서 함께 인스턴싱합니다(아래 "인챈트 반짝임"). 1인칭 손은 투영이 달라 대상이 아닙니다 |
| `instancing.itemEntities` | 떨어진 아이템, 아이템 액자 속 아이템, 던진 아이템(눈덩이·진주·포션). 스택이 그리는 사본 하나가 인스턴스 하나입니다. 액자 틀과 지도는 바닐라가 그립니다 |
| `instancing.untexturedLayers` | 텍스처 없는 레이어(텍스트 배경 쿼드) |
| `instancing.translucentTextures` | 기본 `false`. 블렌드 레이어가 **반투명 픽셀**(알파가 중간값)을 읽는 경우의 처리입니다. 레이어가 아니라 픽셀로 판단하므로 블렌드 레이어를 쓰는 플레이어 스킨은 대상이 아닙니다. 기본값에서는 **모든 버전**에서 해당 인스턴스(몹 모델 부위 포함)를 먼 것부터 정렬해 따로 그립니다(`SortedDraws`). 26.3 의 "향상된 투명도"는 순서와 무관한 방식이라 전용 파이프라인 세 개로 단계마다 그립니다. 인스턴스 단위 정렬이라 서로 겹치거나 뚫고 지나가는 것은 바닐라와 다를 수 있고, 1.21.x 의 Fabulous 그래픽에서는 메인 타깃에 그리기 때문에 겹친 유리 너머가 바닐라와 조금 다를 수 있습니다. 틴트 알파가 255 미만인 모델(투명화 상태의 같은 팀원 등)도 같은 정렬 경로로 그립니다. 26.1 미만에서 이런 모델이 쓰는 `rendertype_item_entity_translucent_cull` 셰이더는 조명 + 0.1 컷아웃 + 오버레이 없음이라 인스턴싱 대상입니다. `true` 로 하면 정렬을 생략합니다 |
| `instancing.defaultFontOnly` | 기본 글꼴 텍스트만 인스턴싱 |
| `instancing.maxMeshes` | 캐시에 둘 메시 수. 넘으면 비우고 처음부터. 키가 반복되지 않는 무언가가 있다는 신호입니다 |
| `instancing.maxVerticesPerMesh` | 한 디스플레이의 정점 상한 |
| `light.enabled` / `light.cacheEntries` | 광원 메모와 그 크기 |
| `culling.enabled` | 프러스텀 컬링 |
| `culling.margin` | 모든 박스에 더하는 여유(블록). 화면 가장자리에서 튀는 것을 막습니다 |
| `culling.blockBaseRadius` `itemBaseRadius` `textBaseRadius` | 타입별 기본 반지름 |
| `culling.radiusShrinkPerTick` | 박스가 줄어드는 속도(틱당) |
| `debug.hudLines` | F3 에 이 모드의 카운터를 추가 |
| `debug.logOnStartup` | 시작 로그에 요약 한 줄 |
| `debug.profile` | 구간별 시간 측정 |
| `debug.logRenderLayers` | 만난 렌더 레이어를 한 번씩 로그에 남김 |
| `debug.logNotInstanced` | 바닐라에 맡긴 사유를 **종류별로 처음 나타났을 때 한 번만** 로그(`kfc-ultimate-entity-renderer/not-instanced`)에 남기고, 처음 본 대상(블록 상태, 아이템, 텍스트, 모델 부위)도 같이 적습니다. 같은 사유는 다시 적지 않습니다(세션 동안 유지, 최대 256종) |

이전 버전의 `fallback` 섹션과 `instancing.skinArrayLayers`, `debug.view` / `ignoreDepth` /
`ignoreFaceCulling` / `glDiagnostics` 는 **없어졌습니다.** 남아 있어도 무시됩니다.
옛 섹션 구성(`fallback` 등)을 쓰는 파일은 시작할 때 `.json.bak` 으로 복사해 둡니다. 이름이 그대로인 키의
값은 유지되고, 없어진 키만 빠진 채로 다시 저장됩니다.

---

## F3 디버그 줄

`debug.hudLines` 를 `true` 로 하면 F3 화면의 왼쪽 열에 `[UER]` 줄이 붙습니다. 보이지 않으면 F3+F6
편집 화면에서 이 모드의 `stats` 항목이 켜져 있는지 확인하세요(1.21.9 이상). 1.21.8 이하에는 F3 항목 편집이 없어서 왼쪽 열 끝에 바로 붙습니다.

```
[UER] displays: block 2, item 88, text 20
[UER] of which instanced: block 0, item 88, text 16 | on (meshes 94 ok, 16 rejected, 262 builds)
[UER]   not instanced: non-default-font 3
[UER]   not instanced: block-unsupported: capture refused: fabric mesh (block) 2
[UER] instances submitted 105 -> drawn 105 in 31 calls
[UER] meshes 110 (builds 262, wipes 0) | pool 90 unique (shared 8)
[UER] light cache hit: 72%
[UER] sodium sprite bridge: on
```

- **1행** 은 이번 프레임에 렌더러로 넘어온 전체, **2행** 은 그중 인스턴싱된 수입니다. 차이가 인스턴싱하지
  못한 것이고, 그 이유가 아래에 한 줄씩 나옵니다.
- 숫자는 **한 프레임 기준**, 즉 지금 화면에 있는 개수입니다. 이유 줄은 한 프레임 전의 값을
  보여 줍니다(F3 줄이 이번 프레임의 제출보다 먼저 만들어지기 때문입니다).
- `submitted → drawn` 이 벌어지면 수집은 됐는데 그려지지 않은 것입니다. `calls` 대비 `drawn` 이 배칭
  효과입니다(위 예시는 인스턴스 105개를 31번에 그렸습니다).
- **`builds` 는 장면이 안정되면 멈춰야 합니다.** 계속 오르면 캐시 키가 자기 자신과 맞지 않아 매
  프레임 다시 캡처하고 있는 것입니다.
- `rejected` 는 캐시에 쌓인 "지원 안 함" 이력이라 **지금 화면과 같지 않습니다.**
- 2행 끝의 상태가 `on` 이 아니면 이유가 적힙니다: `off (shader pack in use)`, `off (config)`,
  `off (frame hook never ran)`.

**이유 줄 읽는 법**

| 표시 | 뜻 |
| --- | --- |
| `non-default-font` | 기본 글꼴이 아닌 텍스트 (`defaultFontOnly`) |
| `block/item/text: glowing` | 발광 외곽선이 있음 |
| `item: animated or no key` | 애니메이션 아이템이거나 키를 만들 수 없음 |
| `item: empty` / `text: no data` | 그릴 것이 없음 |
| `…: instancing inactive` | 셰이더 팩이 켜져 있거나 설정이 꺼져 있음 |
| `not collecting (drawn outside the level pass)` | 월드 렌더 밖(GUI 등)에서 그려진 디스플레이 |
| `…-unsupported: capture refused: <사유>` | 수집기가 재현할 수 없는 제출을 만남. 사유: `outline` `foil` `text-outline` `shadow` `nametag` `flame` `leash` `crumbling` `moving-block` `breaking-block` `shape-outline` `particles` `gizmos` `fabric mesh (block/item), instancing.fabricMeshes is off` |
| `…-unsupported: captured nothing (blockParts=N quads=M otherSubmits=K)` | 캡처가 비어 있음. 숫자는 수집기가 받은 제출 수 |
| `…-unsupported: pipeline did not compile: …` | 그 레이어의 파이프라인 컴파일 실패 |
| `…-unsupported: layer not describable: …` | 레이어를 래스터 상태로 설명할 수 없음 |
| `…-unsupported: animated sprite, cannot keep it ticking` | 애니메이션 스프라이트가 있는데 Sodium 연결이 없음 |
| `…-unsupported: not quads (N vertices)` | 쿼드가 아닌 지오메트리 |
| `skin-pending` | 머리의 스킨이 아직 도착하지 않았거나, 재시도 대기 중 |

### 구간별 시간 측정 (`debug.profile`)

켜면 한 줄이 더 붙습니다. 30프레임 평균 밀리초입니다. 디스플레이 하나당 구간마다 시계를 두 번 읽으므로
측정용이지 켜 두고 플레이할 것은 아닙니다.

```
[UER] ms/frame: cull 0.08, build 0.00, submit 0.92, draw 0.19
```

| 구간 | 무엇 |
| --- | --- |
| `cull` | 화면 안인지 판정 + 바운딩 박스 계산 |
| `build` | 지오메트리 캡처와 업로드. **장면이 안정되면 0이어야 합니다** |
| `submit` | 캐시 조회 + 레이어당 인스턴스 1개 기록. 인스턴싱의 디스플레이당 비용 |
| `draw` | 인스턴스 업로드와 드로우 호출 |

`submit` 안에서 `build` 가 일어나므로 두 값은 포함 관계입니다.

---

## 빌드

```bash
./gradlew build          # Windows: gradlew.bat build
```

결과물은 `build/libs/kfc-ultimate-entity-renderer-<version>.jar` 입니다. `-sources.jar` 는 배포용이
아닙니다. 개발 중 실행은 `./gradlew runClient` 입니다.

JDK 25 가 필요합니다. 26.x 는 난독화되지 않아서 매핑 설정이 없습니다(Mojang 이름을 씁니다).

### 정적 검사 (`tools/verify.py`)

```bash
python3 tools/verify.py       # 저장소 루트에서
```

컴파일러 없이 돌릴 수 있는 검사입니다. 괄호 균형, import 해소, 미사용 import / private 멤버,
`Name.member` 해소, 설정 필드와 enum 상수의 존재 여부, 그리고 **이 README 의 설정 예시와 `DroConfig` 의
일치**를 봅니다. Gson 은 모르는 키를 조용히 무시하므로, 낡은 예시는 런타임에 아무 문제도 일으키지
않고 아무 효과도 없는 설정만 가르치게 됩니다. 설정을 바꿨다면 위의 JSON 예시도 같이 고쳐야 통과합니다.

---

## 문제가 생기면

1. `debug.hudLines` 를 켜세요. 인스턴싱이 도는지, 안 돈다면 왜 그런지가 거기 다 나옵니다.
2. `enabled` 를 `false` 로 두고 증상이 사라지는지 보세요. 이 모드가 원인인지 가립니다.
3. 렌더링이 이상하면 `instancing.enabled` 를 먼저 끄세요. 가장 침습적인 기능입니다. 여기서 증상이
   사라지면 `blockDisplays` / `itemDisplays` / `textDisplays` / `itemEntities` 를 하나씩 꺼서
   **어느 타입인지**까지 좁히세요. 가장 빠른 이분법입니다.
4. 디스플레이가 화면 가장자리에서 사라지면 `culling.margin` 을 키우거나 `culling.enabled` 를 끄세요.
5. 애니메이션 텍스처가 한 프레임에서 멈추면 F3 의 `sodium sprite bridge` 를 먼저 보고,
   `animatedTextures` 를 `BYPASS` 로 두세요.
6. 셰이더 팩을 쓰는데 디스플레이가 이상하면, 팩이 켜져 있는 동안 인스턴싱이 꺼진다는 점을 확인하세요.
   F3 에 `off (shader pack in use)` 가 나옵니다.
7. Vulkan 에서만 이상하면 비디오 설정에서 OpenGL 로 바꿔 비교하세요. 같은 코드라 차이가 있다면 알려
   주시는 것이 좋습니다. 그때는 `latest.log` 와 함께 같은 장면의 F3 를 보내 주세요.
8. 원인이 안 잡히면 `debug.logRenderLayers` 로 이 모드가 만난 레이어와 읽어 낸 래스터 상태를 로그에서
   확인할 수 있습니다.

---

## 무결성 검사

```bash
./gradlew integrityCheck
```

프레임당 할당을 없애려고 다시 쓴 세 가지 로직이 이전 버전(1.4.6)의 알고리즘과 **같은 결과**를 내는지,
무작위 입력으로 비교합니다. jar 에는 들어가지 않습니다.

| 대상 | 비교하는 것 |
| --- | --- |
| 드로우 순서 (`DrawOrder`) | 불투명은 파이프라인·텍스처로 묶고 블렌드·깊이 없음은 제출 순서를 지키는, 최종 드로우 순서 |
| 모델 부위 순회 (`ModelTree`) | 그려지는 부위의 목록과 순서, 그리고 부위 행렬(비트 단위로 동일) |
| 손에 든 아이템 키 (`HeldItemKeys`) | 키가 생기는 조건, 같은 메시로 묶이는 관계, 안 바뀐 상태가 같은 키 객체를 돌려받는지 |

게임 없이 돌릴 수 있는 로직만 다룹니다. GPU 로 가는 인스턴스 바이트처럼 렌더러가 있어야 하는 부분은
이 검사의 범위 밖이고, 게임에서 눈으로 확인해야 합니다.

## 알려진 제한

- **기본 글꼴이 아닌 텍스트(유니폰트)** 는 한때 글자가 뭉개져서 바닐라로 보냈습니다. 원인은 렌더
  타입이 텍스처 샘플러를 **따로 지정**하는 것을 무시한 것이었고(바닐라 `RenderSetup` 은 지정이 있으면
  그것을, 없을 때만 텍스처 자신의 샘플러를 씁니다), 고친 뒤 바닐라와 같게 나오는 것을 확인했습니다.
  `defaultFontOnly` 는 이제 기본 꺼짐이고, 글꼴 문제를 이분법으로 좁힐 때만 켭니다.
- **반투명 정렬.** 반투명 픽셀이 없는 블렌드 레이어는 정렬 없이 한 번에 그립니다. 반투명 픽셀이 있으면
  위 `translucentTextures` 설명처럼 거리순으로 그리지만, 물·구름 같은 바닐라 반투명과의 앞뒤는 다를 수 있습니다.
- **바닐라에 맡기는 것들.** 인스턴싱 셰이더가 재현하지 않는 것은 항상 바닐라가 그립니다. 일부
  인챈트 반짝임(아래 참고), 에너지 소용돌이·돌풍처럼 텍스처
  행렬을 쓰는 레이어, 디졸브(엔더 드래곤 사망), 발광 외곽선(별도 렌더 타깃), 블록 엔티티(상자, 표지판 등),
  1인칭 손(투영이 다름). 화면은 같고 이 모드의 최적화만 받지 못합니다.

- **인챈트 반짝임.** 26.3 은 아이템·엔티티 셰이더 안에서 그리므로(`GLINT`, `GlintSampler`, 스크롤 행렬)
  아이템 디스플레이, 떨어진 아이템, 손에 든 아이템, 장식 없는 갑옷까지 인스턴싱합니다. 그 밖에는 깊이
  `EQUAL` 인 별도 패스라, 아래 모델만 인스턴싱하면 반짝임이 사라집니다. 반짝이는 갑옷(장식이
  있는 것), 26.2 이하의 레이어가 둘 이상인 갑옷(가죽), 방패·삼지창 같은 전용 렌더러 아이템, 던진 삼지창, 무늬 방패는 통째로 바닐라가 그립니다.
  1.21.9 ~ 26.2 는 아이템의 반짝임이 별도 패스(`core/glint`)라서, 아이템 본체와 같은 정점을 그 패스
  레이어에도 담아 본체 뒤에 인스턴싱합니다(아이템 디스플레이, 떨어진 아이템, 손에 든 아이템). 장식이
  없고 레이어가 하나인 갑옷도 반짝임 제출(`armorEntityGlint`)을 본체와 함께 인스턴싱하며, 둘 다 되지
  않으면 둘 다 바닐라입니다. 그 밖의 엔티티 모델 반짝임은 바닐라입니다. 반투명 레이어는 반짝임보다 나중에 그려지게 되므로, 반투명
  픽셀이 있는 아이템에 반짝임이 있으면 통째로 바닐라가 그립니다. 1.21.8 이하의 반짝임은 바닐라입니다.

## 1.21.5 판에서 달라진 것

26.x 에서 렌더링 구조가 바뀌어서 다음이 달라졌습니다.

- 인스턴싱의 정점 캡처를 `VertexConsumer` 가로채기에서 **제출 수집기** 방식으로 다시 만들었고, 그리기를
  원시 GL 에서 **렌더 패스 API** 로 옮겼습니다. 그 결과 OpenGL 3.3 요구, 렌더 타깃을 직접 잡기,
  텍스처 필터 보정, 별도 FBO 같은 GL 전용 우회가 모두 필요 없어졌습니다.
- **CPU 폴백 캐시(블록 모델 / 아이템 렌더 상태)와 후면 컬링을 제거했습니다.** 26.x 에서는 바닐라가
  모델을 미리 풀어 두기 때문에 같은 설계가 맞지 않았고, 인스턴싱이 처리하지 못하는 디스플레이는 바닐라
  렌더러로 갑니다.
- **플레이어 머리용 스킨 텍스처 배열을 없앴습니다.** GL 전용이었습니다. 이제 스킨마다 메시가 따로이고,
  스킨별로 인스턴싱됩니다. 스킨이 아주 많으면 드로우 콜이 늘 수 있습니다.
- `threatengl` 의존이 없어졌습니다.

---

## 라이선스

All Rights Reserved. 자세한 내용은 `LICENSE` 를 보세요.
