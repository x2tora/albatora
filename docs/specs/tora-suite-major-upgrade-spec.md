# Tora Suite Major Upgrade — 기술 명세서 (Technical Specification)

- **연결 의도 문서**: [tora-suite-major-upgrade.md](../intent/tora-suite-major-upgrade.md)
- **연결 실행 계획**: [tora-suite-major-upgrade-plan.md](../plans/tora-suite-major-upgrade-plan.md)

---

## 1. Phase 1 — P0/P1 결함 수정 계약

### 1.1 알바토라 (`project_8`)
- `Job.scheduleStartDate`: 신규 정규 알바 생성 시 기본값 `LocalDate.now().toString()` 저장, 편집 시 기존 값 보존 및 시작일 선택 UI 제공. 레거시 공란 값은 해당 알바의 최초 근무 기록일 또는 안정적 과거 기준으로 추론.
- `CalendarScreen` 가상 근무: `item.record == null` 대신 `item.isVirtualSchedule`로 판별. ID는 `cal_${job.id}_${dateStr}_${slot.startMinute}` 형식으로 동일일 다중 슬롯 충돌 방지. `MainScaffoldScreen.resolveRecordItem`에서 `cal_`/`virtual_` 모두 정상 조회.
- `LiveTrackerForegroundService`: 활성 근무 없음/지속 알림 비활성 상태에서는 `startForegroundService` 호출 금지(`stopService` 호출). `onStartCommand` 진입 시 항상 `startForeground`를 먼저 호출하거나 안전하게 종료.
- SQLite 무결성: `loadState()` 예외 시 빈 상태 덮어쓰기 절대 금지. 손상 행 격리 처리. `importBackupJson`, `restoreLocalSnapshot`, `deleteJob`, `deleteRecordsBatch` 실행 전 사전 안전 스냅샷 저장.
- 급여/2026 세율 정확도:
  - 퇴직금 계산기: `workedDays = round(monthsWorked * 365.0 / 12.0)` (`12개월 → 365일`). `severanceResult.second` 상세 출력.
  - `TaxMode.INSURANCE_4`: 2026년 법정 요율 `0.0972` (국민연금 4.75% + 건강 3.595% + 장기요양 0.472% + 고용 0.9%). 제헌절(7/17) 공휴일 판정은 `year >= 2026` 한정.
  - `clockOutShift`: 일시정지 중 퇴근 시 `effectiveEndMs` 클램프 구간과 `breakMinutes` 이중 차감 제거, `extraDeduction`/슬롯 휴게/`isManualPaused` 보존, 1분 조기 퇴근 자동 `EARLY_LEAVE` 오판 방지.
  - `calculateWeeklyHolidaySummaries`: 고정 휴게 반영, `OVERTIME` 15시간 산정 제외, 사업장별 월경계 주간 합산, 일용직 주휴수당 과세 보정.
  - `evaluateSingleLiveShift`: 누적 일시정지를 시작 시각에 앞당겨 빼지 않고 실제 근무 구간 단위로 야간(22:00~06:00)·고정 휴게 판정.

### 1.2 오토 클리커 (`project_9`)
- `PresetsScreen` 실행: `startOverlay(mode, presetId)` 내부에서 `applyPreset(preset)` 선행.
- 시나리오 전체 비활성 ANR 방지: `steps.none { it.enabled }` 즉시 안전 종료 + 루프당 `yield()`.
- 오버레이 드래그 저장: `ACTION_MOVE`는 메모리 갱신 전용, `ACTION_UP`/`ACTION_CANCEL` 시 직렬 `Dispatchers.IO` 증분 저장.
- 감지 시 오버레이 임시 숨김: `takeScreenshot()` 직전 `setAllOverlaysTemporarilyHidden(true)` + 프레임 대기 후 `finally`에서 즉시 복원.
- 타이밍 단위 보존 및 `COLOR_MATCH`/`DELAY_RANDOM`: `buildValueWithUnitSelector`에 `ms`/`초`/`분`/`시간` 전환 적용, 비정상 입력 폴백 시 단위 유지. `resolvePresetIssue`에 `targetColorHex == null` 점검 추가.
- `ScreenDetector` 최적화: `Dispatchers.Default`에서 하드웨어 비트맵 복사, 취소/타임아웃 시 `recycle()` 보장, `LruCache` 템플릿 캐시, `1.0f` 배율 우선 탐색, 소형 템플릿 코어 패치 보존, API 30~33 `>= 1050ms` 적응형 백오프, `ACTION_BATTERY_CHANGED` 캐싱.
- Android 14~16: `onConfigurationChanged` 재클램프 및 다크/AMOLED 리프레시, 모달 `SHORT_EDGES` 적용, `addView` `runCatching`, 조기 닫힘 시 `postDelayed` 취소, `stopReason = "반복 규칙 완료"`, 제스처 반환값 검증 후 클릭 카운트, 볼륨키 `ACTION_DOWN`/`UP` 처리, 실제 `density` 기반 스와이프 판정, 고아 템플릿 PNG 정리.

