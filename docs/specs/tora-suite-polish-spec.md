# Tora Suite Polish — 기술 명세서 (Specification)

- **연결 의도 문서**: [tora-suite-polish.md](../intent/tora-suite-polish.md)
- **대상 저장소**: `E:/Projects/project_8` (알바토라), `E:/Projects/project_9` (오토 클리커), `E:/Projects/project_11` (토라박스)

---

## 1. `#6038FF` 브랜드 컬러 토큰 표 (Light / Dark / AMOLED)

| 토큰 | Light | Dark (Midnight Violet) | AMOLED Pure Black |
|---|---|---|---|
| `canvas` / `background` | `#F4F3FA` | `#0B0A14` | `#000000` |
| `surfaceBase` / `surface` | `#FFFFFF` | `#141222` | `#0F0D18` |
| `surfaceElevated` | `#F6F5FC` | `#1C192E` | `#171526` |
| `surfaceField` / `field` | `#ECEAF6` | `#191628` | `#141221` |
| `surfaceGlass` / `glass` | `#FFFFFF` | `#161425` | `#12101E` |
| `surfaceOverlay` / `sheet` / `dialog` | `#FFFFFF` | `#221E36` | `#1D1A2E` |
| `surfaceVariant` | `#EAE7F5` | `#25213B` | `#201D34` |
| `heroGradientTop` | `#FFFFFF` | `#1F1B33` | `#1B172C` |
| `heroGradientBottom` | `#F5F3FE` | `#131120` | `#0C0A14` |
| `shimmerBase` | `#EAE7F5` | `#1B182C` | `#161324` |
| `shimmerHighlight` | `#F7F5FE` | `#2A2542` | `#24203B` |
| `borderSubtle` / `hairline` | `0x0F000000` (6%) | `0x14FFFFFF` (8%) | `0x1AFFFFFF` (10%) |
| `borderHighlight` / `hairlineStrong` | `0xCCFFFFFF` (80%) | `0x24FFFFFF` (14%) | `0x29FFFFFF` (16%) |
| `dividerSubtle` | `0x0D000000` (5%) | `0x12FFFFFF` (7%) | `0x14FFFFFF` (8%) |
| `accent` | `#6038FF` | `#7A5AF8` | `#7F61FF` |
| `accentText` | `#522CE8` | `#A892FF` | `#AE99FF` |
| `accentSoft` / `infoSoft` | `0x1A6038FF` | `0x2E7A5AF8` | `0x2E7F61FF` |

### 앱별 보조 색상 및 예외 규칙
- **알바토라 (`project_8`)**
  - `AlbaTheme.semantic.info` → Light `#6038FF`, Dark `#7A5AF8` (`onInfoSoft`: `#522CE8` / `#A892FF`)
  - `JobAccentPalette` 최상단에 `"바이올렛" to 0xFF6038FF` 추가(기존 `"블루" to 0xFF1A8CFF`는 하위 호환을 위해 유지)
  - 신규 근무/정규 알바 기본 색상 폴백 `0xFF6038FFL`
  - 위젯 액센트(`AlbaToraWidgetUpdater.kt`, `colors.xml`): Light `#6038FF`, Dark `#7A5AF8`
- **오토 클리커 (`project_9`)**
  - `modeSingle` → `iris.accent` (`#6038FF` / `#7A5AF8` / `#7F61FF`)
  - `modeMulti` → Amber 유지 (`#E07C00` / `#FF9F0A`)
  - `modeScenario` → Cyan/Teal로 분리 (`#0891B2` Light / `#22D3EE` Dark)하여 `modeSingle`과 시각적 충돌 방지
  - 오버레이(`OverlayViews.kt`) 및 공유 카드(`ShareCardGenerator.kt`): `#6038FF` / `#7A5AF8`
  - `amoledBlackEnabled` 설정을 ViewModel → MainActivity → AutoClickerIrisTheme → IrisDesignTokens → MoreSettingsScreen 스위치에 연결
