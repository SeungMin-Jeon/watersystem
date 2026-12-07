# 수도 검침 (watersystem)

아파트 입주민이 휴대폰으로 수도 계량기 숫자를 적으면, 관리사무소가 전 세대의 제출 현황을 한 화면에서 보는 웹앱이에요.
처음 쓰는 곳은 욱일아파트(6개 동, 468세대)예요.

<img src="docs/images/login.png" alt="로그인 화면. 동 버튼(가동·나동·다동)을 누르고 호수와 비밀번호를 적는다" width="260"> <img src="docs/images/password-change.png" alt="비밀번호 변경 화면. 지금 비밀번호, 새 비밀번호, 한 번 더 칸이 있고 규칙이 칸 아래에 미리 보인다" width="260"> <img src="docs/images/reading-confirm.png" alt="검침값 확인 화면. 계량기 숫자창 모양으로 3109가 보이고, 지난달보다 작다는 황동색 안내와 다시 적기, 맞아요 낼게요 버튼이 있다" width="260"> <img src="docs/images/history.png" alt="올해 기록 화면. 달마다 적은 숫자와 쓴 양, 누가 적었는지가 카드로 보이고 자동으로 적힌 달은 30 더해졌어요로 표시된다" width="260"> <img src="docs/images/guard-status.png" alt="경비원 세대 현황 화면. 가동에 아직 안 적은 집 9곳이라는 제목, 채움 막대, 동 버튼과 안 적은 집/적은 집 나누기 버튼, 1층부터 층별로 호수가 보인다" width="260">

<img src="docs/images/admin-status.png" alt="관리자 검침 현황 화면(PC). 468집 중 259집이 적었다는 제목, 안 적은 집·확인할 값·자동 부과 카드, 동별 채움 막대, 상태와 동으로 거르는 버튼이 보인다" width="800">

<img src="docs/images/unit-detail.png" alt="관리자 세대 상세 화면. 가동 510호의 12월 기록이 지난달보다 작아 확인 필요로 표시되고, 고치기를 눌러 계량기 숫자와 고친 까닭을 적는 칸이 그 자리에 펼쳐져 있다" width="600">

<img src="docs/images/accounts.png" alt="관리자 계정 관리 화면. 바동 612호 계정을 찾아 비밀번호를 새로 만들었고, 임시 비밀번호 숫자 8자리가 네 자리씩 크게 보인다" width="600">

