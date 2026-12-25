<div align="center">
  <h1>알바토라 (AlbaTora) v4.2.0</h1>
  <p>ColorOS 17 스타일 Iris UI Kit 기반 실시간 급여 트래킹 · 정산 · 4탭(홈/달력/기록/계산기) 안드로이드 앱</p>

  <p>
    <a href="https://github.com/x2tora/albatora/releases/latest">
      <img src="https://img.shields.io/badge/Download_for_Android-Latest_Release-0080FF?style=for-the-badge&logo=android&logoColor=white" alt="최신 버전 다운로드" />
    </a>
  </p>
</div>

---

## 주요 특징 (v4.2.0 · ColorOS 17 / Iris UI Kit + v3.1.0 UI 구조)

| 영역 | 설명 |
| --- | --- |
| **ColorOS 17 스타일 Iris UI Kit** | `Markus-Q/ColorOS-17-Jetpack-Compose` 8개 모듈을 내장하여 글래스 블러(`RenderEffect`, API 31+ / 이하 플랫 폴백), 스쿼클 카드, 터치·러버밴드 모션, 스프링 팝업/바텀시트, 햅틱, 예측 뒤로가기(`IrisPageHost`) 적용. Material3 의존성 완전 제거, **Wanted Sans** 4굵기 유지 |
| **상단바 탭별 액션 + 풀폭 글래스 4탭 필** | `IrisLargeTitleScaffold` 상단바에 탭별 `+` 빠른 메뉴(홈) · `+` 근무 추가(달력) · 통계(기록) · 설정 버튼을 두고, 하단에는 우측 원형 FAB 없는 풀폭 4탭 글래스 `IrisBottomNavPill`(`홈 / 달력 / 기록 / 계산기`)을 배치 (기록 다중 선택 시 `IrisFloatingToolbar` 전환) |
| **홈 & 실시간 포커스 타이머** | 실시간 시급 카운터, 체감 환산 항목, 즉석 스톱워치, 주휴수당 진행률 · 가장 가까운 월급날 · 미수금 요약, 월별 누적 실수령, 위시리스트 목표 및 달성 보관함 |
| **달력 & 원탭 템플릿 스탬프** | 월별 그리드(일별 컬러 도트 · 금액 요약), 단기 템플릿 원탭 스탬프, 선택일 빠른 액션(`+1h 연장`, `조퇴`, `결근`, `확정`, `입금 토글`), 대타 근무 추가 |
| **기록 · 정산 · 통계 & 계산기** | 정산 기간 명세서 / 미수금 모아보기 2모드, `명세 복사 / PNG / PDF / CSV` 내보내기, 다중 선택 일괄 처리, 6/12개월 통계 차트 및 급여/주휴/퇴직금/세금 계산기 탭 |
| **ACID SQLite & 자동 스냅샷** | WAL 모드 SQLite 로컬 DB, 기존 JSON 백업 무손실 자동 마이그레이션, 최근 7개 시점 자동 로컬 스냅샷 복원 및 SAF 자동 백업 |
| **Android 16 Live Updates & 위젯** | 상태바 칩 실시간 수익 표시, `ProgressStyle` 진행률 바, 출퇴근/월급날 스마트 알림, ColorOS 17 팔레트로 통일된 홈 위젯 4종 |

## 빌드 및 테스트

JDK 21 및 Android SDK(`compileSdk 37` / `targetSdk 36` / `minSdk 26`) 환경에서 빌드할 수 있습니다.

```bash
./gradlew testDebugUnitTest   # 단위 테스트 실행
./gradlew assembleDebug       # 디버그 APK 빌드
./gradlew assembleRelease     # R8 프로덕션 멀티 ABI APK 빌드
```

## 오픈소스 라이선스 및 저작권 표기

- **Iris UI Kit (`Markus-Q/ColorOS-17-Jetpack-Compose`)** — Apache License 2.0
  - Copyright 2026 Markus-Q (`third_party/iris-ui/LICENSE`, `third_party/iris-ui/NOTICE`).
  - 비공식 커뮤니티 UI 키트이며 OPPO 또는 OnePlus와 제휴·보증 관계가 없습니다.
- **Solar Icons (`480-Design/Solar-Icon-Set`)** — Creative Commons Attribution 4.0 International (**CC BY 4.0**)
  - Iconify `solar:*` (Linear / Bold / Bold Duotone) 공식 벡터 경로 사용.
- **Wanted Sans** — SIL Open Font License 1.1 (**SIL OFL 1.1**)
  - Copyright (c) Wanted Lab (`wanteddev/wanted-sans`). 앱 내 4굵기(Regular / Medium / SemiBold / Bold)가 번들링되어 있습니다.
- **ZXing Core** — Apache License 2.0
- **Jetpack Compose** — Apache License 2.0

## 안내

AlbaTora는 독립적인 오픈소스 유틸리티이며, 별도의 세무·노무 법률 자문을 대체하지 않습니다.
