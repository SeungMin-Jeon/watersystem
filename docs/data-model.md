# 데이터 모델 (초안)

상태: **초안.** 확정된 결정(D-003~D-010)을 구조로 옮긴 것이며, "확인 필요"는 관리사무소나 사용자 확인 후 확정한다. DB는 PostgreSQL, 스키마 변경은 Flyway(D-007).

## 설계 원칙
1. **기록은 세대(집)에 종속**된다. 입주민 이름은 저장하지 않는다 (D-010).
2. 아파트 ID 칸을 두지 않는다. 아파트마다 DB가 따로다 (D-006).
3. 아파트별로 달라지는 값은 설정 테이블에 둔다 (D-005).
4. 현재 값은 `meter_reading`, 모든 변경 과정은 `audit_log`에 남긴다. 변경 이력은 지우거나 고치지 않는다 (D-010).
5. 사용량은 저장하지 않고 **(이번 값 − 이전 값)으로 계산**한다. 저장하면 수정 시 어긋난다.
6. 중복 방지는 코드가 아니라 **DB 제약**으로 보장한다.

## 관계도
```mermaid
erDiagram
    UNIT ||--o| ACCOUNT : "입주민 계정 (세대당 1개)"
    UNIT ||--o{ METER_READING : "세대의 검침 기록"
    READING_PERIOD ||--o{ METER_READING : "회차별 기록"
    ACCOUNT ||--o{ METER_READING : "입력한 사람"
    ACCOUNT ||--o{ AUDIT_LOG : "행위자"
    APARTMENT_SETTING
```

## 테이블

### apartment_setting (설정, 항상 1행)
| 컬럼 | 설명 |
|---|---|
| apartment_name | 아파트 이름 (화면 제목) |
| submission_open_day | 매월 입력 시작일 (기본값) |
| submission_deadline_day | 매월 작성 기한 (기본값) |
| penalty_enabled | 미작성 부과 사용 여부 |
| penalty_amount | 가산량 (예시 30톤, 실제 값은 확인). 직전 값에 더하는 값 |
| meter_unit_label | 화면에 표시할 단위 이름 (현재 m³ 예정) |
| meter_digits | 입력 가능한 자릿수 (현재 4) |
| meter_decimal_places | 소수점 자릿수 (현재 0) |
| penalty_after_days | 기한 후 며칠째에 부과할지 |
| penalty_accumulate | 연속 미작성 시 가산량을 매달 쌓을지 (욱일: 예). 아니오면 마지막으로 직접 제출한 값 + 가산량으로 고정 (D-015) |
| login_keep_days | 로그인 유지 기간 |
| updated_at, updated_by | 변경 추적 |

### unit (세대) — 468행
| 컬럼 | 설명 |
|---|---|
| id | |
| building_name | 동 이름 (가, 나, 다, 라, 마, 바). 동 테이블은 따로 두지 않는다 |
| unit_no | 호수 (문자열, 예: `501`) |
| 제약 | `(building_name, unit_no)` 유일 |

### account (계정)
| 컬럼 | 설명 |
|---|---|
| id | |
| login_id | 아이디 (유일). 입주민은 세대에 고정 |
| password_hash | 암호화된 비밀번호. 원문은 저장·조회 불가 |
| role | RESIDENT / GUARD / ADMIN |
| unit_id | 입주민만 값이 있음. **세대당 입주민 계정 1개(유일)** |
| display_name | 경비원·관리자 식별용(선택). 입주민은 비워 둠 |
| enabled | 사용 여부 |
| must_change_password | 켜져 있으면 비밀번호를 바꾸기 전까지 다른 기능을 쓸 수 없다 (D-021). 언제 켤지(첫 발급, 재설정)는 협의 |
| failed_login_count, locked_until | 로그인 실패 잠금. 연속 10회 실패 시 5분 (D-020, 데모용 잠정) |
| last_login_at, created_at | |

### reading_period (검침 회차) — 월 1행
| 컬럼 | 설명 |
|---|---|
| id | |
| year_month | 해당 월의 1일 날짜(예: 2026-12-01)로 저장, 유일. 연도가 바뀌어도 정렬과 비교가 정확하다 |
| opens_at, deadline_at | **이번 달의 입력 시작·기한.** 기본값은 설정에서 자동 생성하되 관리자가 월별로 바꿀 수 있음 |
| penalty_applied_at | 자동 부과를 마친 시각 (비어 있으면 아직) |