> 지금은 **시험하는 중**이에요. 로그인, 비밀번호 변경, 입주민의 검침값 입력과 올해 기록, 경비원의 세대 현황, 관리자의 검침 현황·세대 상세(대신 적기, 고치기)·계정 관리까지 데모 8페이지가 모두 동작하고, 데모용 가짜 데이터(468세대, 1년 치 기록)가 준비돼 있어요. [진행 상태](#진행-상태)를 보세요.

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
- [x] 데모용 가짜 데이터 (468세대, 1년 치 기록)
- [x] P3 검침값 입력 (입주민)
- [x] P4 올해 기록 (입주민)
- [x] P5 세대 현황: 안 적은 집 / 적은 집 (경비원)
- [x] P6 검침 현황 (관리자)
- [x] P7 세대 상세: 대신 적기, 고치기 (관리자)
- [x] P8 계정 관리 (관리자)
- [x] 테스트: 역할을 오가며 직접 써 보기, 규칙·권한 자동 시험 ([점검 기록](docs/test-report.md))
- [x] 홈 화면에 추가하면 앱처럼 열리기 (PWA)
- [ ] 데모 배포: 노트북에서 켜고 시연할 때만 임시 https 주소 ([데모 시연하기](#데모-시연하기))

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
├── scripts/demo.sh        데모 시연 켜기·끄기
├── compose.demo.yml       데모 시연용 구성 (DB + 서버 + 화면)
├── .github/workflows/     자동 빌드·테스트 (GitHub Actions)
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

처음 켜면 개발용 가짜 데이터가 만들어져요(`dev` 프로필에서만).

- 468세대(가·나·다동 72세대, 라·마·바동 84세대, 모두 6층)와 세대마다 입주민 계정. 아이디는 `ga101` ~ `ba614`예요.
- 12달 전부터 이번 달까지 13개 회차와 달마다 검침 기록. 지난달들은 모든 세대가 채워져 있어요(직접 적음, 관리사무소가 대신 적음, 기한이 지나 자동 부과). 이번 달은 동마다 낸 집과 안 낸 집이 섞여 있고, 지난달보다 작게 적은 "확인 필요"도 몇 건 있어요.
- 매달 1일~10일에 적고 기한 3일 뒤 안 낸 집에 30을 더하는 가짜 규칙이에요. 기준일은 데이터를 처음 만든 날이에요.

서버를 다시 켜도 중복으로 쌓이지 않아요(이미 있으면 건너뛰어요). 시험용 계정은 아래와 같아요.

| 아이디 | 누구 |
|---|---|
| `ga501`, `na201` | 입주민 (가동 501호, 나동 201호). 이번 달은 ga501이 아직 안 냈고 na201은 냈어요 |
| `da301` | 입주민, 비밀번호를 바꿔야 하는 상태 |
| `guard1` | 경비원 |
| `admin1` | 관리자 |

비밀번호는 [`backend/src/main/resources/application-dev.properties`](backend/src/main/resources/application-dev.properties)에 있어요. 입주민 468세대 모두 같은 비밀번호예요.

**가짜 데이터를 처음부터 다시 만들려면** 서버를 끄고 DB를 통째로 비운 뒤 다시 켜요. 비밀번호를 바꿔 본 것, 로그인 상태도 함께 지워져요.

```bash
docker compose down -v && docker compose up -d
```

```bash
cd backend && ./gradlew bootRun
```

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

GitHub에 올리면 [GitHub Actions](.github/workflows/ci.yml)가 같은 검사(서버 테스트, 화면 빌드·lint, 데모 이미지 빌드)를 자동으로 돌려요.

## 데모 시연하기

관리사무소에 보여 줄 때는 노트북 한 대로 데모를 켜고, 직원 휴대폰으로 바로 들어오게 해요 (D-038).
개발용과 따로 도는 DB·서버·화면 세 상자를 Docker로 띄우고, [Cloudflare 빠른 터널](https://developers.cloudflare.com/cloudflare-one/connections/connect-networks/do-more-with-tunnels/trycloudflare/)이 가입 없이 `https://…trycloudflare.com` 임시 주소를 열어 줘요.

필요한 것: Docker Desktop(켜 둔 상태), 그리고 임시 주소·QR 코드용 프로그램 두 개.

```bash
brew install cloudflared qrencode
```

**켜기** (시연 시작 전에. 처음에는 이미지를 만드느라 몇 분 걸려요)

```bash
scripts/demo.sh start
```

- 가짜 데이터를 **오늘 날짜 기준으로 새로** 만들어요. 그래야 "이번 달"에 낸 집과 안 낸 집이 섞여 보여요. 지난번 데이터로 켜려면 `scripts/demo.sh start --keep`.
- 다 켜지면 휴대폰용 주소와 QR 코드가 나와요. 주소는 켤 때마다 바뀌어요. 와이파이가 달라도 들어올 수 있어요.
- 데모 계정은 개발용과 같은 아이디(`ga501`, `guard1`, `admin1` …)예요. 비밀번호는 처음 켤 때 만들어지는 `.env.demo` 파일의 `DEMO_PASSWORD`예요. 이 파일은 저장소에 올라가지 않아요.
- 노트북에서는 http://localhost:8088 로도 볼 수 있어요.
- 휴대폰 브라우저 메뉴에서 "홈 화면에 추가"를 누르면 아이콘이 생기고 주소창 없이 앱처럼 열려요. 주소가 켤 때마다 바뀌어서 그 아이콘은 그날 시연에서만 열려요.

**끄기**: 켠 창에서 Ctrl+C를 누르면 휴대폰용 주소가 닫혀요. 데모까지 끄려면 아래를 실행해요.

```bash
scripts/demo.sh stop
```

이미지를 받다가 멈추면(`docker-credential-desktop`이 응답하지 않는 경우) Docker Desktop 창에 로그인·약관 확인 창이 떠 있는지 봐 주세요.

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
