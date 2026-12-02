# AGENTS.md

This file provides guidance to agentic coding assistants working in this repository.

> Global code style, Javadoc rules, environment config policy, Git conventions,
> and prohibited operations are defined in the Global CLAUDE.md.
> This file covers only what is specific to this service.

## Build & Test Commands

All Maven commands must be run from the repo root (parent POM directory) or from
the `digital-document-service/` sub-module directory.

```shell
# Full build: compile + unit tests + integration tests + checkstyle + coverage
mvn verify

# Build without tests
mvn package -DskipTests

# Unit tests only (src/test/java — *Test.java)
mvn test

# Run a single unit test class
mvn test -Dtest=DigitalDocumentStorageServiceImplTest

# Run a single unit test method
mvn test -Dtest=DigitalDocumentStorageServiceImplTest#upload_shouldUploadFileSuccessfully

# Integration tests only (src/it/java — *IT.java)
mvn failsafe:integration-test

# Run a single integration test class
mvn failsafe:integration-test -Dit.test=DigitalDocumentControllerV1IT

# Checkstyle only
mvn checkstyle:check

# Generate OpenAPI spec (outputs to openapi/swagger.yml)
mvn verify   # springdoc-openapi-maven-plugin runs during integration-test phase

# Local Docker run (requires MinIO, Kafka, PostgreSQL, BPMS, form-submission-validation)
mvn package && docker-compose up -d
```

## Module Structure

Two Maven modules under the parent `digital-document-service-parent`:

- **`digital-document-service-api`** — shared DTOs (e.g., `DocumentMetadataDto`) consumed by
  external clients as a library dependency. No Spring Boot, no controllers.
- **`digital-document-service`** — Spring Boot application containing all controllers, services,
  config, and tests.

## Architecture

### Two Independent API Surfaces

The service exposes two distinct, independently-versioned API surfaces that share the same
underlying Ceph/MinIO S3 storage but use different authorization models:

**BPMS-backed API** (`@Profile({"development", "local", "docker", "test"})` — inactive in prod):
- `DocumentController` → `/documents/{rootProcessInstanceId}/{taskId}/{fieldName}/...`
- `InternalApiDocumentController` → `/internal-api/documents/{rootProcessInstanceId}/...`
- `InternalApiDocumentControllerV2` → `/internal-api/v2/documents/{rootProcessInstanceId}`
- Routes through `DocumentFacade` (BPMS auth: task belongs to process, not suspended, user is
  assignee). File type/size validated via `ValidationService` → `FormValidationClient`.
- Storage: `CephDocumentService` → `FormDataFileStorageService`, keyed by
  `rootProcessInstanceId + documentId`.

**V1alpha standalone API** (always active, no `@Profile`):
- `DigitalDocumentControllerV1` → `/v1alpha/documents/...`
- Routes directly to `DigitalDocumentStorageServiceImpl`.
- Authorization is OPA-based: JWT claims are stored as document metadata in PostgreSQL on upload;
  compared against current user's claims via `OpaService` on download/delete.
- Storage: same `FormDataFileStorageService`, keyed by `documentId` only.

### Request Flow (V1alpha)

Upload: `DigitalDocumentControllerV1` → `DigitalDocumentStorageServiceImpl.upload()` →
read bytes + SHA-256 checksum → `storage.save()` (S3) + `ApplicationDigitalDocumentService.save()` (PostgreSQL)

Download: `DigitalDocumentControllerV1` → `DigitalDocumentStorageServiceImpl.download()` →
`ApplicationDigitalDocumentService.findByDocumentId()` → `OpaService.isAllowed()` → `storage.loadByKey()`

### External Integrations

| Dependency                             | How                                          | Used by               |
|----------------------------------------|----------------------------------------------|-----------------------|
| BPMS (`bpms.url`)                      | Feign (`ddm-bpm-client`, `TaskRestClient`)   | BPMS-backed API only  |
| form-submission-validation             | Feign (`FormValidationClient`)               | BPMS-backed API only  |
| Ceph/MinIO S3 (`ceph.*`)               | `ddm-file-storage` (`FormDataFileStorage`)   | Both APIs             |
| OPA (`opa.url`, `opa.path`)            | `RestTemplate`                               | V1alpha API only      |
| Kafka                                  | `ddm-starter-kafka` (consumer only)          | `FileCleanerListener` |
| PostgreSQL                             | JPA / `ApplicationDigitalDocumentRepository` | V1alpha + cron job    |

