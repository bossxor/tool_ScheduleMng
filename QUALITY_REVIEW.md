# tool_ScheduleMng | 달력을 넘긴 뒤 추가되는 날짜를 분명히

기준: `main@97d1138503ded5db17fcf53aa27f5991226bf378`. **가장 먼저 고칠 것: 표시 중인 달과 새 할 일의 날짜가 엇갈리지 않게 한다.**

| 확인한 범위 | 결과 |
|---|---|
| Android 앱 main 소스의 XML 파싱 | 73개 통과. 레이아웃 렌더링·알림 전달을 증명하는 결과는 아님 |
| 달력에서 다음 달 → 날짜를 따로 누르지 않고 추가 | 코드 경로상 불일치. 화살표는 month만 바꾸며 아래 목록·추가는 이전 selected를 사용 |
| 기본 CI / 기기 검증 정의 | 단위 테스트·디버그 빌드 및 별도 API 33 에뮬레이터 작업 있음. 이번 검사에서 CI 성공 여부는 확인하지 않음 |
| 앱 설치, 알림·복원, 회전·TalkBack | 미검증. Android SDK·adb·에뮬레이터 없는 환경. 기존 검증 기록을 이번 실행으로 집계하지 않음 |

1. **P1 · 잘못된 날짜 입력 방지.** [달력 상태와 월 이동](https://github.com/bossxor/tool_ScheduleMng/blob/97d1138503ded5db17fcf53aa27f5991226bf378/app/src/main/java/com/bossxor/harugyeol/ui/TasksScreen.kt#L239-L260), [하단 목록·추가 버튼](https://github.com/bossxor/tool_ScheduleMng/blob/97d1138503ded5db17fcf53aa27f5991226bf378/app/src/main/java/com/bossxor/harugyeol/ui/TasksScreen.kt#L297-L322). 월 이동 시 선택 날짜를 그 달로 맞추거나 날짜를 고를 때까지 추가를 비활성화한다. 완료 기준: 1월 31일 → 2월 → 추가에서 1월 31일을 묵시적으로 전달하지 않음. 윤년과 뒤로 이동도 확인.
2. **P2 · 날짜별 일정 수를 스크린리더에 전달.** 같은 파일 277–289행은 날짜 버튼에 클릭 동작 이름을 설정하고 건수를 점 문자로 그린다. 날짜·선택 여부·건수를 하나의 의미 단위로 제공한다. 완료 기준: 0·1·4건 날짜에서 TalkBack이 점 기호 대신 실제 건수와 선택 상태를 읽음.
3. **P2 · 최신 대상 OS도 회귀검사.** 앱은 API 37을 대상으로 하지만 [기기 워크플로](https://github.com/bossxor/tool_ScheduleMng/blob/97d1138503ded5db17fcf53aa27f5991226bf378/.github/workflows/native-verification.yml)는 API 33으로 고정되어 있다. 지원 최저 버전 검사는 유지하고 대상 버전에서 알림 권한 거부·허용, 날짜 변경 후 예약 복원을 격리 에뮬레이터로 추가한다.
