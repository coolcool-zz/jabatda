# 잡았다

조직의 자원을 예약하는 시스템입니다. 예약 대상인 "자원"은 무엇이든 될 수 있고, 첫 번째 대상은 회의실입니다.

조직마다 자원과 구성원을 따로 관리하며, 관리자는 자원과 구성원을 등록하고 구성원은 자원을 찾아 예약합니다.

저장소 이름 `jabatda`는 "잡았다"를 영문으로 적은 것입니다.

## 구성

| 경로 | 내용 | 기술 |
| --- | --- | --- |
| `backend/` | API 서버. 도메인 규칙과 데이터 저장을 맡습니다. | Kotlin, Spring Boot, JPA, Gradle |
| `frontend/` | 웹 화면. 백엔드 API를 호출하는 SPA입니다. | TypeScript, React, Vite, npm |

실행 방법과 개발 규칙은 각 디렉토리의 `CLAUDE.md`에 있습니다.

## Docker로 한 번에 띄우기

DB(PostgreSQL), 백엔드, 웹(Caddy)을 Docker Compose로 함께 띄웁니다.

```bash
cp .env.example .env            # POSTGRES_PASSWORD 를 채웁니다
docker compose up -d --build    # http://localhost 로 접속합니다
docker compose logs -f backend  # 백엔드 로그
docker compose down             # 내립니다. 데이터는 볼륨에 남습니다
```

- 밖으로 열리는 것은 웹의 80, 443 포트뿐입니다. 로컬에서 이 포트를 이미 쓰고 있으면 `.env`의 `HTTP_PORT`, `HTTPS_PORT`를 바꿉니다.
- `/api`로 시작하는 요청은 백엔드로, 나머지는 프론트엔드 정적 파일로 갑니다.
- `.env`의 `SITE_ADDRESS`에 도메인을 적으면 HTTPS 인증서가 자동으로 발급됩니다.
- 웹 서버는 모든 응답에 보안 헤더(HTTPS 강제, 프레임 삽입 금지, 콘텐츠 보안 정책 등)를 붙입니다. 설정은 `frontend/Caddyfile`에 있습니다.

## 서버에 배포하기

서버에 이 저장소를 받아 두고 `.env`를 채운 뒤, 배포할 때마다 아래 한 줄을 실행합니다.

```bash
./deploy.sh
```

스크립트는 다음을 순서대로 합니다. 중간에 실패하면 그 자리에서 멈춥니다.

1. 최신 코드를 받습니다. (`git pull --ff-only`)
2. DB를 `backups/` 폴더에 백업합니다. 최근 14개만 남깁니다.
3. 이미지를 다시 빌드하고 컨테이너를 교체합니다.
4. 백엔드가 응답하는지 확인합니다. 응답이 없으면 로그를 보여 주고 실패로 끝납니다.
5. 쓰지 않는 옛 이미지를 지웁니다.

- `./deploy.sh --no-pull`은 코드를 받지 않고 지금 폴더의 코드로 띄웁니다. `--no-backup`은 백업을 건너뜁니다.
- 백업은 서버 디스크에만 남습니다. 서버가 망가지는 경우까지 대비하려면 다른 곳에도 따로 보관해야 합니다.
- 백업 파일로 되돌릴 때는 `gunzip -c backups/<파일> | docker compose exec -T db psql -U jabatda -d jabatda`를 씁니다. 비어 있는 DB에 넣어야 합니다.
