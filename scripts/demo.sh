#!/usr/bin/env bash
# 데모 시연 (D-038). 노트북에서 데모를 켜고, 휴대폰으로 들어올 임시 https 주소를 연다.
#
#   scripts/demo.sh start          가짜 데이터를 오늘 기준으로 새로 만들어 켠다 (보통 이것)
#   scripts/demo.sh start --keep   지난번 데이터를 그대로 두고 켠다
#   scripts/demo.sh stop           데모를 끈다
#
# 필요한 것: Docker Desktop(켜 둔 상태), cloudflared(임시 주소), qrencode(QR 코드, 없어도 됨)
#   brew install cloudflared qrencode
set -euo pipefail
cd "$(dirname "$0")/.."

ENV_FILE=.env.demo
LOG_DIR=.demo
COMPOSE=(docker compose -f compose.demo.yml --env-file "$ENV_FILE")

say() { printf '\n\033[1m%s\033[0m\n' "$*"; }

# 처음 켤 때 데모 비밀번호와 DB 비밀번호를 무작위로 만들어 .env.demo 에 둔다 (저장소에는 올라가지 않는다)
make_env() {
  [ -f "$ENV_FILE" ] && return
  local digits db
  # head 가 다 읽고 닫으면 tr 이 SIGPIPE 로 끝나므로(pipefail) 실패로 보지 않는다
  digits=$(LC_ALL=C tr -dc '0-9' </dev/urandom | head -c 4 || true)
  db=$(LC_ALL=C tr -dc 'a-zA-Z0-9' </dev/urandom | head -c 24 || true)
  cat >"$ENV_FILE" <<ENV
# scripts/demo.sh 가 만든 데모 값. 저장소에 올리지 않는다 (.env.demo.example 참고)
DEMO_PASSWORD=water${digits}
DEMO_DB_PASSWORD=${db}
DEMO_PORT=8088
ENV
  say "데모 비밀번호를 새로 만들었어요. $ENV_FILE 파일의 DEMO_PASSWORD 값이에요."
}

port() { grep -E '^DEMO_PORT=' "$ENV_FILE" | cut -d= -f2 || true; }

start() {
  if ! docker info >/dev/null 2>&1; then
    echo "Docker 가 꺼져 있어요. Docker Desktop 을 먼저 켜 주세요."; exit 1
  fi
  make_env
  local p; p=$(port); p=${p:-8088}

  if [ "${1:-}" != "--keep" ]; then
    say "지난 데모 데이터를 지우고 오늘 기준으로 새로 만들어요."
    "${COMPOSE[@]}" down -v --remove-orphans >/dev/null 2>&1 || true
  fi
  say "데모를 켜고 있어요. 처음에는 이미지를 만드느라 몇 분 걸려요."
  "${COMPOSE[@]}" up -d --build

  say "서버가 준비되기를 기다려요…"
  if ! curl -fs --retry 60 --retry-connrefused --retry-all-errors --retry-delay 2 -o /dev/null "http://localhost:$p/api/public/apartment"; then
    echo "서버가 켜지지 않았어요. 기록 보기: docker compose -f compose.demo.yml logs app"; exit 1
  fi
  say "이 노트북에서: http://localhost:$p"

  if ! command -v cloudflared >/dev/null; then
    echo "휴대폰용 주소를 열려면 cloudflared 가 필요해요: brew install cloudflared"
    echo "설치한 뒤 scripts/demo.sh start --keep 으로 다시 켜면 돼요."
    exit 0
  fi

  # 다른 창에서 이미 주소를 열어 두었으면 하나만 쓴다 (둘이면 어느 주소가 이 창 것인지 헷갈린다)
  if pgrep -f "cloudflared tunnel --no-autoupdate --url http://localhost:$p" >/dev/null; then
    echo "다른 창에서 휴대폰용 주소가 이미 열려 있어요. 그 창에서 Ctrl+C 로 닫은 뒤 다시 실행해 주세요."
    exit 1
  fi
  mkdir -p "$LOG_DIR"
  TUNNEL_PID=""
  trap 'kill $TUNNEL_PID 2>/dev/null; say "휴대폰용 주소를 닫았어요. 데모를 완전히 끄려면: scripts/demo.sh stop"' EXIT INT TERM

  # 가입 없는 빠른 터널은 짧은 시간에 여러 번 열면 Cloudflare 가 잠깐 막는다(429).
  # 시연 중에 당황하지 않게, 막히면 조금씩 더 기다렸다가 다시 시도한다 (최대 5번, 약 5분)
  local url="" log=""
  for attempt in 1 2 3 4 5; do
    # 시도마다 새 기록 파일: 지난번 주소를 잘못 읽지 않게 한다
    log="$LOG_DIR/tunnel-$(date +%Y%m%d-%H%M%S).log"
    cloudflared tunnel --no-autoupdate --url "http://localhost:$p" >"$log" 2>&1 &
    TUNNEL_PID=$!
    for _ in $(seq 1 30); do
      url=$(grep -oE 'https://[a-z0-9-]+\.trycloudflare\.com' "$log" | head -1 || true)
      [ -n "$url" ] && break
      kill -0 "$TUNNEL_PID" 2>/dev/null || break # 터널 프로그램이 끝났으면(거절 등) 더 기다리지 않는다
      sleep 1
    done
    [ -n "$url" ] && break
    kill "$TUNNEL_PID" 2>/dev/null || true
    [ "$attempt" = 5 ] && break
    local wait=$((attempt * 30))
    if grep -q '429' "$log"; then
      echo "Cloudflare 가 임시 주소를 잠깐 막았어요(짧은 시간에 여러 번 열어서). ${wait}초 뒤에 다시 해 볼게요… ($attempt/5)"
    else
      echo "임시 주소를 받지 못했어요. ${wait}초 뒤에 다시 해 볼게요… ($attempt/5)"
    fi
    sleep "$wait"
  done
  if [ -z "$url" ]; then
    echo "임시 주소를 받지 못했어요. 잠시 뒤 scripts/demo.sh start --keep 으로 다시 해 주세요. 기록: $log"
    echo "그동안 이 노트북에서는 http://localhost:$p 로 볼 수 있어요."
    exit 1
  fi

  say "휴대폰에서 이 주소로 들어오세요 (이 창을 닫으면 주소도 사라져요)"
  echo "  $url"
  if command -v qrencode >/dev/null; then
    echo; qrencode -t ANSIUTF8 -m 2 "$url"
  else
    echo "  (QR 코드를 보려면: brew install qrencode)"
  fi
  echo
  echo "  데모 계정: 입주민 가동 501호(ga501), 경비원 guard1, 관리자 admin1"
  echo "  비밀번호: $ENV_FILE 의 DEMO_PASSWORD"
  echo
  echo "  끝내려면 Ctrl+C"
  wait "$TUNNEL_PID"
}

stop() {
  "${COMPOSE[@]}" down
  say "데모를 껐어요. 데이터는 남아 있어요(다음에 start --keep 으로 이어서 켤 수 있어요)."
}

case "${1:-}" in
  start) shift; start "$@" ;;
  stop) [ -f "$ENV_FILE" ] || { echo "켜진 데모가 없어요."; exit 0; }; stop ;;
  *) sed -n '2,10p' "$0" | sed 's/^# \{0,1\}//'; exit 1 ;;
esac
