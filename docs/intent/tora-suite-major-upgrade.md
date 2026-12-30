# Tora Suite Major Upgrade (`v5.0.0 / v6.0.0 / v6.0.0`) — 의도 문서 (Statement of Intent)

- **작성일**: 2026-12-31
- **대상 앱**
  - **알바토라 (`E:/Projects/project_8`)**: `com.albatora.app` (`x2tora/albatora`, 기준 `v4.5.0` → 목표 `v5.0.0`)
  - **오토 클리커 (`E:/Projects/project_9`)**: `com.xitora.autoclicker` (`x2tora/autoclicker`, 기준 `v5.5.0` → 목표 `v6.0.0`)
  - **토라박스 (`E:/Projects/project_11`)**: `com.x2tora.torabox` (`x2tora/tora-box`, 기준 `v5.3.0` → 목표 `v6.0.0`)

## 1. 확정 의도 요약
- **목표 (Outcome)**: 알바토라·오토 클리커·토라박스 3개 앱을 **P0/P1 결함 제로화, 공용 Iris·플랫폼·다국어·SAF 자동 백업 정렬, 앱별 킬러 기능 확장, 전면 아키텍처 리팩터링 및 풀 테스트 게이트**까지 통합 완성해 메이저 릴리즈 준비 상태로 끌어올린다.
- **사용자 (User)**: 3개 앱을 일상적으로 사용하는 Android 사용자(스마트폰 + 600dp+ 태블릿/폴더블, 한국어/영어 환경, 로컬 완결형 우선).
- **시점/배경 (Why now)**: `#6038FF` 브랜드 테마·티켓 UI·마크다운 업데이트 팝업 마감 직후 실시한 3개 코드베이스 심층 감사에서 P0 데이터 소멸/ANR/상태 오분류 결함과 앱 간 플랫폼·테스트 격차가 다수 확인되어, 현재 변경분 위에 통합 메이저 업그레이드로 한 번에 정리한다.
- **성공 기준 (Success)**:
  1. 3개 앱 모두 ① 도메인/SQLite/엔진/어댑터 단위 테스트, ② Roborazzi JVM 스크린샷 골든(홈·티켓·마크다운·라이트/다크/AMOLED), ③ 핵심 CRUD/실행 플로우 Compose UI(`androidTest`), ④ Baseline Profile + R8 릴리즈(Log 제거·raw `.sp`/접근성 정리) + V2 서명을 모두 통과한다.
  2. 전 Phase를 중단 없이 로컬 체크포인트 커밋으로 완료한 뒤 **서명된 범용 APK 3종**을 로컬 및 Google Drive `orca-test/` 폴더(`AlbaTora-v5.0.0.apk`, `AutoClicker-v6.0.0.apk`, `ToraBox-v6.0.0.apk`)에 제공해 실기기 검증을 통과한 뒤 메이저 릴리즈를 발행한다.
- **핵심 제약 (Constraints)**:
  - 기존 DB/사용자 데이터 하위 호환 유지
  - 매 실행 자동 GitHub 업데이트 검사 + `"나중에"` 단일 버튼 정책 유지
  - 앱 고유 런처 아이콘 및 시맨틱 상태 색상(그린/앰버/레드) 보존
  - 오프라인·비Play 기기 호환을 위해 토라박스 ML Kit 바코드 모델 번들 유지
  - **릴리즈 보류 게이트**: 실기기 테스트 확인 전까지 `versionCode`/`versionName` 상향, `git push`, `git tag`, GitHub Release 발행 금지
- **명시적 제외 범위 (Out of Scope)**:
  - 3종 생체잠금/프라이버시 모드 추가, 토라박스 `FLAG_SECURE`/`doorLockHint` Vault 암호화, `allowBackup` XML 추출 규칙, 릴리즈 키스토어 비밀번호 분리
  - 오토 클리커: 안티봇 지터/주기적 휴식 UI, 앱별 프리셋 자동 전환 UI, API 26~29 `MediaProjection` 폴백, `MacroDetail` 저장 프리셋 타겟·단계 직접 편집, QR 스캐너/Base64 템플릿 백업
  - 알바토라: `TaxMode.CUSTOM`/`wageHistory`/`settlementMode` UI 개방, `QuickRegister`/`ShiftTextParser` 개편, `OdometerText` 우→좌 키잉/1분 타임피커/온보딩 최저임금 0원 검증
  - Android 앱 내 Google Drive OAuth API 직접 연동 (SAF 폴더 자동 동기화로 대체; `gdrive` CLI는 최종 테스트 APK 전달용)

