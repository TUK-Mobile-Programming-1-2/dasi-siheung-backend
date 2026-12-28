# 다시, 시흥 · 백엔드 (`dasi-siheung-backend`)

시흥 정왕동·거북섬·배곧의 빈 상가를 팝업·전시·체험 공간으로 연결하는 **Spring Boot REST API 서버**입니다. 모바일 앱(Kotlin)과 관리자 웹(React)이 함께 사용합니다.

- 스택: Java 21, Spring Boot 3.5.16, Gradle 8.14.3, PostgreSQL 17 + PostGIS 3.5, Spring Data JPA + Hibernate Spatial, Flyway(`V1`~`V29`), Spring Security(Stateless JWT), springdoc + Spring REST Docs(`openapi3.yaml`), ArchUnit, JaCoCo.

## 구조와 의존 방향

루트 패키지 `com.dasisiheung` 기준 계층형 구조이며, `LayeredArchitectureTest`(ArchUnit)가 위반을 테스트 실패로 막습니다.

- `controller/` (+ `advice/`): HTTP 요청/응답 변환, 입력 검증. `@RestController`는 `*Controller` 명명, 비즈니스 로직 금지.
- `service/`: 비즈니스 흐름과 `@Transactional` 경계.
- `repository/` (+ `projection/`): Spring Data JPA, PostGIS 공간 쿼리(`ST_MakeEnvelope` 등).
- `entity/`: 도메인 모델·상태 전이(`member`, `auth`, `space`, `application`, `review`, `community`, `message`, `report`, `privacy`, `faq`, `inquiry`, `notification`). `controller`·`service`·`dto` 의존 금지.
- `dto/`: 요청/응답 DTO(`common/ApiResult`, `PageQuery`, `PageResponse` + 도메인별 하위 패키지).
- 인프라·지원: `security/`(JWT 필터·`@LoginMember`), `storage/`(`FileStorage`: 로컬/Supabase), `push/`(FCM/로깅), `sms/`(로깅 SMS), `scheduler/`(04:00 리프레시 토큰, 04:10 푸시 토큰, 04:30 개인정보 파기·통계), `config/`, `exception/`(`ErrorCode`, `BusinessException`), `util/`(`GeoPoints`, `FileType`, `LikePatterns`).
- 리소스·문서: `src/main/resources/application*.yml`(`local`/`prod`/`demo`), `db/migration/`(`V1`~`V29`), `static/docs/openapi3.yaml`, `http/`(21개 `.http` + `demo/`·`manual/`·`fixtures/`), `scripts/demo-rehearsal.sh`, `docs/`.
- **의존 방향**: `controller → service → repository` 한 방향만 허용(역방향·건너뛰기 금지), `entity` 독립, 최상위 패키지 간 순환 의존 금지.

## 설치 · 실행 · 테스트 · 린트 명령

별도 패키지 설치 없이 `./gradlew`(Gradle 8.14.3, JDK 21)를 사용합니다. DB·외부 연동 환경 변수는 `.env.example`을 참고합니다.

- **실행해 확인한 명령**:
  - `./gradlew test --no-daemon`: 단위·REST Docs·ArchUnit 496건 통과, `@IntegrationTest` 100건 `SKIPPED`(`TEST_DB_URL` 미설정), JaCoCo 리포트 생성(`build/reports/jacoco/test/html/index.html`).
  - `./gradlew test --tests '*LayeredArchitectureTest' --no-daemon`: ArchUnit 계층·순환 규칙 검증.
  - `./gradlew build --no-daemon`: 컴파일·테스트·`build/libs/app.jar` 패키징.
  - `./gradlew openapi3 --no-daemon`: `build/api-spec/openapi3.yaml` 생성 검증.
  - `graphify extract . --code-only` / `graphify cluster-only . --no-label` / `graphify update .`: 유료 API 없이 로컬 AST 지식그래프 생성·갱신.
- **실행하지 못한 명령 (사전 조건 필요)**:
  - `./gradlew bootRun`: PostgreSQL + PostGIS DB 필요(기본 프로필 `local`, 포트 `8080`).
  - `TEST_DB_URL=... TEST_DB_USERNAME=... TEST_DB_PASSWORD=... ./gradlew test`: 실제 PostgreSQL + PostGIS 테스트 DB 필요(`@IntegrationTest` 100건 실행).
  - `./gradlew generateApiDocs`: REST Docs 실행 후 `src/main/resources/static/docs/openapi3.yaml`을 덮어씀(API 변경 시 실행).
  - `ijhttp --env-file http-client.env.json --private-env-file http-client.private.env.json --env local ./*.http` (`http/`에서 실행): 로컬 서버·관리자 계정·`ijhttp`(Java 25) 필요.
  - `bash scripts/demo-rehearsal.sh`: `local,demo` 서버 및 `ijhttp` 필요.