### 1.3 토라박스 (`project_11`)
- `KoreanCarrierCatalog.inferPhaseFromText`: `EXCEPTION`(`수취거부`, `반송`, `부재`, `파손`, `분실`, `지연`, `보류`) 및 비배송 완료(`집하완료`, `픽업완료`, `접수완료`, `입고완료`, `통관완료`, `반송완료`, `간선상차`, `간선하차`)를 `DELIVERED`보다 먼저 매칭.
- SQLite/동시성/시크릿: 읽기 오류 시 빈 상태 반환 차단, 긴급 JSON 최신본 복구, `updateAndSave` → `repo.transact()`, `refreshShipment`는 최신 레코드 위에 추적 필드만 병합, `importBackupJson` 시 기존 Keystore 시크릿 보존 및 `ShipmentSyncScheduler.syncSchedule()` 재동기화.
- `UniPassCustomsClient`: `&prnm=$personalCustomsCode` 오전송 제거, `blYy` 연도 경계(`year - 1`) 폴백, IO 오류 전파.
- `HiddenWebViewScraper`: `invokeOnCancellation`에서 `Dispatchers.Main.immediate`로 안전 `stopLoading`/`destroy`, 리다이렉트 `pollDom` 중복 방지, `Semaphore(3)` 추적 제한 + `Semaphore(1)` WebView(백그라운드 WorkManager에서 WebView 스킵).
- 어댑터/HTTP: 블로킹 `Thread.sleep` → `delay()` + 429/502/503/504 지수 백오프(GET 한정), `Set-Cookie` 보존, `LotteAdapter`/`CjLogisticsAdapter`/`ConvenienceStoreAdapter`/`ChunilAdapter`/`HomepickAdapter`/`YongmaAdapter`/`CwayAdapter` 개별 수정.
- 알림 자동감지/`WaybillDetector`: `ToraBoxNotificationListenerService` `android:exported="true"`, `MessagingStyle`(`EXTRA_MESSAGES`)·`InboxStyle`(`EXTRA_TEXT_LINES`) 파싱, 설정/허용앱 선검사, `050X` 안심번호/타임스탬프/지역번호 제외, `"대신"`/`"알리"`/`"b2c"` 오탐 방지.
- UI/CSV/Shortcuts: 삭제 시 이중 뒤로가기 방지, 연도 프리픽스 정규식 `^\d{4}\.`, 사진 URI는 `SecurityException` 시에만 삭제, 리포트 Top발송인 클릭 및 연도 포함 그룹키, 라이브 알림 권한 런처 분리, 야간 조용시간 `"다음날"` 판정, `ON_RESUME` 권한 갱신, 홈 검색 취소 접기, 패키지 동적 `shortcuts.xml`, CSV 수식 인젝션 방어.

---

## 2. Phase 2 — 공용 Iris 슈퍼셋·리팩터링·WAL SQLite·가변 폰트

### 2.1 `iris-*` 8모듈 슈퍼셋 통합 및 동기화 검증
- 3개 저장소의 `iris-core`, `iris-effects`, `iris-navigation`, `iris-buttons`, `iris-inputs`, `iris-content`, `iris-popups`, `iris-ui` 파일을 LF 정규화 및 하위 호환 API 슈퍼셋으로 통일.
- `project_9` `composeBom`을 `2026.06.01` → `2026.09.00`으로 상향 정렬.
- `MarkdownText.kt`: `LinkAnnotation.Url` 클릭 지원 및 GFM 테이블 가로 스크롤 지원 추가.
- `E:/Projects/project_8/scripts/verify-iris-sync.ps1`로 3개 저장소 `iris-*/*.kt` 정규화 해시 100% 일치 검증.