## 2. 7라운드(28문항) 핵심 의사결정 기록
| 라운드 | 결정 요약 |
|---|---|
| R1 (전략) | 4개 축 모두 심층 접근 · 3개 앱 균등 투자 · 신기능 적극 도입 · 전면 아키텍처 리팩터링 허용 |
| R2 (공통 기반) | 3개 저장소 `iris-*` API 슈퍼셋 통합 + 동기화 스크립트 · 위젯/퀵타일/태블릿 2열/App Shortcuts/Predictive Back/i18n(`strings.xml`+영어) · 로컬 자동 백업 + SAF 폴더 자동 동기화 · 풀 테스트/품질 게이트(androidTest·R8/Log/sp/a11y·Baseline Profile·Roborazzi) |
| R3 (오토클리커) | P0/P1 전수 수정 + 엔진/시나리오 분리 + 고급 시나리오 UI 완전 연결 · `OverlayViews` 8모듈 분리 + AMOLED/스냅/퀵전환/백키/터치녹화 개선 · `RunHistory` 캘린더/6개월 차트 복원 + 위젯/퀵타일/온보딩 + `TouchTest`/`Guide` 고도화 · 백그라운드 캡처/비트맵 회수/`LruCache`/1.0x 우선/배터리 캐시/API 11~13 1000ms 백오프 |
| R4 (알바토라) | P0/P1 전수 수정 + 2026 4대보험(`~9.72%`)·주휴수당·퇴직금·실시간 야간수당 보정 + SQLite 안전 복구 · 요일별 시간/고정휴게 편집 + `WorkDetail` 메모/전체 태그/가변 타임라인 + `Records` Pin 정렬/일괄 액션 + 위젯 스튜디오 완성 + 리마인더/라이브 알림 완성 + 숨은 기능 개방 + 캘린더 `HorizontalPager` 월 스와이프 + SAF 자동 백업 연동 + 명세서/CSV 마감 + 비동기 Flow/WAL/백그라운드 폴링 중단/4종 파일 분리 |
| R5 (토라박스) | `inferPhaseFromText`/UNI-PASS/WebView 누수·Semaphore/어댑터·HTTP 백오프 전수 수정 · SQLite 덮어쓰기 차단/`transact`/알림 `MessagingStyle`/`InboxStyle`/`050X` 필터 + 상세 택배사·송장 수정 + 스캐너 고도화 + Glance 위젯 강제테마/AMOLED/중복알림 제거 · 비동기 로드/WAL 증분/스냅샷 메타캐시/WorkManager 제한/5종 파일 분리/WantedSans 경량화 · 현재 변경분 포함 통합 메이저 릴리즈 |
| R6 (정책) | Phase별 로컬 체크포인트 커밋 후 최종 범용 APK 3종 일괄 제공 · 시스템 언어 추종 + 인앱 언어 선택기(Per-App Language) · 3개 앱 공통 WantedSans 가변폰트 경량화(ML Kit 번들 유지) · SAF 10초 디바운스 + 일 1회 동기화(5개 롤링 + `latest.json`, 덮어쓰기/병합 + diff 미리보기 + 사전 스냅샷) |
| R7 (디테일) | 퀵타일(알바: 출근/휴게 토글 · 오토클리커: 오버레이 토글 · 토라박스: 활성 배송 새로고침) · 태블릿 하이브리드 2열(홈/대시보드/설정 2열 그리드 + 목록/상세 Master-Detail) · 알바 캘린더 `HorizontalPager` + 오토클리커 6개월 막대 탭 필터 연동 · 풀 게이트(단위 + Roborazzi + androidTest + Baseline Profile/R8/V2) |
