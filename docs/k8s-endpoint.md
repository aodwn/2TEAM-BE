## 요청 배경
k8s 배포 시 livenessProbe · readinessProbe 동작을 위해
Actuator health probe 활성화가 필요합니다.
또한 Prometheus 메트릭 수집을 위한 의존성 추가도 필요합니다.

## 요청 사항

### 1. build.gradle 의존성 추가
```groovy
implementation 'io.micrometer:micrometer-registry-prometheus'
```


### 2. application.yml 설정 추가
```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,info,prometheus
  endpoint:
    health:
      probes:
        enabled: true
      show-details: always
```


## 확인 방법
서버 실행 후 아래 URL 응답 확인
- GET /actuator/health/liveness  → {"status":"UP"}
- GET /actuator/health/readiness → {"status":"UP"}
- GET /actuator/prometheus       → 메트릭 데이터

## 참고
이 설정이 없으면 k8s가 파드 상태를 판단하지 못해서
재해복구 자동화가 동작하지 않습니다.