- **린트**: Checkstyle·Spotless·SpotBugs 등 별도 린트 태스크는 없음(`.editorconfig`로 인코딩·들여쓰기만 정의).

## 지켜야 할 도메인 규칙

- **공통 응답**: 모든 API는 `ApiResult`와 `ErrorCode`로 응답한다. 새 오류 코드는 `ErrorCode`와 `docs/FRONTEND_GUIDE.md`를 함께 갱신한다.
- **예약 확정**: 공간 신청은 제공자 승인 시점에만 확정되며, 공간 행 잠금과 DB 배타 제약(`V9__prevent_double_booking.sql`, `23P01` → `PERIOD_ALREADY_BOOKED`)으로 이중 예약을 막는다.
- **공간 검수**: 좌표로 PostGIS 서비스 지역을 판정하고, 공개·일시중단 공간의 검수 항목이 변경되면 재검수(`PENDING_REVIEW`)로 전환한다.
- **파일 처리**: 모든 파일 업로드·삭제는 `FileUploadService`를 통한다(`FileType` 시그니처 검증, 롤백 시 삭제·커밋 후 삭제).
- **시간·개인정보**: 현재 시각은 `Clock` 빈을 주입해 사용한다. 회원 탈퇴 시 진행 중인 신청·예약이 있으면 차단하고, 탈퇴 즉시 비식별화하며, 만료 데이터는 스케줄러로 파기한다.
- **API 변경 절차**: 컨트롤러 변경 시 `@ApiDocsTest` 작성 → `./gradlew generateApiDocs`로 `openapi3.yaml` 갱신 → `http/*.http` 기대값 시나리오 추가.
- **보안 점검**: 인증, 권한, 회원 상태 검증, 파일 저장소 접근 제어, 입력 검증, 운영 프로필·CORS 설정을 바꿀 때는 보안 점검을 거친다.

## 건드리면 안 되는 것

- 이미 적용된 Flyway 마이그레이션(`src/main/resources/db/migration/V1`~`V29`) 수정·삭제 금지(스키마 변경은 새 `V{번호}__설명.sql` 추가, `ddl-auto: validate` 유지).
- `src/test/java/com/dasisiheung/architecture/LayeredArchitectureTest.java`의 계층·순환 규칙 약화 금지.
- `build.gradle`의 `bootJar` 출력명(`app.jar`)과 Spring Boot 3.x / springdoc 2.x / Gradle 8.x 호환 경계 임의 변경 금지.
- `.github/workflows/`(`ci.yml`, `cd.yml`, `db-backup.yml`)는 팀 공통 파이프라인이며 `cd.yml`이 Cloudtype 설정을 덮어쓰므로 팀 합의 없이 수정·삭제 금지.
- `.env`, `http/http-client.private.env.json` 등 비밀값 파일 커밋 금지; `TEST_DB_URL`에 운영 DB 지정 금지.

## 알려진 문제

- `SpaceRepository`·`InquiryRepository`의 `jakarta.persistence.lock.timeout=3000` 힌트가 Hibernate `PostgreSQLDialect`에서 무시되며, 일부 사진 업로드 서비스가 `@Transactional` 안에서 외부 스토리지 HTTP 호출을 수행함(잠금 대기·DB 커넥션 점유 장기화).
- 제공자 탈퇴(`MemberService.withdraw`) 시 소유한 `PUBLISHED` 공간이 자동 비공개 전환되지 않아 탈퇴 제공자 공간이 노출될 수 있음.
- `ReportPhoto`·`ActivityPhoto`·`InquiryPhoto`의 `originalName` 255자 미절단, `PostPhotoService`·`ActivityPhotoService`·`SpaceFileService` 업로드 장수 제한의 동시성 제어 누락.
- `ConversationService.open`의 기존 대화 재열기 시 `unreadCount` 0 반환, `Conversation.onMessageSent`·`ReportTargetResolver.summarize`의 UTF-16 `substring` 절단, `Space.update` 검수 항목 비교 시 `SpaceDetails` 공백 정규화 누락.
- `AdminDashboardControllerTest`의 `Map.of` 사용으로 `openapi3.yaml` 키 순서·스키마 참조명이 비결정적으로 달라질 수 있음. `./gradlew` 실행 시 Gradle 9.0 비호환 deprecated 경고 출력.
- 문서 불일치: `README.md`의 마이그레이션 표기(`V1 ~ V25`, 실제 `V1 ~ V29`), `docs/DEMO_GUIDE.md`의 경로(`http/demo-scenario.http`, 실제 `http/demo/demo-scenario.http`).

## 작업 규칙