### 2.2 대형 파일 모듈 분리 맵
| 앱 | 대상 파일 | 분리 결과 |
|---|---|---|
| 알바토라 (`project_8`) | `HomeScreen.kt` (1,429L) | `HomeScreen.kt`, `HomeDashboardCards.kt`, `HomeSheets.kt` |
| 알바토라 (`project_8`) | `PayrollCalculator.kt` (1,317L) | `PayrollCalculator.kt`, `WeeklyHolidayCalculator.kt`, `LiveShiftEvaluator.kt` |
| 알바토라 (`project_8`) | `AlbaToraStateHolder.kt` (983L) | `AlbaToraStateHolder.kt`, `AlbaBackupCoordinator.kt`, `LiveShiftController.kt` |
| 알바토라 (`project_8`) | `CalendarScreen.kt` (839L) | `CalendarScreen.kt`, `CalendarGridComponents.kt` |
| 오토 클리커 (`project_9`) | `OverlayViews.kt` (1,885L) | `OverlayPalette.kt`, `TargetReticleView.kt`, `FloatingControlPanelView.kt`, `TimingEditorOverlay.kt`, `ScenarioStepEditorOverlay.kt`, `DetectionPickerOverlay.kt`, `ImageMatchTestOverlay.kt`, `TouchRecorderOverlay.kt` |
| 오토 클리커 (`project_9`) | `AutoClickAccessibilityService.kt` (822L) | `ClickExecutionEngine.kt`, `ScenarioRunner.kt` (인터페이스 주입으로 JVM 테스트 가능) |
| 오토 클리커 (`project_9`) | `Home`/`Presets`/`MacroDetail` | 공용 `PresetActionController.kt` 추출 |
| 토라박스 (`project_11`) | `MoreSettingsScreen.kt` (1,418L) | `MoreSettingsScreen.kt`, `SettingsSections.kt`, `SettingsDialogs.kt` |
| 토라박스 (`project_11`) | `ShipmentDetailScreen.kt` (1,329L) | `ShipmentDetailScreen.kt`, `ShipmentTicketCard.kt`, `ShipmentTimelineSection.kt`, `ShipmentDetailDialogs.kt` |
| 토라박스 (`project_11`) | `MainScaffoldScreen.kt` (1,238L) | `MainScaffoldScreen.kt`, `QuickAddBottomSheet.kt`, `SelectionToolbar.kt` |
| 토라박스 (`project_11`) | `HomeScreen.kt` (1,047L) | `HomeScreen.kt`, `HomeBriefingAndFilters.kt` |
| 토라박스 (`project_11`) | `ToraBoxViewModel.kt` (941L) | `ToraBoxViewModel.kt`, `ToraUpdaterCoordinator.kt`, `ToraBackupCoordinator.kt` |

### 2.3 WAL 증분 SQLite · 비동기 시작 · 가변 폰트 · 위생
- 3개 앱 모두 비동기 초기 로드(`Dispatchers.IO`), 싱글톤 `SQLiteOpenHelper` + `enableWriteAheadLogging()`, `prettyPrint = false`, 증분 업서트 적용.
- 폰트 경량화: 정적 TTF 4종(약 9.5MB) → 공식 SIL OFL `WantedSansVariable.ttf` 단일 파일(`FontVariation.weight(400/500/600/700)` API 26+ 네이티브) 교체, `ShipmentShareRenderer`/`NumberPicker` 포함.
- 릴리즈 위생: ProGuard/R8 `Log.d/v/i` 제거 규칙 추가, `project_11` 미사용 `miuix` 규칙 삭제, raw `.sp` 및 TalkBack/48dp 접근성 전수 정리.

---

## 3. Phase 3 — 공통 플랫폼·i18n·SAF 자동 백업·태블릿 2열

- **다국어(i18n)**: `res/xml/locales_config.xml`(`ko`, `en`), `res/values/strings.xml` + `res/values-en/strings.xml`, 인앱 언어 선택기(시스템/한국어/English, API 33+ `LocaleManager` / API 26~32 컨텍스트 폴백).
- **SAF 폴더 자동 백업**: 변경 후 10초 디바운스 + 일 1회 `WorkManager` 안전 백업, 최근 5개 롤링 + `latest.json`. 복원 시 추가/변경/동일 diff 건수 미리보기 + `[덮어쓰기 / 병합]` 선택 + 복원 직전 로컬 안전 스냅샷 자동 생성.
- **하이브리드 태블릿 2열 (`wideDualLayoutEnabled`, `maxWidth >= 600.dp`)**:
  - 홈/대시보드/설정 → 2열 카드 그리드
  - 기록(알바)/프리셋(오토클리커)/배송(토라박스) → 좌측 목록(42%) + 우측 실시간 상세(58%) Master-Detail 분할
