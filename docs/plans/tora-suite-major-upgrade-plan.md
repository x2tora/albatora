# Tora Suite Major Upgrade — 실행 계획 체크리스트 (Execution Plan)

- **의도 문서**: [tora-suite-major-upgrade.md](../intent/tora-suite-major-upgrade.md)
- **기술 명세서**: [tora-suite-major-upgrade-spec.md](../specs/tora-suite-major-upgrade-spec.md)

## 단계별 체크리스트

### Step 0 — 문서 저장 & 기준선 체크포인트 커밋
- [x] 의도/스펙/계획 문서 3종 작성
- [x] `project_8`, `project_9`, `project_11` Checkpoint 0 로컬 커밋 (`chore: baseline ...`)

### Phase 1 — P0/P1 치명 결함 & 데이터 무결성 복구
- [x] 알바토라(`project_8`): `scheduleStartDate`, 달력 예정근무, FGS 크래시, SQLite 안전 복구/사전 스냅샷, 퇴직금 `12개월`, 2026 4대보험(`0.0972`), 휴게 이중차감/야간수당 드리프트, 자정 날짜 갱신, 권한 갱신
- [x] 오토 클리커(`project_9`): `PresetsScreen` `applyPreset`, 전 단계 비활성 ANR, 드래그 `ACTION_UP` 비동기 저장, 감지 시 오버레이 숨김, 타이밍 단위 보존, `COLOR_MATCH`/`DELAY_RANDOM`, `ScreenDetector` 워커 복사/비트맵 회수/`LruCache`/1.0x 우선/백오프, 배터리 캐싱, 회전/컷아웃/모달/stopReason/볼륨키/DPI/고아 템플릿
- [x] 토라박스(`project_11`): `inferPhaseFromText`, SQLite/`transact`/편집 race/시크릿 보존, UNI-PASS, WebView 메인스레드 해제/`Semaphore`, 어댑터/HTTP 백오프, 알림 `exported="true"`/`MessagingStyle`/`InboxStyle`/`050X` 필터, 삭제 이중 pop/2027년/Top발송인/권한 런처/야간조용/검색취소/CSV 인젝션/shortcuts
- [x] 검증: 3개 저장소 순차 `testDebugUnitTest` 통과 → Checkpoint 1 로컬 커밋

### Phase 2 — 공용 Iris 슈퍼셋 · 리팩터링 · WAL SQLite · 가변 폰트 · 위생
- [x] `iris-*` 8개 모듈 LF 정규화 & API 슈퍼셋 통합 + `composeBom 2026.09.00` + `scripts/verify-iris-sync.ps1`
- [x] 알바토라 4종 파일 분리 (`Home`, `Payroll`, `StateHolder`, `Calendar`)
- [x] 오토 클리커 분리 (`OverlayViews` 8모듈, `ClickExecutionEngine`/`ScenarioRunner`, `PresetActionController`)
- [x] 토라박스 5종 파일 분리 (`MoreSettings`, `ShipmentDetail`, `MainScaffold`, `Home`, `ViewModel`)
- [x] 비동기 시작 + 싱글톤 WAL 증분 SQLite + `WantedSansVariable.ttf` 교체 + R8 Log 제거/raw `.sp`/TalkBack/48dp 접근성
- [x] 검증: `verify-iris-sync.ps1` + 순차 `testDebugUnitTest` 통과 → Checkpoint 2 로컬 커밋

### Phase 3 — 공통 플랫폼 · 다국어 · SAF 자동 백업 · 태블릿 2열
- [x] `locales_config.xml`, `values/strings.xml`, `values-en/strings.xml`, 인앱 언어 선택기(Per-App Language)
- [x] SAF 폴더 자동 백업(10초 디바운스 + 일 1회 WorkManager, 5롤링 + `latest.json`, 덮어쓰기/병합 + diff 미리보기 + 사전 스냅샷)
- [x] 하이브리드 태블릿 2열 (`wideDualLayoutEnabled` ≥ 600dp: 2열 그리드 + Master-Detail)
- [x] `enableOnBackInvokedCallback`, `shortcuts.xml`, Quick Settings `TileService` 3종
- [x] 검증: 순차 `testDebugUnitTest` 통과 → Checkpoint 3 로컬 커밋

### Phase 4 — 앱별 핵심 신기능 & UX 확장
- [x] 알바토라: 캘린더 `HorizontalPager`, 고정 알바 요일별/고정휴게 편집, `WorkDetail`/`Records`, `WidgetStudio`, 리마인더/라이브 알림, 숨은 기능 개방, `ExportManager` 마감
- [x] 오토 클리커: 고급 시나리오 UI, 오버레이 확장 & 터치 녹화 궤적, `RunHistory` 캘린더/6개월 차트 필터, 홈 위젯 2종, 3단계 온보딩, `TouchTest`/`Guide` 고도화
- [x] 토라박스: 상세 택배사/송장 편집, `BarcodeScanner` 고도화, Glance 위젯 강제 테마/AMOLED/오류 표시/Intent 충돌 방지, 라이브/완료 알림 중복 제거, PCCC 검증/대기 알림/Toast 여백/`README.md`
- [x] 검증: 순차 `testDebugUnitTest` 통과 → Checkpoint 4 로컬 커밋

### Phase 5 — 풀 테스트 게이트 · Baseline Profile · APK 빌드 · Google Drive 전달
- [x] 도메인/SQLite/엔진/어댑터/SAF 병합 단위 테스트 확충
- [x] Roborazzi JVM 스크린샷 골든 (`recordRoborazziDebug` → `verifyRoborazziDebug`)
- [x] Compose UI 계측 테스트 (`connectedDebugAndroidTest`)
- [x] Baseline Profile (`androidx.profileinstaller` + `baseline-prof.txt`) 패키징 확인
- [x] 순차 `testDebugUnitTest verifyRoborazziDebug assembleRelease` + `apksigner` V2 검증 + 에뮬레이터 QA(0 `AndroidRuntime:E`)
- [x] Checkpoint 5 로컬 커밋 (버전 상향·push·tag·GitHub Release는 보류)
- [ ] Google Drive `orca-test` 폴더에 `AlbaTora-v5.0.0.apk`, `AutoClicker-v6.0.0.apk`, `ToraBox-v6.0.0.apk` 저장 및 링크 전달