### meter_reading (검침 기록) — 핵심
| 컬럼 | 설명 |
|---|---|
| id | |
| unit_id, period_id | 어느 세대의 어느 회차 |
| value | 검침값. 게이지에 보이는 숫자 그대로 저장 (`NUMERIC(12,3)`, 오차 없음). 욱일은 설정상 소수점 0자리·4자리라 입력은 정수 4자리까지만 허용하고, 다른 아파트는 설정만 바꿔 소수를 쓸 수 있다 |
| source | RESIDENT(입주민 직접) / ADMIN_PROXY(관리자 대리 입력) / PENALTY(자동 부과) / BASELINE(최초 기준값) |
| created_by | 처음 등록한 계정 (자동 부과는 비어 있음) |
| updated_by | 마지막으로 수정한 계정 |
| submitted_at, updated_at | |
| review_status | NONE(정상) / NEEDS_REVIEW(관리자 확인 필요) / RESOLVED(확인 완료) |
| review_reason | DECREASED(이전 값보다 작음) / LARGE_JUMP(비정상적으로 큼) / ROLLOVER(자동 부과 결과가 자릿수를 넘어 0부터 다시 셈) |
| reviewed_by, reviewed_at | 확인한 관리자와 시각 |
| 제약 | **`(unit_id, period_id)` 유일** — 세대당 월 1건. 값은 0 이상 |

### meter_event (계량기 교체·자릿수 초기화 기록) — 제안, 확인 후 확정
관리자가 확인한 뒤에만 등록한다. 입주민에게는 묻지 않는다.
| 컬럼 | 설명 |
|---|---|
| id, unit_id, period_id | 어느 세대의 어느 회차에 일어났는지 |
| type | REPLACEMENT(교체) / ROLLOVER(자릿수가 넘쳐 0부터 재시작) |
| prev_final_value | 교체·초기화 직전의 마지막 값 (롤오버면 넘치기 직전 최대값) |
| new_start_value | 교체 후 시작값 (보통 0 근처) |
| recorded_by, recorded_at, note | 등록자와 메모 |

그 회차의 사용량은 `(prev_final_value − 이전 회차 값) + (이번 값 − new_start_value)`로 계산한다. 이벤트는 **그 회차에만 붙어 있어서** 다음 달에는 아무 처리 없이 정상 계산으로 돌아간다. 따로 "교체 여부"를 껐다 켤 필요가 없다.

### audit_log (변경 이력, 추가만 가능)
| 컬럼 | 설명 |
|---|---|
| id, created_at | |
| actor_account_id, actor_role | 누가. 시스템(스케줄러)이면 비어 있고 role=SYSTEM |
| action | READING_CREATE / READING_UPDATE / PROXY_ENTRY / PENALTY_APPLIED / PASSWORD_RESET / SETTING_CHANGE / ACCOUNT_CREATE 등 |
| target_unit_id | 어느 세대에 대한 것인지 |
| before_value, after_value | 이전·이후 값 (JSON) |
| reason | 사유 (관리자 수정 시, 필수 여부는 협의) |

## 핵심 동작이 데이터로 어떻게 풀리는가

**미작성 세대 확인 (경비원·관리자)**
해당 회차에서 `meter_reading`이 없는 세대 = `unit` 중 그 회차의 기록이 없는 것. 동별 필터와 제출률도 같은 조회로 나온다.

**기한 후 자동 부과 (스케줄러)**
1. `penalty_enabled`이고 (기한 + `penalty_after_days`일)이 지났으며 `penalty_applied_at`이 비어 있는 회차를 찾는다.
2. 기록이 없는 각 세대에 `직전 회차 값 + penalty_amount`를 `source=PENALTY`로 넣는다. 예: 직전 1234, 가산량 30이면 1264. 연속 미작성이면 `penalty_accumulate` 설정에 따라 매달 쌓이거나(욱일) 마지막 직접 제출값 기준으로 고정된다. 계산 결과가 자릿수(`meter_digits`)를 넘으면 0부터 다시 세어 저장하고(예: 9980 + 30 → 10) `NEEDS_REVIEW`(ROLLOVER)로 표시한다. 직전 값이 없는 세대는 부과하지 않고 관리자 확인 목록에 올린다.
3. `(unit_id, period_id)` 유일 제약 덕분에 **두 번 실행돼도 중복되지 않는다.** 서버가 꺼져 있었어도 켜질 때 따라잡는다.
4. `penalty_applied_at`을 기록하고 `audit_log`에 남긴다.