- **OS 통합**:
  - `android:enableOnBackInvokedCallback="true"` + 예측형 뒤로가기 점검
  - 패키지 안전 `res/xml/shortcuts.xml` 3종 공통 구성
  - Quick Settings `TileService`: 알바토라(기본 알바 출근/휴게 토글), 오토 클리커(오버레이 표시/숨김 토글), 토라박스(활성 배송 즉시 전체 새로고침)

---

## 4. Phase 4 — 앱별 핵심 신기능 & UX

- **알바토라**: 캘린더 `HorizontalPager` 실시간 월 스와이프, 고정 알바 요일별 시간·고정휴게 편집, `WorkDetail` 메모/전체 태그/가변 타임라인, `Records` Pin 정렬/일괄 액션, `WidgetStudioScreen` `defaultQuickJobId`/커스텀 색상/미리보기, 리마인더(사전 알림 분·`MY_PACKAGE_REPLACED`/`TIME_SET`/`TIMEZONE_CHANGED`·라이브 칩 7자·크로노미터), 숨은 기능(`restoreScheduledShift`, `annualFreelanceGrossWon`, `Job.isArchived`), `ExportManager` `#6038FF`/주휴수당/추가공제/OOM/CSV/캐시정리/`ClipData`.
- **오토 클리커**: 고급 시나리오 UI(`COLOR_MATCH` 스포이드·허용오차, `DELAY_RANDOM` min/max, 다중 이미지 OR/AND, 조건 반전, 유사도 슬라이더, 타임아웃, 분기 점프, 단계 제목, 갤러리 템플릿 가져오기), 오버레이(AMOLED, 가장자리 스냅, 퀵 프리셋 전환, 백키 닫기, `"무한"`, 터치 녹화 실시간 드래그 궤적/DPI 스와이프), `RunHistory`(월간 캘린더 + 6개월 차트 막대 탭 필터 연동, 검색/모드 필터, 날짜 그룹, 전체 삭제/실행취소, 500건 캡 해소), 1탭 실행/상태 홈 위젯 2종, 3단계 `OnboardingScreen`, `TouchTestScreen`(절대좌표·CPS/지터·산점도 히트맵), `GuideScreen`(배터리 최적화 버튼·OEM 가이드).
- **토라박스**: 상세 화면 택배사·송장 즉시 수정/재조회, `directQuery = true` 라벨 수정, 홈 `"+N건 더보기"`/단건 새로고침, `BarcodeScannerScreen`(CameraX `unbindAll`·포맷 필터·플래시 조건 노출·탭 포커스·핀치 줌·갤러리 바코드 스캔·오류 배너·앱 설정 열기), Glance 위젯(강제 라이트/다크/AMOLED·Intent 충돌 방지·`EXCEPTION` 오류 표시·최종 동기화 시각·즉시 갱신), 라이브 알림 권한 회수 시 정리·배송완료 중복 알림 제거·PendingIntent 요청 코드 분리, PCCC `^P\d{12}$` 검증, 대기 알림, `IrisToastHost` 적응형 하단 여백, `README.md` 갱신.

---

## 5. Phase 5 — 풀 테스트 게이트 · Baseline Profile · Google Drive 전달

1. **도메인/SQLite/엔진/어댑터 단위 테스트 전면 확충**
2. **Roborazzi JVM 스크린샷 골든** (`Home` 라이트/다크/AMOLED, `Detail` 티켓, `AppUpdateDialog` 마크다운)
3. **Compose UI 계측 테스트 (`app/src/androidTest`)** 핵심 CRUD/실행/내비게이션 플로우
4. **Baseline Profile (`androidx.profileinstaller` + `baseline-prof.txt`)** 릴리즈 APK 패키징(`assets/dexopt/baseline.prof`) 검증
5. **순차 릴리즈 빌드 + `apksigner` V2 검증 + 에뮬레이터 QA** (`-gpu host`, 0 `AndroidRuntime:E`)
6. **Google Drive 전달**: `orca-test/` 폴더에 `AlbaTora-v5.0.0.apk`, `AutoClicker-v6.0.0.apk`, `ToraBox-v6.0.0.apk` 저장 (실제 `versionCode`/`versionName` 상향·태그·GitHub Release는 실기기 확인 후 수행)