### Kafka Consumer

`FileCleanerListener` listens on `bpm-lowcode-file-storage-cleanup`. On process completion BPMS
sends `FileStorageCleanupDto`; the listener deletes all associated files from S3 and PostgreSQL.

### Scheduled Document Cleanup

`DocumentCleanerScheduledJob` runs on cron `digital-documents.scheduled.clean-documents.cron`,
deletes documents older than `digital-documents.ttl` days. Uses `DistributedLockService`
(`pg_try_advisory_xact_lock`) so only one pod runs at a time.

### OPA Policy Configuration

- `opaPolicyMetadata.documentFields` — fields forwarded to OPA from `documentMetadata`.
- `opaPolicyMetadata.requestMap` — maps OPA input keys to JSONPath on JWT claims.
- `opaPolicyTokenMapping.documentMetadata` — maps metadata keys to JWT claim JSONPaths for upload.

## Security Configuration

JWT is passed in the `X-Access-Token` header via `ddm-starter-security`.
Disable for local/test: `platform.security.enabled: false` (see `application-local.yml`).

## Code Style

### General (Java 21, Spring Boot 4)

- **Indentation**: 2 spaces. No tabs.
- **Line length**: 120 characters maximum.
- **Imports**: Always use short class names with explicit imports. **Never** use fully qualified
  names inline (e.g., write `List`, not `java.util.List`).
- **`var`**: Use freely in method bodies for local variables where the type is clear from context.
- **Blank lines**: One blank line between methods; no trailing blank lines inside methods.

### Lombok

Use Lombok annotations to eliminate boilerplate:

```java
@Slf4j
@Service
@RequiredArgsConstructor          // always prefer over @Autowired field injection
public class MyService {
  private final MyRepository repo; // injected via constructor by Lombok
}
```

Commonly used: `@Slf4j`, `@RequiredArgsConstructor`, `@Data`, `@Builder`,
`@NoArgsConstructor`, `@AllArgsConstructor`, `@Getter`, `@Setter`.

### Constructor Injection

**Always** use constructor injection (`@RequiredArgsConstructor`). Never use `@Autowired` on
fields. For `@Value` fields in unit tests, use `ReflectionTestUtils.setField()`.

### Javadoc

- **Classes and interfaces**: always document purpose, responsibilities, key design decisions.
- **Public and package-private methods**: always add `@param`, `@return`, `@throws` where applicable.
- **Non-obvious fields**: document units, constraints, edge cases.
- Use `/** */` Javadoc, not `//` comments, to explain *what* a class/method does.
- Use `//` only for short inline clarifications inside method bodies.
- Use `{@link}`, `{@code}`, `<p>`, `<pre>` tags where helpful.

### Naming Conventions

| Element                  | Convention           | Example                              |
|--------------------------|----------------------|--------------------------------------|
| Classes / interfaces     | `PascalCase`         | `DigitalDocumentStorageServiceImpl`  |
| Methods / variables      | `camelCase`          | `findByDocumentId`                   |
| Constants                | `UPPER_SNAKE_CASE`   | `MAX_FILE_SIZE`                      |
| Packages                 | `lowercase`          | `com.epam.digital.data.platform`     |
| Spring profiles          | `lowercase-kebab`    | `"development"`, `"local"`           |

### Spring Profiles

BPMS-backed controllers must carry `@Profile({"development", "local", "docker", "test"})`.
V1alpha controllers have no `@Profile` (always active in production).

### Environment Configuration

- **Never** hardcode defaults for env-specific values (URLs, bucket names, credentials).
- Use `${ENV_VAR}` (no `:default`), not `${ENV_VAR:some-default}`, in `application.yml`.
- Exception: `application-local.yml` and `application-test.yml` may contain hardcoded
  localhost values.
- Defaults in `@ConfigurationProperties` fields must be `null`; let Spring fail fast.

### MapStruct Mappers

```java
@Mapper(unmappedTargetPolicy = ReportingPolicy.IGNORE, componentModel = "spring")
public interface MyMapper {
  TargetDto toDto(Source source);

  @Named("mapFilename")
  default String mapFilename(String encoded) { ... }
}
```

### Error Handling

- `RestExceptionHandler` (extends `BaseRestExceptionHandler`) is the single `@ControllerAdvice`.
- Add new exception mappings there; do not swallow exceptions silently in services.
- Throw domain-specific exceptions (`FileNotFoundException`, `AccessDeniedException`, etc.) from
  services; let the handler translate them to HTTP responses.

