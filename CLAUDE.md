# 욱일아파트 수도계량(검침) 시스템

## 이 프로젝트는 무엇인가
욱일아파트(468세대)의 월 수도 검침을 관리사무소 직원이 계단을 오르내리며 직접 확인하는 대신, 한 화면에서 확인할 수 있게 하는 시스템이다.
최종 목표는 관리사무소를 설득해 **실제로 운영하는 것**이다. 설득을 위해 데모를 먼저 만들되, 데모와 운영은 같은 스택·같은 코드베이스로 간다.

## 현재 단계
기획 → 구현 → 테스트 → 데모 배포 중 **[데모 배포]** (2026-12-07 시작, D-038: 노트북 Docker Compose + 시연할 때만 Cloudflare 빠른 터널로 임시 https 주소, 데모 프로필 `demo`, GitHub Actions CI). 테스트(2026-12-07, D-037: 시나리오 점검 + 규칙·권한 자동 테스트, 결과는 `docs/test-report.md`). **테스트 범위 모두 완료(2026-12-07)**: 권한 표(`config/RoleAccessTests`), 업무 규칙 단위 테스트(`reading/ReadingRulesTests`, 자동 부과 계산은 `reading/PenaltyRule`), 브라우저 시나리오 S1~S9, 찾은 문제 4개 수정. 서버 테스트 118개. 구현(2026-11-26~12-05) 내용: DB 마이그레이션 V1~V8 완료, 로그인 API(로그인·로그아웃·내 정보·비밀번호 변경, D-018·D-020·D-021)와 개발용 가짜 계정 완료. 디자인 철학(D-022)과 시각 방향 「헤아림」(D-023) 확정, `docs/design.md`. 디자인 기초 코드(D-024: `frontend/src/index.css`의 `@theme`, Pretendard, 공용 부품 `frontend/src/components/`)와 로그인 화면 R1(D-025: 동 버튼 + 호수, 공개 API `/api/public/apartment`) 완료. 비밀번호 변경(R7)과 로그인 다음 화면은 자리만 있다(`screens/PendingScreens.tsx`). 데모 페이지 8개 확정(D-027, `docs/screens.md`의 "데모 페이지" P1~P8). P2 비밀번호 변경 완료, 페이지마다 주소를 둔다(react-router, D-028). 데모용 가짜 데이터 완료(D-029 동 배치, D-030: `backend/.../dev/DevFakeData`·`DevFakeReadings`, 468세대·계정·13회차 검침 기록, dev 프로필만). P3 검침값 입력 완료(D-031: `screens/ReadingScreen`, 숫자창 `components/MeterWindow`, API `/api/resident/reading`, 변경 이력 `audit/AuditLog`). P4 올해 기록 완료(D-032: `screens/HistoryScreen`, `/history?year=`). P5 경비원 세대 현황 완료(D-033: `screens/GuardScreen`, API `/api/guard/status`, 이번 달 전 세대 조회 `reading/MonthStatusService`는 P6과 함께 쓴다). P6 관리자 검침 현황 완료(D-034: `screens/AdminScreen`, PC 폭, API `/api/admin/status?month=`). P7 세대 상세 완료(D-035: `screens/UnitDetailScreen`, `/units/:unitId`, API `/api/admin/units/{id}`, 고칠 때 까닭 필수). P8 계정 관리 완료(D-036: `screens/AccountsScreen`, `/accounts`, API `/api/admin/accounts`, 임시 비밀번호 숫자 8자리). **데모 페이지 P1~P8 모두 완료(2026-12-05).** 그다음은 데모 배포. 관리자 비밀번호 재설정·잠금 해제는 계정 관리(A7) 기능에서 한다. 기능은 한 기능에 한 대화로 진행한다.
(단계가 바뀌면 이 줄과 `README.md`의 "진행 상태"를 함께 갱신할 것. 화면이 새로 생기면 `docs/images/`에 사진을 더한다. 저장소는 깃허브 공개, MIT, D-026)

## 핵심 사실 (바뀌지 않는 값)
- 총 468세대, 6개 동: 가 72 / 나 72 / 다 72 / 라 84 / 마 84 / 바 84. 모든 동 6층, 가·나·다는 층마다 12호, 라·마·바는 층마다 14호 (D-029)
- 사용자: 입주민(검침값 입력), 경비원(조회, 미작성 확인), 관리자(수정, 대리 입력, 계정·설정 관리). 현장 확인 인력은 체력적 부담이 큰 상황이고 고령 입주민도 많을 수 있다.
- 핵심 문제: 직원이 세대마다 올라가 확인해야 하고, 미작성 세대는 다시 찾아가야 한다.
- 계량기: 4자리 정수, 소수점 없음, 입주민은 단위 없이 숫자만 적는다. 호수는 `501` 형식 (D-013)
- **가장 핵심 기능은 입주민이 디지털 기기로 검침값을 입력하는 것** (D-014)

## 기술 스택 (확정, docs/decisions.md D-007)
- 프론트: React + Vite + TypeScript + Tailwind, PWA 설정의 모바일 웹앱
- 백엔드: Spring Boot (Java), 스케줄러는 `@Scheduled`
- DB: PostgreSQL + Flyway
- 배포: Docker Compose. 아파트마다 1배포(멀티 테넌트 아님, D-006)
- 아파트 이름, 기한, 부과 규칙 등은 코드가 아닌 설정 값(D-005)
- 역할: 입주민 / 경비원 / 관리자 (D-003)
- **데모가 아닌 운영 품질을 목표로 한다.** 데모와 운영은 같은 스택이다.

