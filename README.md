# golmok-backend

골목상생장부 백엔드. 상생기금 복식부기 장부와 해시체인 기반 공개 검증 API를 제공합니다.

## 요구 사항

- JDK 17
- Docker (로컬 DB·Redis, Testcontainers 테스트)

## 로컬 실행

```bash
cp .env.example .env
```

```bash
docker compose -f compose.dev.yml --env-file .env up -d
```

```bash
./gradlew bootRun
```

## 테스트

```bash
./gradlew build
```