### Deployment Templates

When adding or changing `application.yml` properties, update **all three** of the following
simultaneously:

1. **`deploy-templates/values.yaml`** — declare the new Helm value with its default.
2. **`deploy-templates/templates/configmap.yaml`** — wire the Helm value into the
   `application.yml` block rendered inside the ConfigMap (non-secret runtime config).
   Use `{{ .Values.config.myNewProp }}` to interpolate.
3. **`deploy-templates/README.md`** — add an entry to the values table (alphabetical order,
   `config.` prefix for Java config keys, no description in the last column).

**Secrets must never go into the ConfigMap.** For any sensitive value (credentials, keys,
certificates), follow the existing pattern in `deployment.yaml`:

- Reference the secret via `secretKeyRef` in the container `env:` block:
  ```yaml
  - name: MY_SECRET_VALUE
    valueFrom:
      secretKeyRef:
        name: my-k8s-secret
        key: mySecretKey
  ```
- Consume it in `configmap.yaml` as a plain env-var placeholder — no default, no fallback:
  ```yaml
  my-property: ${MY_SECRET_VALUE}
  ```

Existing secrets and the env vars that expose them:

| Secret (K8s)                    | Env var                          | Used for                      |
|---------------------------------|----------------------------------|-------------------------------|
| `postgres.appSecretName`        | `DB_USERNAME`, `DB_PASSWORD`     | PostgreSQL app credentials    |
| `postgres.integrationSecretName`| `DB_HOST`, `DB_PORT`             | PostgreSQL host/port          |
| `kafka.secretName`              | `KAFKA_USER_KEYSTORE_CERTIFICATE`, `KAFKA_USER_KEYSTORE_KEY`, `KAFKA_CLUSTER_TRUSTSTORE` | Kafka mTLS |
| `s3.bucketName` (secretRef)     | `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY` | S3/Ceph credentials |

## Testing Conventions

### Unit Tests (`src/test/java/`, `*Test.java`)

- JUnit 5 + Mockito. No Spring context loaded.
- Annotate with `@ExtendWith(MockitoExtension.class)`.
- Use `@Mock` for dependencies, `@Spy` for real instances needing partial mocking,
  `@InjectMocks` for the class under test.
- Structure test bodies with `// given / // when / // then` inline comments.
- Use **AssertJ** (`assertThat(...)`) for assertions; use `verify(...)` for interaction checks.
- Use `ArgumentCaptor` to assert on captured arguments.
- Inject `@Value` fields via `ReflectionTestUtils.setField(service, "fieldName", value)`.

### Integration Tests (`src/it/java/`, `*IT.java`)

- Extend `BaseIT` (`@SpringBootTest`, `@AutoConfigureMockMvc`, `@ActiveProfiles("test")`).
- H2 in-memory DB (PostgreSQL-compatible mode); schema via `create-drop`.
- `@EmbeddedKafka` on fixed port 9092.
- WireMock servers: BPMS port 8090, form-validation port 8088, remote-file-repo port 8091,
  opa-agent port 8181 — injected via `@Qualifier`.
- S3 replaced by `TestS3ObjectCephService` (in-memory map).
- `TestBeansConfig` provides `@Primary` mocks for `DocumentFacade`, `InternalApiDocumentService`,
  `DigitalDocumentStorageService`.
- Use `MockMvc` for HTTP assertions: `mockMvc.perform(...).andExpect(status().isOk())`.
- Reset mocks in `@AfterEach` via `reset(mockTarget)`.
- Obtain the real service under a proxy with `AopTestUtils.getTargetObject(bean)`.

### Test Method Naming

```
methodName_shouldDoSomething_whenCondition
```

Examples:
- `upload_shouldReturnDocumentId_whenValidRequest()`
- `download_shouldThrowAccessDenied_whenOpaRejects()`
- `cleanDocuments_shouldSkip_whenLockNotAcquired()`

### Coverage Exclusions

`dto/**`, `config/**`, `wrapper/**`, `CephInternalApiDocumentService`, main application class.

## OpenAPI Generation

`openapi/swagger.yml` is generated automatically during `mvn verify` via
`springdoc-openapi-maven-plugin`. It boots `TestApp` (a minimal `@SpringBootApplication` with
only controllers and test mocks) and fetches `/v3/api-docs.yaml`.

Do not edit `openapi/swagger.yml` manually — it is regenerated on every build.
