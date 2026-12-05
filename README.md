# 수도 검침 (watersystem)

아파트 입주민이 휴대폰으로 수도 계량기 숫자를 적으면, 관리사무소가 전 세대의 제출 현황을 한 화면에서 보는 웹앱이에요.
처음 쓰는 곳은 욱일아파트(6개 동, 468세대)예요.

<img src="docs/images/login.png" alt="로그인 화면. 동 버튼(가동·나동·다동)을 누르고 호수와 비밀번호를 적는다" width="260"> <img src="docs/images/password-change.png" alt="비밀번호 변경 화면. 지금 비밀번호, 새 비밀번호, 한 번 더 칸이 있고 규칙이 칸 아래에 미리 보인다" width="260">

> 지금은 **만드는 중**이에요. 로그인과 비밀번호 변경까지 동작해요. [진행 상태](#진행-상태)를 보세요.

---

## 왜 만드나요

지금은 매달 이렇게 검침해요.

1. 입주민이 계량기를 보고 숫자를 문 밖에 적어 둬요.
2. 관리사무소 직원이 **세대마다 계단을 올라가** 그 숫자를 확인해요.
3. 안 적은 세대는 **다시 찾아가야** 해요.

468세대를 오르내리는 일은 몸에 큰 부담이에요. 이 앱이 하려는 일은 하나예요.

> **입주민이 적는 방식은 거의 그대로 두고, 직원이 올라가는 횟수만 줄인다.**

## 누가 무엇을 하나요

| 사용자 | 하는 일 |
|---|---|
| 입주민 | 휴대폰으로 이번 달 계량기 숫자(4자리)를 적어요. 기한 안에는 고칠 수 있어요. |
| 경비원 | 누가 아직 안 적었는지 호수로 봐요. 1층부터 위로 늘어놓아 걸어 올라가는 순서와 같아요. |
| 관리자 | 전 세대 현황을 보고, 값을 고치거나 대신 적어요. 계정과 기한 같은 설정도 관리해요. |

휴대폰이 어려운 세대는 종이에 적고 관리자가 대신 입력해요. 기한이 지나도 안 적은 세대에는 정해진 규칙(직전 값 + 가산량)이 자동으로 적용돼요.

## 디자인: 「헤아림」

화면은 **배려**를 대전제로 만들어요. 고령 입주민과 60대 이상 직원이 쓰는 앱이라, 가장 낮은 눈높이에 맞추되 "어르신용" 티가 나지 않게 해요.

- **현실과 같은 모양**: 아이디(`ga501`)를 외우지 않고, 문 앞에 적힌 대로 "가동"을 누르고 "501"을 적어요. 숫자 입력칸은 계량기 숫자창 모양으로 만들 거예요.
- **이유를 말해 줘요**: 로그인이 잠기면 "다른 사람이 함부로 들어오지 못하게 하려는 거예요"처럼 이유를 함께 알려 줘요.
- **이유 없는 것은 빼요**: "로그인 유지" 체크칸처럼 고를 이유가 없는 선택지는 두지 않아요.
- **색은 계량기에서**: 깊은 물빛, 맑은 물빛, 먹색, 황동. 빨강은 진짜 오류에만 써요. 글자 대비는 모두 4.5:1 이상이에요.

자세한 내용은 [docs/design.md](docs/design.md)에 있어요.

## 진행 상태

- [x] 기획: 기획서, 데이터 모델, 화면 설계, 결정 기록
- [x] DB 테이블 (Flyway 마이그레이션 V1~V8)
- [x] 로그인 API: 로그인, 로그아웃, 내 정보, 비밀번호 변경, 실패 잠금
- [x] 디자인 기초: 색·글자 값, 공용 부품
- [x] 데모에서 만들 화면 정리: 8페이지 ([화면 설계](docs/screens.md))

데모 페이지
- [x] P1 로그인 (공통)
- [x] P2 비밀번호 변경 (공통)
- [ ] 데모용 가짜 데이터 (468세대, 1년 치 기록)
- [ ] P3 검침값 입력 (입주민)
- [ ] P4 올해 기록 (입주민)
- [ ] P5 세대 현황: 안 적은 집 / 적은 집 (경비원)
- [ ] P6 검침 현황 (관리자)
- [ ] P7 세대 상세: 대신 적기, 고치기 (관리자)
- [ ] P8 계정 관리 (관리자)
- [ ] 데모 배포

운영 단계
- [ ] 엑셀 일괄 등록, 설정, 회차 관리, 변경 이력 조회
- [ ] 기한 후 자동 부과 (배치)

## 기술 스택

| 부분 | 쓰는 것 |
|---|---|
| 화면 | React 19, React Router, Vite, TypeScript, Tailwind CSS v4, Pretendard 글꼴. 휴대폰 웹앱(PWA) |
| 서버 | Spring Boot 4.2, Java 25, Spring Security(세션 + 쿠키), Spring Session JDBC |
| DB | PostgreSQL 17, Flyway |
| 배포 | Docker Compose. 아파트마다 따로 하나씩 배포해요 |
| 테스트 | JUnit 5, Testcontainers(실제 PostgreSQL로 시험) |

왜 이 스택인지는 [결정 기록 D-007](docs/decisions.md)에 있어요. 데모로 끝나지 않고 **실제 운영까지 같은 코드로** 가는 것이 목표예요.

아파트 이름, 작성 기한, 부과 규칙 같은 값은 코드가 아니라 설정으로 둬요. 다른 아파트도 코드를 고치지 않고 쓸 수 있어요.

## 폴더 구조

```text
watersystem/
├── frontend/              화면 (React)
│   └── src/
│       ├── screens/       화면 한 장씩 (로그인 등)
│       ├── components/    여러 화면이 함께 쓰는 부품 (버튼, 입력칸 등)
│       ├── texts.ts       화면에 나오는 모든 문구
│       └── index.css      색·글자 크기 같은 디자인 값
├── backend/               서버 (Spring Boot)
│   └── src/main/
│       ├── java/com/ukil/watersystem/
│       └── resources/db/migration/   DB 테이블 (Flyway SQL)
├── docs/                  기획·설계 문서
└── docker-compose.yml     개발용 DB
```

## 직접 실행하기

필요한 것: [Docker Desktop](https://www.docker.com/products/docker-desktop/), Java 25, Node.js (최신 LTS).

**1. DB 켜기** (Docker Desktop 앱을 먼저 실행해 두세요)

```bash
docker compose up -d
```

**2. 서버 켜기** (http://localhost:8080)

```bash
cd backend && ./gradlew bootRun
```

처음 켜면 개발용 가짜 계정이 만들어져요.

| 아이디 | 누구 |
|---|---|
| `ga501`, `na201` | 입주민 (가동 501호, 나동 201호) |
| `da301` | 입주민, 비밀번호를 바꿔야 하는 상태 |
| `guard1` | 경비원 |
| `admin1` | 관리자 |

비밀번호는 [`backend/src/main/resources/application-dev.properties`](backend/src/main/resources/application-dev.properties)에 있어요. 이 계정들은 개발할 때(`dev` 프로필)만 만들어져요.

**3. 화면 켜기** (http://localhost:5173)

```bash
cd frontend && npm install && npm run dev
```

브라우저에서 http://localhost:5173 을 열고 위 계정으로 로그인해 보세요.

**검사**

```bash
cd frontend && npm run build && npm run lint
```

```bash
cd backend && ./gradlew test
```

서버 테스트는 Testcontainers가 PostgreSQL을 직접 띄우므로 Docker가 켜져 있어야 해요.

## 문서

| 문서 | 내용 |
|---|---|
| [docs/PRD.md](docs/PRD.md) | 기획서: 문제, 사용자, 기능 범위, 미정 사항 |
| [docs/screens.md](docs/screens.md) | 화면 설계: 역할별 화면과 만드는 순서 |
| [docs/data-model.md](docs/data-model.md) | 데이터 모델: 테이블과 규칙 |
| [docs/design.md](docs/design.md) | 디자인 철학과 시각 방향 「헤아림」 |
| [docs/decisions.md](docs/decisions.md) | 정한 것과 그 이유 (D-001부터) |

## 개인정보

이 저장소에는 **가짜 데이터만** 들어 있어요. 실제 입주민의 이름, 연락처, 검침값은 넣지 않아요.

## 라이선스

[MIT](LICENSE). 다른 아파트도 자유롭게 가져다 쓰고 고칠 수 있어요.
