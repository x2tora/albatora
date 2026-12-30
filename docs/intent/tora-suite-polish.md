# Tora Suite Polish — 의도 문서 (Statement of Intent)

- **작성일**: 2026-12-31
- **대상 앱 (3종 통합 마감)**
  - **알바토라 (`project_8`)**: `com.albatora.app` (`x2tora/albatora`, 현재 기준 `v4.5.0`)
  - **오토 클리커 (`project_9`)**: `com.xitora.autoclicker` (`x2tora/autoclicker`, 현재 기준 `v5.5.0`)
  - **토라박스 (`project_11`)**: `com.x2tora.torabox` (`x2tora/tora-box`, 현재 기준 `v5.3.0`)

## 1. 배경 및 목적
내비게이션 바(Docked Curved-Cradle + Bold Duotone + Glowing Dot + 중앙 `+` 플로팅 카드) 구조 통일 이후, 3개 앱의 **브랜드 색상 일관성, 핵심 카드 시그니처, 인앱 업데이트 경험, 스캐폴드 통일성, 무손실 렌더링 최적화**를 상용 AAA급 수준으로 끌어올리기 위한 선제적 마감 작업이다.

## 2. 확정 요구사항 (Scope)
1. **`#6038FF` 브랜드 테마 통일 (Light / Dark / AMOLED + 은은한 바이올렛 틴트)**
   - 기본 액센트를 `#6038FF` 계열로 통일하되 라이트/다크/AMOLED 순수 블랙 환경에서 명도 대비(WCAG AA+)와 시각적 안정감을 확보한다.
   - 캔버스·서피스·히어로 그라데이션에 미세한 바이올렛 틴트를 적용하고, 홈 위젯·공유 카드·오버레이 기본 강조색도 함께 정렬한다.
   - 오토 클리커(`project_9`)에 이미 모델만 존재하던 `amoledBlackEnabled` 설정을 ViewModel, Theme, MainActivity, 설정 화면 스위치까지 완전히 연결한다.
2. **알바토라 시그니처 티켓 UI (`IrisTicketShape` + `IrisTicketDivider`) 이식**
   - 알바토라 `WorkDetailScreen`의 가장자리 반원 노치 + 점선 절취선 티켓 디자인을 공용 Iris 컴포넌트로 승격·캐싱한다.
   - 적용 범위는 **상세·요약 대표 Hero 카드에만 한정**한다.
     - 알바토라: `WorkDetailScreen` 상단 근무 상세 티켓
     - 오토 클리커: `MacroDetailScreen` 상단 매크로/워크스페이스 요약 티켓, `RunHistoryScreen` 누적 실행 요약 티켓
     - 토라박스: `ShipmentDetailScreen` 상단 운송장 보딩패스 티켓
3. **실행 시 자동 업데이트 검사 & 실제 마크다운 렌더링 팝업 (3개 앱 통일)**
   - **매 앱 실행 시** GitHub 최신 릴리즈를 자동 검사하고 새 버전이 있으면 즉시 팝업을 띄운다.
   - 팝업 보조 버튼은 **`"나중에"` 단일 버튼**만 유지한다(버전 건너뛰기/24시간 쿨다운 미도입).
   - 토라박스(`project_11`) `ToraBoxViewModel.init`에 누락되어 있던 캐시 정리 및 자동 업데이트 검사를 복구한다.
   - 알바토라(`project_8`) `AppUpdateDialog`를 버전 전환 배지(`v현재 → v최신`), 기기 맞춤 ABI/용량, 스크롤 가능한 마크다운 노트, 진행률/용량 표시, 알 수 없는 출처 설치 권한 설정 버튼을 갖춘 3개 앱 통합 규격으로 업그레이드한다.
   - 외부 라이브러리 없이 가벼운 자체 Compose 마크다운 렌더러(`IrisMarkdownText`)를 공용 `iris-content` 모듈에 구현하고 파싱 결과를 `remember(markdown)`으로 캐싱한다.
4. **UI/UX 구조 통일 및 무손실 최적화**
   - 3개 앱 전체에서 유일하게 남아 있던 비-LargeTitle 화면인 토라박스 `ShipmentDetailScreen`, `AddEditShipmentScreen`을 `IrisLargeTitleScaffold`로 전환한다.
   - 비주얼을 훼손하지 않으면서 `IrisTicketShape`, `DockedCradleNavShape`의 `Outline`/`Path` 단일 엔트리 캐싱, `IrisTicketDivider`의 `drawWithCache` 적용, 마크다운 AST 캐싱으로 불필요한 프레임별 할당을 제거한다.
   - `iris-inputs/TextFields.kt`에서 다크 모드 포커스 밑줄/커서가 하드코딩된 `IrisSettingsBlue`를 쓰던 문제를 `colors.accent`로 수정한다.

## 3. 보존 사항 및 비목표 (Non-Goals & Preservation)
- **런처 아이콘 유지**: 각 앱 고유의 앱 아이콘 및 스플래시 아이콘 배경색은 변경하지 않는다.
- **시맨틱 상태 색상 유지**: 입금 완료/배송 완료/실행(그린), 입금 대기/배송 출발/경고/다중 모드(앰버), 오류/미수금/삭제(레드)는 의미 구분을 위해 보존한다.
- **비즈니스 로직 보존**: ViewModel 데이터 계약, DB/직렬화 스키마, 기존 저장된 작업/송장 사용자 지정 색상은 훼손하지 않는다.
- **홈 리스트 아이템 티켓화 금지**: 티켓 컷아웃은 대표 Hero 카드에만 사용하며 일반 리스트 항목에는 적용하지 않는다.
- **릴리즈 보류 게이트**: 이번 작업에서는 **버전 코드/버전명 상향, Git 커밋/태그, GitHub Release 발행을 수행하지 않는다.** 3개 앱의 서명된 범용 APK(`app-universal-release.apk`)를 먼저 제공해 실기기 검증을 마친 뒤 릴리즈한다.

## 4. 완료 기준 (Success Criteria)
- 3개 앱 모두 기존 단위 테스트(`30`, `18`, `34`)와 신규 `IrisMarkdownParserTest`가 통과한다.
- 3개 앱 `app-universal-release.apk` 모두 `apksigner` V2 서명 검증을 통과한다.
- Android 에뮬레이터(API 36) 실구동 점검에서 크래시(`AndroidRuntime:E`) 0건, `#6038FF` 테마, 티켓 UI 노치·점선 정렬, 오토 클리커 AMOLED 스위치, 토라박스 LargeTitle 스캐폴드가 시각적으로 확인된다.
- 버전/커밋/태그/릴리즈 변경 없이 3개 앱 범용 APK 경로와 검증 결과를 보고한다.