**입주민 수정 (기한 내)**
`now < deadline_at`일 때만 허용. 기한이 지나면 입주민은 수정 불가, 관리자만 수정(이력 기록).

**세대주 변경**
`account.password_hash`만 재설정. 세대, 아이디, 검침 기록은 그대로. `audit_log`에 PASSWORD_RESET.

**이전 값 규칙 (D-013)**
- 이전 값 = 같은 세대의 **가장 최근 이전 회차 기록**이다. 2027-01의 이전 값은 2026-12이고, 중간 회차가 비어 있으면 그 앞의 기록을 쓴다.
- 시작 시점에는 엑셀로 받은 BASELINE 값이 이전 값이 된다. 비교할 값이 아예 없으면 감소 검증은 생략한다.
- 입력은 설정된 자릿수(4자리)와 소수점 자리(0)를 넘으면 화면에서 바로 안내한다.

**입력값 검증 (D-012: 막지 않고 표시한다)**
- 입력값이 이전 값보다 작으면 거절하지 않는다. 입주민 화면에 "지난달보다 작습니다. 맞으면 제출하세요"를 한 번 보여 주고, 저장하면서 `review_status=NEEDS_REVIEW`, `review_reason=DECREASED`로 표시한다.
- 관리자 화면에 **확인 필요 목록**이 생긴다. 관리자가 세대에 연락해 확인한 뒤 (가) 오입력이면 값을 수정, (나) 교체나 롤오버면 `meter_event`를 등록, 처리 후 `RESOLVED`로 바꾼다.
- 직전 값과의 차이가 비정상적으로 크면 같은 방식으로 `LARGE_JUMP` 표시(이상치 기준은 미정).
- 시스템이 스스로 알 수 있는 것은 "값이 작아졌다"는 사실뿐이다. 교체인지 오입력인지는 사람이 확인해서 결정한다.

## 엑셀 일괄 등록 (D-011)
관리자 화면의 "일괄 등록"에서 엑셀을 올리면 **미리보기 → 오류 확인 → 확정** 순서로 처리한다. 한 번에 아래가 만들어진다.
- `unit`: 엑셀의 동, 호수 (호수 체계는 관리사무소 엑셀을 그대로 따른다)
- `reading_period`: 시작 직전 회차 1건
- `meter_reading`: 각 세대의 직전 검침값, `source=BASELINE`
- `account`: 세대별 입주민 계정 (아이디, 초기 비밀번호)
오류(없는 동, 중복 호수, 숫자가 아닌 값)는 확정 전에 줄 번호와 함께 보여 주고, 확정은 한 트랜잭션으로 처리해 일부만 들어가는 일이 없게 한다. 엑셀에 비밀번호를 평문으로 적어 두면 파일이 유출 위험이 되므로, 초기 비밀번호는 시스템이 만들어 인쇄용 안내 목록으로 출력하는 방식을 제안한다(협의 항목).

## 확인 필요 (데이터 구조에 영향)
1. **단위는 m³(톤)으로 잠정 확정** (D-013). 고지서로 최종 확인한다. 4자리가 넘치면 0부터 재시작하므로 `ROLLOVER`로 처리한다.
   - **부과 방식**은 직전 값 + 가산량이다 (D-004). 누적 여부는 설정이고 9999를 넘으면 0부터 다시 센다 (D-015). 확정됨.
2. **엑셀 양식**: 동, 호수(`501` 형식), 직전 검침값, 기준 월. 양식 확정이 필요하다 (D-011).
3. **교체·롤오버 처리 방식**: `meter_event` 안(관리자가 확인 후 등록)에 대한 확인.
5. **자동 부과 후 실제 값 입력**: 부과된 값(PENALTY)을 이후 관리자가 실제 값으로 정정하는 절차와, 그 달 사용량 계산을 어떻게 볼지 (정산은 범위 밖).
6. **경비원/관리자 계정 인증 강화** 여부(관리자는 값을 바꿀 수 있으므로 비밀번호 정책을 더 엄격히 할지).
7. **로그인 유지 방식**(세션 또는 토큰)은 화면·API 설계 단계에서 정한다.