## 개발 명령
- 프론트: `cd frontend && npm run dev` (http://localhost:5173, `/api`는 8080 백엔드로 프록시), `npm run build`, `npm run lint`
- 백엔드: `cd backend && ./gradlew bootRun` (8080, DB 필요. `dev` 프로필로 떠서 가짜 계정 ga501·na201·da301(비밀번호 변경 필요)·guard1·admin1과 468세대·입주민 계정·1년 치 검침 기록을 만든다. 이미 있으면 건너뛴다. 처음부터 다시 만들려면 `docker compose down -v` 후 다시 켠다. 비밀번호는 `application-dev.properties`), `./gradlew test`, `./gradlew build`. Gradle은 설치 없이 `gradlew`로 실행한다. (Spring Boot 4.2.0, Java 25, 패키지 `com.ukil.watersystem`)
- 데모 시연(D-038): 루트에서 `scripts/demo.sh start`(가짜 데이터를 오늘 기준으로 새로, `--keep`이면 이어서) / `scripts/demo.sh stop`. 구성은 `compose.demo.yml`(db·app·web, 프로젝트 `watersystem-demo`, http://localhost:8088), 서버는 `demo` 프로필, 비밀번호는 저장소에 없는 `.env.demo`. 휴대폰용 주소는 `cloudflared` 빠른 터널(`brew install cloudflared qrencode`). CI는 `.github/workflows/ci.yml`. PWA(D-039): `frontend/public/manifest.webmanifest`와 아이콘, 서비스 워커는 없음.
- DB: 루트에서 `docker compose up -d` (PostgreSQL 17, 127.0.0.1:5432), 중지는 `docker compose down`, 데이터까지 지우려면 `-v`. 접속 정보는 환경 변수 `DB_URL`/`DB_USER`/`DB_PASSWORD`로 바꿀 수 있고 기본값은 개발용이다. 테이블은 `backend/src/main/resources/db/migration/`의 Flyway SQL로만 만든다.
- Docker 명령을 쓰려면 Docker Desktop 앱을 먼저 실행해 둔다.
- 관찰된 문제(2026-11-26): 이미지를 내려받을 때 `docker-credential-desktop get`이 멈춰 pull이 끝나지 않았다. 원인은 확인하지 못했다(Docker Desktop의 로그인·약관 창 등 사용자 확인 대기 가능성). 공개 이미지는 `{}`만 든 빈 설정 폴더를 `DOCKER_CONFIG`로 지정해 받았다. 이 환경에서 Testcontainers 테스트는 같은 `DOCKER_CONFIG`와 `DOCKER_HOST=unix:///Users/yul/.docker/run/docker.sock`, `TESTCONTAINERS_RYUK_DISABLED=true`로 통과했다.

## 문서 위치 (필요할 때만 읽을 것)
- `docs/PRD.md` — 기획서: 문제, 사용자, 기능 범위, 데모 범위
- `docs/data-model.md` — 데이터 모델 초안: 테이블, 제약, 핵심 동작, 확인 필요 항목
- `docs/screens.md` — 화면 설계 초안: 역할별 화면, 구현 순서
- `docs/design.md` — 디자인 철학과 시각 방향 「헤아림」. 화면을 만들 때 먼저 읽을 것
- `docs/learning-goals.md` — 사용자가 프로젝트를 하며 배우려는 주제 7가지(프로시저 제외)와 적용 위치
- `docs/decisions.md` — 확정된 결정과 그 이유. **이미 결정된 사항을 다시 논의하지 말 것.**

## 작업 규칙
- 사용자는 한국어로 대화한다. 응답과 문서는 한국어로 쓴다.
- 새 결정이 나오면 대화에만 남기지 말고 `docs/decisions.md`에 즉시 기록한다.
- 미정 사항은 임의로 정하지 말고 질문하거나 PRD의 "미정" 목록에 둔다.
- 기획 단계에서는 코드를 작성하지 않는다.
- 데모용 데이터는 가짜 데이터만 쓴다. 실제 입주민 개인정보를 넣지 않는다.
- 설명은 비개발자(관리사무소 직원)도 이해할 수 있는 말로 한다.
- **애플리케이션이 동작하는 것이 최우선이다. 학습은 실전의 부산물이며, 학습을 위해 기능이나 구조를 추가하지 않는다.** (프로시저는 제외)
- 화면에 나오는 문구는 컴포넌트에 직접 적지 않고 `frontend/src/texts.ts` 한 곳에서 관리한다 (D-017). 아파트별 값(이름·단위·기한)은 서버 설정에서 받는다.
- 커밋 메시지는 제목 아래 본문에 요약과 변경 내용을 개조식으로 상세히 적는다.
- 사용자는 학습 목표(docs/learning-goals.md)가 있다. 구현할 때 해당 개념이 나오면 왜 그렇게 하는지 먼저 짧게 설명하고, 한 번에 많이 만들지 말고 단계로 나눠 직접 실행해 볼 수 있게 한다.
