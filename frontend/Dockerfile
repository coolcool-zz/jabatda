# syntax=docker/dockerfile:1

# 1단계: 정적 파일 빌드
FROM node:24-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npm run build

# 2단계: Caddy가 정적 파일을 내보내고 /api 요청을 백엔드로 넘긴다.
FROM caddy:2-alpine
COPY Caddyfile /etc/caddy/Caddyfile
COPY --from=build /app/dist /srv
