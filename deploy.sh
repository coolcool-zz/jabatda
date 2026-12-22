#!/usr/bin/env bash
#
# 서버에서 jabatda 를 최신 코드로 다시 띄운다.
#
#   ./deploy.sh              # 코드를 받고, DB를 백업하고, 다시 빌드해 띄운다
#   ./deploy.sh --no-pull    # 코드는 받지 않는다. (지금 폴더의 코드 그대로 띄운다)
#   ./deploy.sh --no-backup  # DB 백업을 건너뛴다
#
# 처음 띄우기 전에 .env 가 있어야 한다. (cp .env.example .env 후 값을 채운다)
# 실패하면 그 자리에서 멈춘다. 이미 떠 있던 컨테이너는 새 이미지 빌드가 끝나야 교체된다.

set -euo pipefail

cd "$(dirname "$0")"

BACKUP_DIR="backups"      # DB 백업을 두는 폴더. git에 올리지 않는다.
BACKUP_KEEP=14            # 남겨 둘 백업 개수
WAIT_SECONDS=120          # 백엔드가 뜨기를 기다리는 최대 시간

pull=true
backup=true
for arg in "$@"; do
  case "$arg" in
    --no-pull) pull=false ;;
    --no-backup) backup=false ;;
    -h | --help)
      sed -n '3,10p' "$0" | sed 's/^# \{0,1\}//'
      exit 0
      ;;
    *)
      echo "알 수 없는 옵션: $arg  (./deploy.sh --help)" >&2
      exit 1
      ;;
  esac
done

step() { printf '\n==> %s\n' "$1"; }
fail() {
  printf '\n[실패] %s\n' "$1" >&2
  exit 1
}

[ -f .env ] || fail ".env 가 없다. cp .env.example .env 로 만든 뒤 값을 채운다."
docker compose version >/dev/null 2>&1 || fail "docker compose 를 실행할 수 없다. Docker 가 설치되어 떠 있는지 확인한다."

# 1. 최신 코드 받기
if $pull; then
  step "최신 코드 받기"
  if git rev-parse --abbrev-ref '@{upstream}' >/dev/null 2>&1; then
    # 서버에서 고친 내용이 있으면 덮어쓰지 않고 멈춘다.
    git pull --ff-only
  else
    echo "이 브랜치에 연결된 원격 저장소가 없어 건너뛴다."
  fi
fi
echo "배포할 커밋: $(git log -1 --format='%h %s' 2>/dev/null || echo '알 수 없음')"

# 2. DB 백업 (DB가 떠 있을 때만. 처음 띄울 때는 백업할 것이 없다)
if $backup; then
  step "DB 백업"
  if [ -n "$(docker compose ps --status running --services 2>/dev/null | grep -x db || true)" ]; then
    umask 077
    mkdir -p "$BACKUP_DIR"
    file="$BACKUP_DIR/jabatda-$(date +%Y%m%d-%H%M%S).sql.gz"
    if ! docker compose exec -T db pg_dump -U jabatda -d jabatda | gzip >"$file"; then
      rm -f "$file"
      fail "DB 백업에 실패했다. 배포를 멈춘다."
    fi
    echo "저장: $file ($(du -h "$file" | cut -f1))"
    # 오래된 백업을 지운다.
    ls -1t "$BACKUP_DIR"/jabatda-*.sql.gz | tail -n +"$((BACKUP_KEEP + 1))" | while read -r old; do
      rm -f "$old"
    done
  else
    echo "DB가 떠 있지 않아 건너뛴다."
  fi
fi

# 3. 다시 빌드하고 컨테이너 교체
step "이미지 빌드"
docker compose build

step "컨테이너 교체"
docker compose up -d --remove-orphans

# 4. 백엔드가 응답하는지 확인
#    web 컨테이너에서 백엔드로 요청을 보낸다. 로그인하지 않았으므로 오류 응답(401, 404)이 오는데,
#    HTTP 응답이 오기만 하면 뜬 것이다. wget 은 오류 응답에 실패 코드로 끝나므로 종료 코드가 아니라 출력을 본다.
backend_answers() {
  local out
  out=$(docker compose exec -T web wget -q -S -O /dev/null -T 3 http://backend:8080/api/auth/me 2>&1 || true)
  case "$out" in
    *HTTP/*) return 0 ;;
    *) return 1 ;;
  esac
}

step "기동 확인 (최대 ${WAIT_SECONDS}초)"
deadline=$((SECONDS + WAIT_SECONDS))
until backend_answers; do
  if [ "$SECONDS" -ge "$deadline" ]; then
    echo
    docker compose ps
    echo
    echo "---- 백엔드 로그 (마지막 80줄) ----"
    docker compose logs --tail 80 backend
    fail "백엔드가 ${WAIT_SECONDS}초 안에 응답하지 않았다. 위 로그를 확인한다."
  fi
  printf '.'
  sleep 3
done
echo
docker compose ps

# 5. 쓰지 않는 옛 이미지와 오래된 빌드 캐시 정리 (디스크가 차는 것을 막는다)
step "옛 이미지 정리"
docker image prune -f >/dev/null
docker builder prune -f --filter 'until=168h' >/dev/null 2>&1 || true

printf '\n배포 완료.\n'