- **토라박스 (`project_11`)**
  - `transit`, `tiles.blue` → `#6038FF` (Light), `#7A5AF8` (Dark), `#7F61FF` (AMOLED)
  - Glance 위젯 3종(`ToraBoxGlanceWidget`, `ToraBoxCompactWidget`, `ToraBoxFocusWidget`): day `#6038FF`, night `#7A5AF8`, 배경 `#F4F3FA` / `#0B0A14`, 카드 `#FFFFFF` / `#141222`
  - 공유 카드(`ShipmentShareRenderer.kt`) 및 신규 송장 기본 색상(`AddEditShipmentScreen.kt`): `#6038FF` / `#7A5AF8`
- **공통 `iris-core` / `iris-inputs`**
  - `IrisColors.kt`: `IrisVioletLight = Color(0xFF6038FF)`, `IrisVioletDark = Color(0xFF7A5AF8)` 추가, `irisDarkColors()` / `irisLightColors()` 기본 `accent`·`accentText` 교체(`IrisBlue`, `IrisSettingsBlue` 별칭은 소스 호환성을 위해 보존)
  - `TextFields.kt`: `IrisUnderlineTextField`의 포커스 밑줄/커서 색을 `colors.accent`로 교체

---

## 2. 공용 마크다운 파서 & 렌더러 (`iris-content/MarkdownText.kt`)

### 순수 Kotlin 파서 (`IrisMarkdownParser`)
Android 런타임 의존성 없이 JVM 단위 테스트로 직접 검증 가능한 구조:

- **블록 문법 (`MarkdownBlock`)**
  - `Heading(level, inlines)`: `# `, `## `, `### `
  - `BulletItem(indentLevel, orderedMarker, inlines)`: `- `, `* `, `+ `, `1. ` (`indentLevel = leadingSpaces / 2`)
  - `Quote(inlines)`: `> `
  - `CodeBlock(code)`: fenced ```` ``` ````
  - `Table(headers, rows)`: GFM 파이프 테이블 (`| col | col |` + `| --- | --- |` 구분선 감지)
  - `Divider`: `---`, `***`, `___`
  - `Paragraph(inlines)`: 일반 텍스트 단락
- **인라인 문법 (`MarkdownInline`)**
  - `Text(text)`
  - `Bold(children)`: `**...**`, `__...__`
  - `Italic(children)`: `*...*`, 및 비단어 경계의 `_..._` (`app_universal_release.apk` 등 스네이크 케이스 오탐 방지)
  - `Strikethrough(children)`: `~~...~~`
  - `Code(code)`: `` `...` ``
  - `Link(label, url)`: `[label](url)`
- **안정성 규칙**: `\r\n` → `\n` 정규화, 빈 문자열 처리, 닫히지 않은 마커는 원문 리터럴로 안전하게 폴백하며 예외를 발생시키지 않는다.

### Compose 렌더러 (`IrisMarkdownText`)
- `val blocks = remember(markdown) { IrisMarkdownParser.parse(markdown) }`로 파싱 결과 캐싱
- 스타일 규칙:
  - H1 `16.sp` Bold / H2 `15.sp` Bold / H3 `14.sp` SemiBold(`accentColor`)
  - 불릿: `indentLevel * 14.dp` 들여쓰기 + `accentColor` 도트(또는 고정폭 순서 마커)
  - 인라인 코드: `FontFamily.Monospace`, `12.sp`, `colors.surfaceVariant` 배경, `accentColor` 텍스트
  - 인용문: 좌측 `3.dp` `accentColor` 바 + 연한 배경 틴트
  - 코드 블록: `8.dp` 스쿼클 `colors.surfaceVariant` 배경 + 모노스페이스 `12.sp`
  - 테이블: `10.dp` 스쿼클 테두리(`0.5.dp` `colors.divider`), 헤더 행 `colors.surfaceVariant.copy(alpha = 0.7f)`, 행 간 미세 구분선, 균등 가중 컬럼
  - 구분선: `1.dp` `colors.divider`

---

## 3. 시그니처 티켓 UI (`IrisTicketShape` + `IrisTicketDivider`)

- **`iris-core/IrisShapes.kt` — `IrisTicketShape`**
  - 파라미터: `cornerRadius: Dp = 24.dp`, `notchRadius: Dp = 10.dp`, `notchCenterYPx: Float = -1f`
  - `notchCenterYPx`가 상/하단 코너 반경 안전 구간(`r + nr < ny < h - r - nr`) 밖이면 `Outline.Rounded`로 폴백한다.
  - 내부에 `@Volatile` 단일 엔트리 캐시(`width`, `height`, `density`)를 두어 레이아웃 크기가 유지되는 동안 `Path` 재할당을 0회로 유지한다.
- **`iris-content/TicketDivider.kt` — `IrisTicketDivider`**
  - 기본 높이 `20.dp`, 좌우 인셋 `14.dp`.
  - `drawWithCache`로 `PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)`와 스트로크를 캐싱해 수평 중앙 점선을 그린다.
- **적용 위치 (3개 앱 대표 Hero 카드 한정)**
  - `project_8`: `WorkDetailScreen.kt` (`wd_hero`)
  - `project_9`: `MacroDetailScreen.kt` (`hero_card`), `RunHistoryScreen.kt` (`history_summary_hero`)
  - `project_11`: `ShipmentDetailScreen.kt` (`hero_detail`) — `ToraHeroCard` 비-글래스 경로를 `drawWithCache` + `drawOutline`으로 업그레이드하여 노치 외곽선을 따라 끊김 없는 테두리 렌더링

---

## 4. 통합 인앱 업데이트 팝업 (`AppUpdateDialog`)

- **검사 정책**: 3개 앱 모두 `ViewModel.init`에서 `AppUpdater.cleanupCache(application)` 및 `checkForUpdate(manual = false)`를 호출한다. (토라박스 누락분 복구)
- **버튼 정책**: `Available` 상태에서 **`"나중에"`** / **`"업데이트"`** 2버튼 고정(건너뛰기·쿨다운 없음).
- **UI 레이아웃 규격**
  - `IrisDialogContainer` 기반, 상태 전환은 부드러운 페이드+스케일 애니메이션 적용.
  - `Available`:
    - 버전 전환 배지: `"v현재 → v최신"` (`colors.accentText`, `tnum`)
    - 패키지 메타: `"기기 맞춤 패키지: <ABI> (<용량 MB>)"`
    - 릴리즈 노트 박스: `heightIn(max = 240.dp)`, `surfaceElevated` 배경, `0.5.dp` 헤어라인 테두리, 스쿼클 `sm`, 세로 스크롤, `IrisMarkdownText` 렌더링
  - `Downloading`: 진행 중 닫기 차단, 퍼센트 + `IrisProgressBar` + `downloaded MB / total MB (ABI)` 표시
  - `ReadyToInstall`: `needsPermission == true`일 때 **`"권한 설정"`** 버튼 제공 + `"설치 실행"` + `"닫기"` (알바토라 `MainScaffoldScreen`에 `viewModel::openInstallUnknownSourcesSettings` 연결)
  - `Error`: 오류 메시지(`danger`/`error` 컬러) + `"닫기"` + 조건부 `"다시 시도"`

---

## 5. 스캐폴드 통일 및 무손실 최적화 체크리스트

- [x] `project_11/ShipmentDetailScreen.kt`: `IrisScaffold` → `IrisLargeTitleScaffold` + `LargeTitle` + 태블릿 `sidePad` 정렬 유지
- [x] `project_11/AddEditShipmentScreen.kt`: `IrisScaffold` → `IrisLargeTitleScaffold` + `LargeTitle` + 태블릿 `sidePad` 정렬 유지
- [x] `iris-core/IrisShapes.kt`: `IrisTicketShape` 단일 엔트리 `Outline` 캐싱 (3개 앱)
- [x] `iris-navigation/BottomNavPill.kt`: `DockedCradleNavShape` 단일 엔트리 `Outline` 캐싱 (3개 앱)
- [x] `iris-content/TicketDivider.kt`: `drawWithCache` 기반 점선 캐싱 (3개 앱)
- [x] `iris-content/MarkdownText.kt`: `remember(markdown)` AST 파싱 캐싱 (3개 앱)
- [x] `project_11/ToraIrisComponents.kt`: `ToraHeroCard` 비-글래스 렌더링 `drawWithCache` + `drawOutline` 통합
- [x] `iris-inputs/TextFields.kt`: 포커스 밑줄/커서 하드코딩 `IrisSettingsBlue` 제거 → `colors.accent`
