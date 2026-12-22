<div align="center">
  <h1>알바토라 (AlbaTora) v3.0.0</h1>
  <p>ToraDS 2.0 독자 디자인 시스템 기반 실시간 급여 트래킹 · 정산 · 월별 리포트 안드로이드 앱</p>

  <p>
    <a href="https://github.com/x2tora/albatora/releases/latest">
      <img src="https://img.shields.io/badge/Download_for_Android-Latest_Release-2563EB?style=for-the-badge&logo=android&logoColor=white" alt="최신 버전 다운로드" />
    </a>
  </p>
</div>

---

## 주요 특징 (v3.0.0 · ToraDS 2.0)

| 영역 | 설명 |
| --- | --- |
| **ToraDS 2.0 독자 디자인 시스템** | 외부 UI 키트 및 리퀴드 글래스를 완전히 제거하고 순수 Jetpack Compose Foundation으로 구축한 고대비 3모드 테마(라이트 / 다크 / AMOLED 순수 블랙) |
| **인박스 퍼스트 홈 & 고정 3슬롯 하단바** | `[근무] / [+ 빠른 등록] / [리포트]` 고정 하단바, 3칸 KPI 스트립, 오늘/긴급 브리핑 카드, 문자 붙여넣기 자동 파싱 시트, 스와이프/다중 선택 플로팅 액션바 |
| **보딩패스형 상세 화면 & QR/PNG 공유** | 티켓형 히어로 카드, 탭 툴팁 지원 5단계 진행 트랙, 이상 감지 원터치 해결 배너, 2열 스캔 타임라인, ZXing QR 및 PNG 카드 공유 |
| **기록 · 월별 리포트 2모드** | 날짜별 그룹 기록 보관함 + UTF-8 BOM CSV(엑셀) 내보내기, 인라인 드릴다운 캘린더, 최근 6개월 월별 막대 차트 및 목표/기준선 트래커 |
| **ACID SQLite & 자동 스냅샷** | WAL 모드 SQLite 로컬 DB 전환, 기존 JSON 백업 무손실 자동 마이그레이션, 최근 7개 시점 자동 로컬 스냅샷 복원 및 SAF 자동 백업 |
| **Android 16 Live Updates & 위젯** | 상태바 칩 실시간 수익 표시, `ProgressStyle` 진행률 바, 출퇴근/월급날 스마트 알림, OneUI 스타일 홈 위젯 4종 |

## 빌드 및 테스트

JDK 21 및 Android SDK(`compileSdk 37` / `targetSdk 36` / `minSdk 24`) 환경에서 빌드할 수 있습니다.

```bash
./gradlew testDebugUnitTest   # 단위 테스트 실행
./gradlew assembleDebug       # 디버그 APK 빌드
./gradlew assembleRelease     # R8 프로덕션 멀티 ABI APK 빌드
```

## 오픈소스 라이선스 및 저작권 표기

- **Solar Icons (`Bold Duotone`)** — Creative Commons Attribution 4.0 International (**CC BY 4.0**)
  - 앱 내 2레이어 듀오톤(Primary + Secondary 투명도 `0.42~0.45`) 아이콘 시스템의 디자인 기반으로 사용되었습니다.
- **Wanted Sans** — SIL Open Font License 1.1 (**SIL OFL 1.1**)
  - Copyright (c) Wanted Lab (`wanteddev/wanted-sans`). 앱 내 4굵기(Regular / Medium / SemiBold / Bold)가 번들링되어 있습니다.
- **ZXing Core** — Apache License 2.0
- **Jetpack Compose** — Apache License 2.0

## 안내

AlbaTora는 독립적인 오픈소스 유틸리티이며, 별도의 세무·노무 법률 자문을 대체하지 않습니다.
