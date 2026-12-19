# Carumuch 서비스 성능 대시보드

로컬과 운영의 Grafana 12.3이 같은 파일을 읽습니다. 데이터 소스는 Compose 내부의 prometheus:9090과 loki:3100을 사용합니다. 기존 grafana-data와 다른 대시보드는 유지합니다. 기본 데이터 소스에 의존하지 않도록 각 패널에서 고정 UID를 사용합니다.

## 적용

- 로컬에서는 Docker Desktop이 실행된 상태에서 IntelliJ의 local 프로필로 Spring Boot를 다시 시작합니다. 최초 실행 시 프로젝트의 DB, AI, 모니터링 Compose를 함께 시작합니다. HTTP 히스토그램은 변경된 application.yml을 읽은 뒤부터 수집됩니다.
- 기존 실행 환경에서 Compose만 다시 적용하려면 저장소 루트에서 아래 명령을 사용합니다. Prometheus 설정 파일만 바꾼 경우에는 Prometheus도 재시작합니다. 볼륨을 삭제하지 않습니다.

```bash
docker compose -f infrastructure/local/docker-compose-monitoring.yml up -d --no-deps grafana
docker compose -f infrastructure/local/docker-compose-monitoring.yml restart prometheus
```

- 운영에서는 infrastructure/deploy/monitoring과 infrastructure/grafana를 저장소와 같은 상대 경로로 배포합니다. 앱도 변경한 설정으로 배포합니다. 기존 환경 파일에 필요 시 RABBITMQ_METRICS_TARGET을 추가합니다.

```bash
cd infrastructure/deploy/monitoring
docker compose --env-file .env config --quiet
docker compose --env-file .env up -d
```

브로커가 외부에 있는 운영 환경은 rabbitmq_prometheus의 /metrics/detailed를 제공하는 사설 host:port가 필요합니다. 설정을 비워두면 수집 대상에서 제외합니다. 15692 포트는 모니터링 서버에만 허용합니다. 로컬은 rabbitmq:15692를 내부 네트워크에서 사용하며 호스트 포트 추가 개방은 없습니다. [RabbitMQ 3.13 문서](https://www.rabbitmq.com/docs/3.13/prometheus)에 따라 queue_coarse_metrics, queue_consumer_count만 요청합니다.

## 확인과 사용

1. [로컬 대시보드](http://localhost:3000/d/carumuch-service) 또는 Grafana의 Dashboards → Carumuch → Carumuch · 서비스 성능으로 이동합니다. 등록 실패 시 Grafana 로그에서 provisioning 오류와 동일 이름·UID 충돌을 확인합니다.
2. Prometheus에서 로컬은 `up{job="app-dev-metrics"}`, 운영은 `up{job="app-metrics"}`가 1인지 확인합니다. 큐 수집 시 `up{job="rabbitmq"}`도 1이어야 합니다. 수집 직후에는 여러 스크레이프가 쌓일 때까지 기다립니다.
3. 요청 후 `count(http_server_requests_seconds_bucket)` 값이 있는지 확인합니다. GET /health와 Actuator는 대시보드 집계에서 제외합니다. HTTP 경로 필터에서는 k6 대상인 /estimates/search, /estimates/{estimateId}, /damage-reports, /bids/history/{estimateId}를 선택할 수 있습니다. 실제 호출된 URI 템플릿만 표시됩니다.
4. k6 metadata.json의 measurementStartedAt과 measurementEndedAt을 Grafana 절대 시간에 입력합니다. 서버 지표에는 동일 경로의 다른 사용자 요청과 사전 검증 요청도 들어갈 수 있습니다. rate와 increase는 이동 구간을 사용하므로 시작 부분에 직전 트래픽이 포함될 수 있습니다. 오류율은 4xx와 5xx 기준입니다. 서버의 P95·P99는 [Spring Boot SLO 히스토그램](https://docs.spring.io/spring-boot/3.5/reference/actuator/metrics.html)의 버킷 기반 추정치입니다. k6의 네트워크 포함 응답 시간, 본문 검사, 실제 요청 건수는 k6 결과로 판정합니다.
5. Trace ID에 로그 첫 대괄호 안 UUID만 입력합니다. Alloy가 전달하는 로컬 app-dev-logs와 운영 app-logs에서 검색합니다. ERROR 패널은 ANSI 색상 코드를 제거한 뒤 Logback 레벨을 검사합니다. 줄 단위 수집으로 예외의 후속 스택 줄에는 Trace ID가 없을 수 있습니다. DLQ 원문이 로그에 포함될 수 있으므로 조회 권한과 화면 공유에 주의합니다.

## 지표 범위와 관리

- JVM CPU는 앱 프로세스 기준입니다. GC가 없을 때 평균 정지 시간, 트래픽이 없을 때 응답 시간과 오류율은 비어 있을 수 있습니다.
- 큐 깊이는 Ready와 Unacked의 합계입니다. estimate.request.q, estimate.result.q와 양쪽 dlq만 표시합니다. 큐가 없거나 플러그인이 없으면 값이 표시되지 않습니다.
- 앱의 rabbitmq_* 실패와 거절은 클라이언트 전체 집계입니다. 견적 전용 커스텀 카운터는 estimate_dlq_save_fail_total입니다. 큐에 남은 메시지 수와 DB의 PENDING 건수는 별개입니다.
- Redrive 실패와 GIVE-UP은 DlqRedriveScheduler의 로그 발생 횟수입니다. 로그 미수집이나 이벤트 부재 시 빈 결과가 나옵니다. 처리 성공, 재전송 시도, 최종 상태별 정확한 건수가 필요하면 리스너와 스케줄러에 트랜잭션 완료 기준의 Micrometer Counter를 추가하고 DB 대기 건수는 별도 Gauge로 수집합니다. 메시지 ID를 라벨로 사용하지 않습니다.
- [Grafana 파일 프로비저닝](https://grafana.com/docs/grafana/latest/administration/provisioning/)을 사용합니다. JSON 변경은 30초마다 확인하며 UI 저장은 비활성화했습니다. 원본 파일 삭제로 기존 대시보드가 자동 삭제되지 않도록 설정했습니다. 데이터 소스와 provider YAML 변경 시에는 Grafana를 재시작합니다.
