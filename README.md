# 스프린트 미션: 디스코드잇

채널, 메시지, 파일 첨부, 알림을 지원하는 채팅 서비스 백엔드입니다.

코드잇 스프린트의 개인 과제로, 단계마다 제공된 베이스 코드에 기능을 구현했습니다.

- 작성자: 배원기 ([GitHub](https://github.com/wongibae))
- 기술: Java 17, Spring Boot 4.1, Spring Security, JWT, Spring Data JPA, PostgreSQL, Caffeine, AWS S3

## 직접 구현한 기능

| 단계 | 구현한 내용 | 브랜치 |
| --- | --- | --- |
| 스프린트 9 | 세션 기반 로그인, CSRF 방어, 역할별 권한 | [배원기-sprint9](https://github.com/wongibae/14-sprint-mission/tree/%EB%B0%B0%EC%9B%90%EA%B8%B0-sprint9) |
| 스프린트 10 | 세션 인증을 JWT로 전환, 토큰 재발급(Refresh Token Rotation), 로그아웃 시 무효화 | [배원기-sprint10](https://github.com/wongibae/14-sprint-mission/tree/%EB%B0%B0%EC%9B%90%EA%B8%B0-sprint10) |
| 스프린트 11 | 이벤트 기반 알림, 파일 업로드 비동기 처리와 재시도, Caffeine 캐시 | [배원기-sprint11](https://github.com/wongibae/14-sprint-mission/tree/%EB%B0%B0%EC%9B%90%EA%B8%B0-sprint11) |

스프린트 11은 새로 제공된 베이스 코드에서 시작했습니다. 그래서 이 브랜치의 JWT 코드는 제공된 코드를 바탕으로 하며, 직접 구현한 JWT 코드는 스프린트 10 브랜치에 있습니다.

## 문제 해결

### 1. 다른 사람 이름으로 메시지를 쓸 수 있는 문제

- 문제: 요청 본문의 작성자 ID를 그대로 믿어, 다른 사람의 ID를 넣으면 사칭할 수 있었습니다.
- 해결: 요청에서 작성자 ID를 없애고, 서버가 인증한 로그인 사용자로 작성자를 정했습니다.
- 코드: [스프린트 9에서 처음 수정](https://github.com/wongibae/14-sprint-mission/commit/b2fce401af487e19e6cd7e56ab993ae7b87e0543) · [현재 코드에 다시 적용하고 테스트 추가](https://github.com/wongibae/14-sprint-mission/commit/bc602e471ea34b4bfa721ae5ca41bc42e1c6eb38)
- 같은 문제가 있던 읽음 상태 생성 API도 함께 고쳤습니다: [커밋](https://github.com/wongibae/14-sprint-mission/commit/9eeb439c6f07bdb2b492be4228a56215df26fe17)
- 읽음 상태 조회와 수정도 본인 것만 가능하도록 막았습니다: [커밋](https://github.com/wongibae/14-sprint-mission/commit/114a3e426694f5b4bcc2d57dc3defd26f0a6b9f2)

### 2. 파일 업로드와 DB 저장의 분리

- 문제: 트랜잭션 안에서 업로드하면 S3가 느릴 때 응답도 늦어지고, DB가 롤백돼도 파일은 남을 수 있습니다.
- 해결: DB 커밋 후 비동기로 업로드하고, 실패하면 최대 3번 재시도합니다. 최종 실패하면 상태를 FAIL로 기록하고 관리자에게 알립니다.
- 코드: [커밋 후 업로드](https://github.com/wongibae/14-sprint-mission/commit/ea1748f047ccf593105958cedbcf46c89adfe5d7) · [재시도와 관리자 알림](https://github.com/wongibae/14-sprint-mission/commit/a0d367266e7f06079f97827ab5b80f0c4f68e44a)

### 3. 비동기 작업에서 요청 정보가 사라지는 문제

- 문제: 비동기 스레드에는 요청 ID와 로그인 정보가 전달되지 않아 로그를 추적하기 어렵습니다.
- 해결: `TaskDecorator`로 두 정보를 복사하고, 작업이 끝나면 비우게 했습니다.
- 코드: [비동기 설정](https://github.com/wongibae/14-sprint-mission/commit/2cc73bd0a89dbecb3a41e7938711f2ad6f018347)

## 실행 방법

Java 17과 Docker가 필요합니다.

1. 프로젝트 루트에 `.env` 파일을 만들고 아래 값을 채웁니다. `POSTGRES_USER`와 `POSTGRES_PASSWORD`는 `application-dev.yaml`의 DB 계정과 같아야 합니다. `.env`는 커밋하지 않습니다.

   ```properties
   POSTGRES_USER=
   POSTGRES_PASSWORD=
   DISCODEIT_ADMIN_USERNAME=
   DISCODEIT_ADMIN_EMAIL=
   DISCODEIT_ADMIN_PASSWORD=
   ```

2. DB를 실행합니다.

   ```bash
   docker compose up -d db
   ```

3. 서버를 실행합니다. 주소는 `http://localhost:8080`입니다.

   ```bash
   ./gradlew bootRun
   ```

파일은 기본으로 로컬에 저장합니다. S3를 쓰려면 `STORAGE_TYPE=s3`와 `AWS_S3_ACCESS_KEY`, `AWS_S3_SECRET_KEY`, `AWS_S3_REGION`, `AWS_S3_BUCKET`을 설정합니다.

## 테스트

```bash
./gradlew test
```

`.env`에 관리자 계정 값이 있어야 합니다. 실제 AWS를 호출하는 테스트는 제외되며, S3 값을 설정한 뒤 `./gradlew s3IntegrationTest`로 따로 실행합니다. 이 테스트는 지정한 버킷에 임시 파일을 만들고 지웁니다.

## 알려진 문제

- 메시지 목록은 생성 시각을 기준으로 나눠 조회합니다. 생성 시각이 같은 메시지가 페이지 경계에 걸리면 일부가 빠질 수 있습니다.
- 토큰 상태를 서버 메모리에 저장해, 서버가 여러 대면 공유되지 않습니다.
- `Dockerfile`의 `PROJECT_VERSION`이 프로젝트 버전과 맞지 않아, 앱 컨테이너 빌드는 아직 정리가 필요합니다.
