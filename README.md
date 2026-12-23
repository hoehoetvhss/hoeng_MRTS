# hoeng_MRTS

[![Build and Upload Artifacts](https://github.com/hoehoetvhss/MRTS/actions/workflows/build.yml/badge.svg)](https://github.com/hoehoetvhss/MRTS/actions/workflows/build.yml)

위도와 경도를 기반으로 현실의 일출, 일몰, 태양 시간 및 달 위상을 마인크래프트 월드에 실시간으로 동기화하는 플러그인/모드입니다.

## 지원 환경

| 항목 | 버전 |
| :--- | :--- |
| Minecraft | `26.4` |
| Java | `25` |
| Bukkit / Spigot / Paper | `26.4-R0.1-SNAPSHOT` |
| Fabric Loader | `0.20.1` 이상 |
| Fabric API | `0.169.3+26.4` |

## 주요 기능

- 위도·경도·고도 기반 실시간 일출, 남중, 일몰 및 태양 시간 계산 (`commons-suncalc`)
- 극지 상태(백야/극야) 처리
- 달 위상 실시간 동기화 옵션 (`sync-moon-phase`)
- 수면으로 인한 시간 스킵 방지 옵션 (`prevent-sleep-skip`)
- 월드별 개별 좌표 및 활성화 설정
- 위치 프리셋(서울시청, 부산, 제주, 도쿄, 뉴욕, 런던, 트롬쇠) 및 타임존 프리셋 제공
- 설정 파일 변경 감지 및 리로드
- 인게임 설정 GUI 및 명령어 지원

## 프로젝트 구조

```text
MRTS/
├── common/   # 천문 계산, 설정 모델, 시간 동기화 공통 로직 및 테스트
├── bukkit/   # Spigot/Paper 플러그인 (Shadow JAR)
└── fabric/   # Fabric 모드 (common 및 commons-suncalc 포함)
```

## 명령어 및 권한

기본 명령어: `/mrts` (별칭: `/hoengmrts`)  
기본 권한: `mrts.admin` (기본값: `op`)

| 명령어 | 설명 |
| :--- | :--- |
| `/mrts status [월드명]` | 현재 태양 시간, 일출/남중/일몰, 달 위상, 극지 상태 확인 |
| `/mrts gui [월드명]` | 인게임 설정 GUI 열기 |
| `/mrts set <위도> <경도> [월드명]` | 월드 좌표 설정 |
| `/mrts timezone <타임존>` | 표시 타임존 설정 |
| `/mrts interval <틱>` | 동기화 주기 설정 |
| `/mrts moon <on\|off>` | 달 위상 동기화 토글 |
| `/mrts sleep <on\|off>` | 수면 시간 스킵 방지 토글 |
| `/mrts reload` | 설정 파일 다시 불러오기 |
| `/mrts toggle` | 전체 동기화 활성화/비활성화 |

## 기본 설정 (`config.yml`)

```yaml
enabled: true
update-interval-ticks: 20
sync-moon-phase: true
prevent-sleep-skip: true
timezone: "Asia/Seoul"

default-location:
  latitude: 37.5663
  longitude: 126.9779
  elevation: 0.0

worlds:
  world:
    enabled: true
```

## 빌드

Java 25 환경에서 프로젝트 루트에서 실행합니다.

```bash
./gradlew build
```

빌드가 완료되면 아래 경로에 JAR 파일이 생성됩니다.

- Bukkit/Spigot/Paper: `bukkit/build/libs/hoeng_MRTS-bukkit-1.0.0.jar`
- Fabric: `fabric/build/libs/hoeng_MRTS-fabric-1.0.0.jar`

## GitHub Actions 다운로드

저장소의 **Actions** 탭에서 **Build and Upload Artifacts** 워크플로우 실행 기록을 연 뒤, **Artifacts** 항목의 `hoeng_MRTS`를 클릭하면 Bukkit 및 Fabric JAR 파일을 내려받을 수 있습니다.

## 라이선스

[MIT License](LICENSE)
