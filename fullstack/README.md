# BusNexus - City Bus Operation and Service Coordination Platform

## 1. Start Command (How to Run)

```bash
docker compose up -d --build
```

## 2. Service Addresses

| Service | Address | Notes |
|---|---|---|
| Frontend | http://localhost:4200 | Angular app served by Angular dev server |
| Backend | http://localhost:8080 | Spring Boot REST API |
| PostgreSQL | localhost:55432 | DB: `busnexus` |
| RabbitMQ | amqp://localhost:5672 and http://localhost:15672 | Internal queue + management UI |

## 3. Verification method

1. Copy environment template:
   ```bash
   cp .env.example .env
   ```
2. Start all services:
   ```bash
   docker compose up -d --build
   ```
3. Check running containers:
   ```bash
   docker compose ps
   ```
4. Verify backend health endpoint:
   ```bash
   curl http://localhost:8080/actuator/health
   ```
5. Verify bootstrap API envelope with trace ID:
   ```bash
   curl http://localhost:8080/api/v1/system/status
   ```
6. Open frontend in browser: `http://localhost:4200`
7. Run full test runner:
   ```bash
   ./run_tests.sh
   ```
8. Optional direct test scripts:
   ```bash
   bash tests/unit/run_unit_tests.sh
   bash tests/api/run_api_tests.sh
   ```