1. 구현, 개선, 수정 등 작업 진행은 로컬과 원격에 브랜치/워크트리(반드시 프로젝트 폴더 `.worktrees` 밑에 만들 것) 개설 후 진행.
2. 모든 코드는 '클린아키텍처'와 'SOLID' 원칙을 절대 준수할 것. (아키텍처는 일류적 구성이어야 함.)
3. 설계상 필요한(타당한) 경우를 제외하고 중복구현을 절대 금지함.
4. advisor 및 code-review를 적극 활용해 2번 원칙과 코드 품질을 유지할 것. 리뷰는 변경 전체를 한 번에 하고, 지적 사항을 모두 고친 뒤 고친 부분만 다시 확인할 것. (600줄이 넘어가는 파일은 미준수 의심해볼 것.)
5. 작업 범위를 축소하거나 미루지 말 것. 발견한 결함은 모두 근본 수정. 새 기능은 추가하지 말고 보고.
6. 규칙은 메모리가 아닌 구조(테스트·훅·검사)로 강제할 것.
7. 해당 브랜치를 각 단계별로 커밋(커밋은 항상 원격도 함께)/푸시. (원격 레포가 없는 경우 private 레포 생성)
8. 끝나면, 전체 CI를 통과시킨 뒤 PR로 묶어 메인으로 머지 후 배포·검증. (배포 설정이 되어 있지 않으면 무시) 테스트 합격 여부를 시간·속도나 재실행에 기대지 말 것.
9. 마무리로 해당 브랜치와 워크트리를 로컬·원격 모두 제거(로컬 브랜치 폴더 포함). graphify 지식그래프 갱신.
10. 작업은 의존관계를 파악해 워크플로우 및 다중 에이전트를 활용할 것. (의미없는 대기 시간 최소화)
11. 스킬을 적절하게 활용할 것. (필수: graphify[`graphify-out`은 `.gitignore`에 추가] / 선택: hallmark, Impeccable, unslop, cloudflare/security-audit-skill)
12. 깃허브 CI 사용 금지. (배포를 위한 Caddy 정도만 허용)
13. Paseo Advisor(/paseo-advisor, [Advisor])는 사용자가 별도로 지정하지 않으면 Advisor(Claude)를 우선 사용한다. Claude 사용 불가·한도 초과·서비스 오류일 때만 동일한 요청으로 Advisor Fallback(GPT)을 한 번 호출하고 전환 사실을 알린다. 거절·취소·권한 대기 시에는 전환하지 않는다.

## 이 프로젝트에 적용할 때

- **계층 매핑 (규칙 2)**: 표현 `controller/` → 응용 `service/` → 영속 `repository/`, 독립 도메인 `entity/`, 인프라 `storage/`·`push/`·`sms/`·`security/`·`scheduler/`·`config/`.
- **600줄 기준 (규칙 4)**: 현재 Java 소스·테스트에 600줄 초과 파일 없음(최대 `ProviderSpaceControllerTest.java` 487줄, `Space.java` 455줄). 자동 생성 `openapi3.yaml`·문서·`.http` 시나리오는 코드 예외.
- **로컬 검사 현황 (규칙 6)**:
  - 적용됨: `LayeredArchitectureTest`(ArchUnit), `@ApiDocsTest`, `jacocoTestReport`, `ddl-auto: validate`, `V9` DB 배타 제약, `.editorconfig`.
  - 미적용: Checkstyle/Spotless/SpotBugs 정적 분석, 600줄 파일 크기 검사, `jacocoTestCoverageVerification` 하한 게이트, 중복 코드 검사, `openapi3.yaml` 최신 여부 실패 게이트, git `pre-commit`/`pre-push` 훅.
- **전체 CI에 해당하는 로컬 명령 (규칙 8)**:
  - DB 미연결 시: `./gradlew build --no-daemon`
  - PostgreSQL + PostGIS 테스트 DB 준비 시: `TEST_DB_URL=... TEST_DB_USERNAME=... TEST_DB_PASSWORD=... ./gradlew build generateApiDocs` → `git diff --exit-code src/main/resources/static/docs/openapi3.yaml` → 서버 기동 후 `http/*.http`(`ijhttp`) 실행.
- **스킬 선택 (규칙 11)**: UI 화면이 없는 백엔드 API이므로 `hallmark`, `Impeccable`, `unslop`은 해당 없음. 필수 `graphify`(`graphify extract . --code-only` / `graphify update .`, `graphify-out/`은 `.gitignore` 처리)와 보안 변경 시 `cloudflare/security-audit-skill` 사용.
- **팀 협업과 기존 워크플로 (규칙 7, 8, 12)**: 여러 사람이 쓰는 저장소이므로 `main` 직접 병합 대신 PR로 리뷰를 거치고, 기존 `.github/workflows/`의 변경·제거는 팀 합의로 결정한다.
