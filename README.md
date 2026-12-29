# Applicant Tracking System

Kiến trúc **3 service**, mỗi service một database. Phần nghiệp vụ tuyển dụng (job, candidate, interview, offer,
reporting) nằm chung trong `core-service`, tổ chức theo kiểu **DDD modular monolith**: mỗi module giữ riêng 4 tầng và chỉ gọi
module khác qua interface trong `ats-contracts` (gọi trong cùng tiến trình). Khi cần scale, tách một module ra
service riêng bằng cách thay bean cài đặt interface đó bằng HTTP client; code nghiệp vụ không phải sửa.

Các service nói chuyện với nhau qua API nội bộ (`/internal/**`) và sự kiện trên Kafka, xem
[Giao tiếp giữa các service](#giao-tiếp-giữa-các-service).

Stack: Java 21, Spring Boot 4.1, MyBatis, Flyway, PostgreSQL, Kafka, Redis, Spring Security, Spring Cloud Gateway,
OpenFeign, Resilience4j.

## Cấu trúc

```
applicant-tracking-system/
├── pom.xml                    # parent (packaging pom), khai báo các module
├── libs/
│   ├── ats-common/            # com.ats.shared: exception, ApiResponse, GlobalExceptionHandler, CurrentUser,
│   │                          # @RequiresPermission, MyBatis type handler, clock, async; ats-common.yaml (cấu hình chung)
│   └── ats-contracts/         # thứ các service công bố cho nhau: interface contract + DTO + event
│                              #   JobDirectory, SkillCatalog (job) · ApplicationDirectory (candidate)
│                              #   InterviewDirectory (interview) · DepartmentDirectory, UserAccountContract (identity)
│                              #   ApplicationSubmitted/StatusChanged/CandidateTransferred, InterviewScheduled/Cancelled, SlaAlertRaised,
│                              #   OfferApprovalRequested/ApprovalCompleted/Sent/Closed,
│                              #   PasswordResetRequested, EmailVerificationRequested (chỉ trong identity)
├── services/
│   ├── api-gateway/           # :8080  Spring Cloud Gateway: định tuyến, rate limit, HTTPS; không có nghiệp vụ
│   ├── identity-service/      # :8081  auth + user + organization   DB ats_identity
│   ├── core-service/          # :8082  modular monolith, DB ats_core, gồm các module:
│   │                          #   job (job, skill, Career Site) · candidate (candidate, CV, pipeline)
│   │                          #   interview (interview, mẫu Interview Notes) · offer (offer, duyệt offer)
│   │                          #   sla (giới hạn thời gian từng vòng) ·
│   │                          #   privacy (dữ liệu cá nhân) · matching (điểm phù hợp) · reporting (báo cáo)
│   └── notification-service/  # :8083  email, mẫu email, email log   DB ats_notification
├── tests/system-tests/        # test luồng xuyên 3 service, chạy trên docker compose
└── infras/                    # postgres (tạo 3 database), prometheus, grafana
```

Mỗi service vẫn chia 4 tầng `api → application → domain ← infrastructure`, package giữ nguyên như monolith
(`com.ats.job...`), mỗi service có `XxxServiceApplication` ở package `com.ats`.

### Dữ liệu

- Database-per-service: migration Flyway nằm trong service sở hữu bảng (`services/*/src/main/resources/db/migration`).
- Trong `core-service` các module dùng chung database `ats_core` nhưng vẫn không có khoá ngoại giữa bảng của các
  module, để sau này tách module ra service riêng không phải sửa schema.
- Đã bỏ khoá ngoại trỏ sang bảng của service khác (`applications.job_id`, `interviews.application_id`,
  `email_logs.application_id`, các cột `*_user_id`, `department_id`...). Cột id vẫn giữ, chỉ không còn FK.
- Báo cáo trước đây `JOIN jobs`; giờ `MyBatisReportingReadQuery` lấy job qua `JobDirectory` rồi lọc theo phòng ban.
- `JobApplicationCounter` (job cần đếm số đơn) do module candidate cài đặt (`JobApplicationCounterService`).

## Chạy

```powershell
# build + test toàn bộ
mvn clean install

# toàn bộ hệ thống: PostgreSQL (tự tạo 3 database), Kafka, Redis, 3 service, gateway, Mailpit
docker compose up -d --build

# thêm Prometheus (:9090) và Grafana (:3001, admin/admin)
docker compose --profile monitoring up -d --build

# chạy 1 service từ IDE / Maven (cần PostgreSQL ở localhost:5432, Kafka ở localhost:9092 và Redis ở localhost:6379)
docker compose up -d db kafka redis mailpit
mvn -pl services/identity-service spring-boot:run -Dspring-boot.run.profiles=local

# gateway từ IDE: trỏ sẵn tới :8081, :8082, :8083
mvn -pl services/api-gateway spring-boot:run
```

| Địa chỉ | Là gì |
|---|---|
| http://localhost:8080 | API qua gateway: một địa chỉ cho mọi `/api/v1/...` |
| http://localhost:8025 | Mailpit: mọi email hệ thống gửi, bấm được link trong email |
| :8081, :8082, :8083 | identity, core, notification trực tiếp, để debug |

Muốn gửi email thật thì điền `SPRING_MAIL_*` trong `.env` (xem `.env.example`); để trống `SPRING_MAIL_HOST` thì email vào
Mailpit. Chạy service từ IDE thì mặc định không gửi email (chỉ ghi log `SKIPPED`), bật bằng `ATS_MAIL_ENABLED=true`,
`SPRING_MAIL_HOST=localhost` và mở thêm cổng SMTP của Mailpit.

## Giao tiếp giữa các service

- **API nội bộ**: interface trong `ats-contracts` được service sở hữu mở ở `/internal/**`, service khác gọi qua OpenFeign
  (`IdentityApi`, `CoreApi`, `NotificationApi`, là các `@FeignClient`). Lỗi 404, 403, 409 thành lại exception tương ứng. Gateway
  không cho gọi `/internal/**` từ ngoài.
- **Header tự truyền** (`com.ats.shared.feign`, các `RequestInterceptor`): `X-Internal-Token` (service nào được gọi),
  `X-Correlation-Id` (log cùng một id qua mọi service) và `Authorization` của người dùng, để nhật ký thay đổi ở service nhận ghi
  đúng người thao tác. Token này không cho thêm quyền; việc chạy nền và event thì không có người dùng nên không gửi.
- **Circuit breaker** (Resilience4j, `InternalHttpClient`): mỗi service được gọi có một breaker. Từ 10 lần gọi trở lên mà quá nửa
  lỗi (không trả lời hoặc 5xx), hoặc 80% chậm hơn 5 giây, thì breaker mở: 10 giây tiếp theo trả 503 ngay, không chờ timeout,
  rồi cho 3 lần gọi thử. Lỗi 404, 403, 409 không tính. Trong lúc identity-service hỏng, danh sách và báo cáo dùng tên phòng ban
  biết gần nhất. Ngưỡng nằm ở `resilience4j.circuitbreaker` trong `ats-common.yaml`; Prometheus báo khi breaker mở quá 1 phút.
- **Sự kiện** (SRS 5.3.2, BRULE-30): event có `implements IntegrationEvent` được lưu vào `outbox_events` trong cùng transaction
  với thay đổi mà nó báo, rồi `EventRelay` gửi sang topic `ats.events` theo thứ tự. Service nhận ghi `processed_events` cùng
  transaction với việc nó làm, nên nhận lại cũng không làm hai lần. Lỗi 3 lần (sau 5 và 30 giây) thì sang
  `ats.events.failed`; Admin xem, chạy lại hoặc bỏ qua ở `/api/v1/failed-events` (UC-04.10).
- Event chỉ chứa mã và trạng thái: tên, lương, link được lấy qua API nội bộ lúc soạn email. Email có link (reset mật khẩu, xác
  minh email) không đi qua Kafka: identity gọi thẳng `/internal/account-emails`.
- Email được ghi cùng transaction với event rồi mới gửi; lỗi thì thử lại sau 1, 5, 15 phút (BRULE-15), soạn lại từ event
  nên link và giờ hẹn luôn là mới nhất, việc không còn đúng nữa (đã hủy lịch) thì bỏ. Hỏng hẳn thì Admin có thông báo trong app.
- Thêm event mới: tạo record `implements IntegrationEvent` trong `ats-contracts`, publish trong transaction, rồi thêm
  `EventHandler` ở service nhận (ở notification: một dòng `on(...)` trong `NotificationPlanner`).
- **Truy vết** (NFR-QA-11): gateway đặt `X-Correlation-Id`, id này nằm trong log của mọi service xử lý request và event của nó.
  Grafana có số event chưa gửi, tuổi event cũ nhất, event lỗi; Prometheus báo khi event cũ nhất quá 5 phút.
- **Gateway** (`services/api-gateway`, Spring Cloud Gateway) là cửa duy nhất, không có nghiệp vụ và database. Route nằm trong
  `application.yaml` của nó; `/internal/**` và `/actuator/**` không có route nên bên ngoài nhận 404. Gateway ghi địa chỉ thật của
  người gọi vào `X-Forwarded-For`, bỏ giá trị người gọi tự gửi.
- **Rate limit** (`RequestRateLimiter`, Token Bucket trên Redis, chỉ ở các route dễ bị lạm dụng):

  | Gọi gì | Giới hạn | Tính theo |
  |---|---|---|
  | Nộp đơn `POST /api/v1/public/jobs/{id}/applications` | 5 lần liền, sau đó 12 giây một lần (`ATS_APPLICATIONS_PER_MINUTE`) | user đã đăng nhập, không thì IP |
  | Nộp đơn kèm `X-API-Key` của đối tác (`ATS_PARTNER_API_KEYS`) | 60 mỗi phút (`ATS_PARTNER_APPLICATIONS_PER_MINUTE`) | đối tác |
  | Các link một lần trong email (NFR-SEC-09) | 10 mỗi phút, link không bao giờ hiện trong log | IP |

  `KeyResolver` nằm ở `RateLimitKeys`: token hoặc API key giả bị bỏ qua và tính theo IP. Quá giới hạn thì nhận 429 với header
  `Retry-After`, `X-RateLimit-*` và body `{"result":"NG","code":429,"message":"...","data":{"retryAfterSeconds":9}}`. Redis hỏng
  thì request vẫn đi qua, chỉ mất giới hạn. Có proxy riêng đứng trước gateway thì đặt `ATS_TRUSTED_PROXIES` bằng số proxy.

- **Tài liệu API** (OpenAPI) tự sinh từ controller: `http://localhost:8080/swagger-ui/index.html`, chọn service ở góc trên, bấm
  Authorize rồi dán `accessToken`. Đặt `ATS_API_DOCS_ENABLED=false` khi chạy công khai.
- **Log JSON**: `ATS_LOG_FORMAT=ecs` để gửi vào hệ thống gom log (NFR-QA-04).
- **HTTPS** (NFR-SEC-06): đặt chứng chỉ vào `infras/gateway/certs/` rồi
  `docker compose -f docker-compose.yml -f docker-compose.tls.yml up -d --build`. HTTP tự chuyển sang HTTPS, HSTS 1 năm.
- **Sao lưu** (NFR-SAFE-01): `docker compose --profile backup up -d` dump cả ba database và file tải lên lúc 01:00 mỗi đêm vào
  `./backups`, giữ 30 ngày. Cách phục hồi ghi ở đầu `infras/postgres/backup.sh`. Phục hồi tới một thời điểm bất kỳ
  (point-in-time) cần bật WAL archiving ở máy chủ PostgreSQL thật, chưa có trong compose.
- **Tìm ứng viên nhanh** (NFR-PERF-06): chỉ mục trigram trong `db/postgresql/V021`. Thư mục `db/{vendor}` chỉ chạy trên đúng loại
  database đó, nên test dùng H2 bỏ qua.

## Xác thực

`identity-service` phát access token (JWT HS256, `ATS_JWT_SECRET`) và refresh token.
Spring Security (`shared.security.SecurityConfiguration`) chạy `JwtAuthenticationFilter` cho mọi `/api/**` trừ
`ats.security.public-paths`. Token chỉ cho biết người gọi là ai; vai trò và quyền được đọc lại ở mỗi request, nên role ghi
trong token không còn được dùng để phân quyền. Controller nhận `CurrentUser` làm tham số.

Quyền của tài khoản:
- Bảng `permissions` và `role_permissions` trong `ats_identity` (migration `V017`) là nguồn duy nhất.
- Mỗi service đọc Redis `ats:auth:grants:{userId}`. Chưa có thì `identity-service` đọc database, service khác gọi
  `/internal/users/{id}/grants`, rồi lưu vào Redis trong `ATS_GRANTS_TTL` (10 phút).
- Đổi role, đổi trạng thái, xoá tài khoản sẽ xoá cache, nên có hiệu lực từ request kế tiếp ở cả 3 service. Tài khoản không
  còn `ACTIVE` nhận 401 dù token chưa hết hạn. Sửa thẳng `role_permissions` trong database thì chờ tối đa `ATS_GRANTS_TTL`.
- Redis hỏng: `/api/**` cần đăng nhập trả 503; các đường dẫn public vẫn chạy.

Phân quyền 2 lớp:
- Theo màn hình: `@RequiresPermission(Permissions.X)` trên controller (theo bảng Screen Authorization của SRS) → 403.
  Endpoint không public mà thiếu annotation thì service không khởi động. Quyền mới: thêm hằng số vào `Permissions` và thêm
  migration ở `identity-service`.
- Theo dữ liệu, trong use case: recruiter chỉ thấy/sửa job được giao và ứng viên của các job đó hoặc do mình import
  (BRULE-01); hiring manager chỉ duyệt job mình phụ trách (BRULE-05/11); admin thấy tất cả.

## API chính

| Method | Path | Ai dùng |
|---|---|---|
| POST | `/api/v1/candidates/{id}/cvs/{cvId}/link` (link xem CV 15 phút, mở `/api/v1/public/cv-files/{token}`) | Recruiter, HM, Admin |
| POST | `/api/v1/public/job-alerts` `{email, keyword, departmentId, location}` ("Get Notified When Jobs Open") | Công khai |
| GET/POST/DELETE | `/api/v1/public/job-alerts/{token}`, `/{token}/confirm` | Công khai (link trong email) |
| GET/POST/PUT/DELETE | `/api/v1/recruitment-costs?from=&to=`, `/{id}` `{date, amount, source, jobId, description}` | Admin; recruiter với job của mình |
| GET | `/api/v1/audit-logs?entityType=&entityId=&action=&userId=&from=&to=&page=&size=` (from, to: ngày giờ VN, tính cả hai) | Admin |
| GET | `/api/v1/public/jobs?keyword=&departmentId=&location=&employmentType=&sort=MOST_RECENT&page=&size=` | Công khai |
| GET | `/api/v1/public/jobs/{id}`, `/api/v1/public/jobs/filters` | Công khai |
| POST | `/api/v1/public/jobs/{id}/applications` (multipart: fullName, email, phone, cv, coverLetter, source, referralCode, utm*, privacyConsent bắt buộc, privacyNoticeVersion, talentPoolConsent) | Công khai |
| GET/POST | `/api/v1/jobs`, `/api/v1/jobs/stats`, `/api/v1/jobs/{id}` (GET/PUT/DELETE) | Recruiter, Admin (HM xem) |
| POST | `/api/v1/jobs/{id}/submit` `publish` `unpublish` `close` `reopen`, `/api/v1/jobs/bulk-actions` | Recruiter, Admin |
| POST | `/api/v1/jobs/{id}/approve`, `/api/v1/jobs/{id}/reject` | Hiring Manager của job |
| GET/POST | `/api/v1/skills`, PUT `/{id}/alternative-names` `{names}` | Đọc: nội bộ; tạo, sửa tên khác: Admin |
| GET | `/api/v1/jobs/{id}/ranked-applications?page=&size=` (đơn xếp theo điểm phù hợp, kèm giải thích) | Recruiter của job, Admin |
| GET/POST | `/api/v1/jobs/{id}/past-candidates`, POST `/invitations` `{candidateIds, confirmed}` | Recruiter của job, Admin |
| GET | `/internal/job-invitations/{id}/email` | notification-service (`X-Internal-Token`) |
| GET | `/api/v1/candidates?keyword=&skillIds=&jobId=&source=&parseStatus=&duplicate=` | Recruiter, Admin |
| GET/PUT | `/api/v1/candidates/{id}` | Recruiter, Admin (HM xem) |
| POST | `/api/v1/candidates/import` (multipart `files`, `candidatesAgreed=true`, `jobId` tuỳ chọn) | Recruiter, Admin |
| GET/POST | `/api/v1/candidates/{id}/cvs/{cvId}/file`, `.../parse` | Recruiter, Admin (HM tải) |
| GET | `/api/v1/applications?jobId=`, `/api/v1/applications/{id}` (lịch sử chuyển trạng thái, ghi chú, nút được phép) | Recruiter/HM của job, Admin |
| POST | `/api/v1/applications/{id}/move` `{toStatus, note}` — kéo thả Kanban, sàng lọc CV, vòng phỏng vấn | Recruiter, Admin |
| POST | `/api/v1/applications/{id}/transfer` `{targetJobId, note}`, `/{id}/reopen`, `/{id}/offer-outcome` `{accepted}` | Recruiter, Admin |
| POST | `/api/v1/applications/{id}/hm-decision` `{decision: APPROVE\|REJECT, teamId, comment}` | Hiring Manager của job |
| GET/POST | `/api/v1/applications/{id}/notes` | Recruiter/HM của job, Admin |
| GET | `/api/v1/applications/assignments?jobId=` (ứng viên đã được HM duyệt và team nhận) | Recruiter, Admin, HM |
| GET | `/api/v1/pipeline/board?jobId=`, `/api/v1/pipeline/stages` | Recruiter/HM của job, Admin |
| PUT | `/api/v1/pipeline/stages/{id}` `{name, order, color}` | Admin |
| GET | `/api/v1/interviews?jobId=&applicationId=&round=&status=&result=&from=&to=&sort=` | Recruiter/HM của job, Admin |
| POST | `/api/v1/interviews` (lên lịch 1 hoặc nhiều ứng viên), PUT `/{id}`, POST `/{id}/cancel` | Recruiter của job, Admin |
| POST | `/api/v1/interviews/{id}/notes` (multipart `file` .xlsx), GET `/{id}/notes/file` | Recruiter của job, Admin (HM tải) |
| GET/POST | `/api/v1/applications/{id}/offers`, GET `/offers/form`, POST `/offers/required-approvals` `{baseSalary, currency}` | Recruiter của job (GET danh sách: cả người duyệt) |
| GET/PUT | `/api/v1/offers/{id}`, POST `/{id}/submit`, `/{id}/send`, `/{id}/revise`, `/{id}/withdraw` `{reason, closeApplication}` | Recruiter của job (GET: cả người duyệt) |
| GET | `/api/v1/offers/pending-approvals`, POST `/api/v1/offers/{id}/decision` `{decision: APPROVE\|REJECT, comment}` | Hiring Manager duyệt offer |
| GET/POST | `/api/v1/public/offers/{token}` `{accepted, reason}` | Ứng viên qua link email |
| GET/POST | `/api/v1/public/offer-approvals/{token}` `{decision: APPROVE\|REJECT, comment}` | Người duyệt qua link email |
| GET/PUT | `/api/v1/offer-policy` `{hrDirectorEmail, defaultValidityDays, limits}` | Admin |
| POST | `/internal/offers/{id}/candidate-email`, `/internal/offers/{id}/approvals/{approvalId}/email` | notification-service (`X-Internal-Token`) |
| GET/POST | `/api/v1/interview-slots?jobId=&round=&status=`, POST `/preview`, POST `/{id}/cancel` | Recruiter của job, Admin |
| GET/POST | `/api/v1/interview-invitations?jobId=&round=` `{jobId, round, applicationIds}` | Recruiter của job, Admin |
| GET/POST | `/api/v1/public/interview-bookings/{token}` `{slotId}`, POST `/none-suitable` | Ứng viên qua link email |
| POST | `/internal/interview-invitations/{id}/email` | notification-service (`X-Internal-Token`) |
| GET | `/api/v1/overdue-applications?page=&size=`, `/alerts` | Recruiter, Hiring Manager, Admin (theo job được giao) |
| GET/PUT | `/api/v1/stage-time-limits` | Admin |
| GET | `/internal/sla-alerts/{id}/email` | notification-service (`X-Internal-Token`) |
| GET | `/api/v1/public/privacy-notice` | Công khai |
| POST | `/api/v1/public/personal-data/links` `{email}` | Công khai (gửi link về email) |
| GET/POST | `/api/v1/public/personal-data/{token}`, POST `/export` (ZIP), `/withdraw-talent-pool`, `/erase` | Ứng viên qua link email |
| GET/POST | `/api/v1/privacy/requests?all=`, POST `/{id}/retry`, `/close`, `/refuse` `{reason}` | Admin |
| GET/PUT/POST | `/api/v1/privacy/settings`, `/api/v1/privacy/notices` | Admin |
| GET/POST | `/internal/privacy-links/{id}/email`, `/internal/privacy-requests/{id}`, `/last-email`, `/last-email/sent` | notification-service, identity-service (`X-Internal-Token`) |
| GET/POST/PUT | `/api/v1/interview-templates`, GET `/{id}/file` | Đọc/tải: Recruiter; tạo/sửa: Admin |
| GET | `/api/v1/notifications?unreadOnly=&page=&size=`, `/unread-count`, POST `/{id}/read`, `/read-all` | Thông báo của người đang đăng nhập (Admin, Recruiter, HM) |
| GET | `/api/v1/failed-events?page=&size=`, POST `/replay` `{ids}`, `/{id}/dismiss` `{reason}` | Admin |
| POST | `/api/v1/notifications/interview-results` `{interviewIds}`, `/decisions` `{applicationIds, decision, message}` | Recruiter của job, Admin |
| POST | `/api/v1/notifications/hm-profile-share` `{applicationId, message}` | Recruiter của job, Admin |
| GET/POST | `/api/v1/public/hm-actions/{token}` `{decision: APPROVE\|REJECT, comment}` | HM qua link email (không cần đăng nhập) |
| GET/PUT | `/api/v1/email-templates`, `/{type}`, POST `/{type}/preview` | Đọc/xem trước: Recruiter; sửa: Admin |
| GET | `/api/v1/email-logs?applicationId=&type=&status=`, GET `/{id}`, POST `/{id}/retry` | Admin (Recruiter/HM: theo `applicationId`) |
| POST | `/api/v1/auth/register`, `/login`, `/password/forgot`, `/password/reset`, `/email/verify` | Công khai (ứng viên) |
| GET | `/api/v1/auth/linkedin/authorize`, `/api/v1/auth/linkedin/callback` | Công khai (ứng viên) |
| POST | `/api/v1/auth/me/email-verification` (gửi lại link xác minh) | Candidate |
| GET | `/api/v1/me/applications` | Candidate (email đã xác minh) |
| GET | `/api/v1/reports/pipeline`, `/sources?groupBy=SOURCE\|MEDIUM\|CAMPAIGN`, `/export?format=XLSX\|CSV\|PDF` (lọc `jobId`, `departmentId`, `from`, `to`) | Recruiter/HM (job của mình), Admin |
| GET | `/api/v1/users?role=HIRING_MANAGER&status=ACTIVE` | Admin, Recruiter |

Luồng job: `DRAFT` → submit → `PENDING_APPROVAL` (nếu cần duyệt) → HM approve → `DRAFT` sẵn sàng publish →
`PUBLISHED` → `CLOSED` (thủ công hoặc tự động 23:59 ngày hạn chót, giờ Việt Nam) → reopen → `DRAFT`.

CV: PDF/DOCX tối đa 5 MB (kiểm tra cả chữ ký file). File lưu ở `ATS_CV_DIRECTORY` (Docker: volume `cv-data`).
Sau khi lưu, CV được parse ở nền: họ tên, email, SĐT, kỹ năng (khớp với danh mục skill), học vấn, kinh nghiệm
(tiêu đề tiếng Anh hoặc tiếng Việt). Thiếu trường chính → `PARTIAL`; không đọc được → `FAILED`. CV còn `PENDING` quá
5 phút (ví dụ service bị restart giữa chừng) được một job nền parse lại (`ats.cvs.resume-parsing-cron`).
Việc parse chạy trong **bulkhead** riêng (Resilience4j `ThreadPoolBulkhead` tên `cv-parsing`): tối đa 2 CV cùng lúc, 200 CV xếp hàng,
nên CV nặng không chiếm thread của việc nền khác và không giữ quá 2 kết nối database. Hàng đợi đầy thì upload vẫn thành công, CV
giữ `PENDING` và được job nền ở trên đưa vào sau.

Phân quyền dữ liệu (BRULE-01): recruiter/HM chỉ thấy đơn và CV thuộc job của mình, CV do mình import và CV chưa gắn với
đơn nào, kể cả khi ứng viên còn nộp vào job của người khác. Admin thấy tất cả.

### Pipeline tuyển dụng (BRULE-12)

```
NEW → CV_SCREENING → CV_PASSED → TECHNICAL_INTERVIEW → TECH_PASSED → HM_INTERVIEW → OFFERED → HIRED
                                                                                           ↘ OFFER_DECLINED
CV_SCREENING / TECHNICAL_INTERVIEW / HM_INTERVIEW → REJECTED     OFFERED → REJECTED (công ty rút offer)
NEW / CV_SCREENING → TRANSFERRED (sang job khác)
```

- Không được nhảy cóc (409 `APPLICATION_R3`, kèm danh sách `allowed`). `REJECTED` / `OFFER_DECLINED` chỉ quay lại
  bằng **Reopen** (về đúng trạng thái trước đó).
- `OFFERED` chỉ đạt được qua quyết định của Hiring Manager của job (BRULE-05): duyệt bắt buộc chọn team
  (một `department`), từ chối bắt buộc có lý do. Ở `HM_INTERVIEW` recruiter/admin không kéo thẻ sang `REJECTED` được
  (`APPLICATION_R10`).
- Reopen đơn `OFFER_DECLINED` thì về `OFFERED` và giữ quyết định, team mà HM đã chọn.
- Ghi chú đánh giá có loại `PRE_SCREEN` (mặc định) hoặc `INTERVIEW`, tối đa 2.000 ký tự.
- Transfer (BRULE-04) chỉ trong Round 1 (`NEW`, `CV_SCREENING`) hoặc khi bị loại ở Round 1: đơn cũ thành
  `TRANSFERRED`, job đích có đơn `NEW` mới trỏ về đơn cũ (`transferredFromId`). Job đích phải đang nhận đơn và
  ứng viên chưa nộp vào đó.
- Mọi lần đổi trạng thái được ghi vào `stage_transitions` (ai, lúc nào, từ → đến, ghi chú) và phát
  `ApplicationStatusChangedEvent` sau commit.
- Giới hạn số chỗ tuyển (BRULE-18): gửi offer thì giữ một chỗ của job (`jobs.reserved_count`), ứng viên nhận thì chỗ đó
  thành `jobs.hired_count`; từ chối, rút hoặc hết hạn thì trả lại chỗ. Hết chỗ thì gửi offer trả 409 `JOB_R9`, tuyển
  đủ thì job tự đóng. Không giảm được `positionsCount` xuống dưới số đã tuyển cộng số đang giữ (`JOB_R10`).
- Job và đơn có cột `version` (optimistic locking): lưu đè lên bản đã bị người khác sửa thì trả 409. Khi sửa job, gửi
  lại `version` đã nhận được lúc mở form.
- Trạng thái là cố định theo BRULE-12; Admin chỉ đổi tên, thứ tự, màu cột Kanban (`pipeline_stages`).

### Phỏng vấn (UC-02.11 – 02.15, UC-04.6)

- Admin upload mẫu Interview Notes (.xlsx, ≤ 5 MB). Mẫu phải có đủ nhãn: `Interviewer Name`, `Interview Date`,
  `Result`, `Evaluation Score`, `Comments` (nhãn tiếng Việt và ghi chú trong ngoặc như `Result (Pass/Fail):` đều
  được nhận). Giá trị nằm ở ô bên phải nhãn hoặc ô ngay dưới (dạng bảng). Nhãn `Application ID` là tuỳ chọn; nếu
  có thì phải khớp đơn ứng tuyển.
- Lên lịch vòng kỹ thuật (1 hoặc nhiều ứng viên): đơn phải ở `CV_PASSED` → tự chuyển `TECHNICAL_INTERVIEW`.
  Người phỏng vấn không có tài khoản (BRULE-02), chỉ cần tên và email; mẫu Excel mặc định là mẫu active mới nhất.
- Import file kết quả (BRULE-03): sai mẫu → 400 `INTERVIEW_R5` kèm danh sách lỗi từng trường; đúng → interview
  `COMPLETED` với Pass/Fail, điểm 1–10, nhận xét, và thẻ tự chuyển: Pass → `TECH_PASSED`, Fail → `REJECTED`. Import lại
  file đã sửa thì thay nhận xét/điểm; muốn đổi ngược kết quả thì phải Reopen đơn bị loại trước (`INTERVIEW_R13`).
- Một người phỏng vấn (theo email, không phân biệt hoa thường) không bị xếp hai buổi trùng giờ, tính trên mọi job và mọi
  vòng (BRULE-21) → 409 `INTERVIEW_R12`. Thông báo không nói buổi kia thuộc job nào (BRULE-01).
- Không kéo thẻ vào `TECHNICAL_INTERVIEW`, `TECH_PASSED`, `HM_INTERVIEW` được (409 `APPLICATION_R11`): phải lên lịch
  phỏng vấn hoặc import kết quả.
- Lên lịch vòng HM: đơn phải ở `TECH_PASSED` → tự chuyển `HM_INTERVIEW`; mặc định là HM của job. Quyết định của HM
  (duyệt/từ chối) tự đánh dấu buổi phỏng vấn HM là `COMPLETED` (PASS/FAIL).
- Đơn bị loại hoặc chuyển job → các buổi phỏng vấn còn mở tự huỷ. File lưu ở `ATS_INTERVIEW_DIRECTORY`.

### Ứng viên tự chọn lịch (UC-02.21, UC-01.13)

- Recruiter chọn khoảng ngày (tối đa 30 ngày), khung giờ, độ dài và nghỉ giữa các buổi → xem trước (giờ bận chỉ ghi
  "interviewer is busy", cuối tuần mặc định không chọn) → mở các khung giờ. Có một giờ vừa bị bận thì không lưu giờ nào.
- Khung giờ đang mở và buổi phỏng vấn của cùng một người không bao giờ chồng nhau (BRULE-21), kể cả khi lên lịch tay.
- Thư mời (BRULE-22) có hạn 7 ngày; mời lại thì link cũ hết tác dụng. Ứng viên chọn giờ bắt đầu sau ít nhất 4 tiếng:
  khung giờ, buổi phỏng vấn và thẻ Kanban đổi trong cùng một transaction. Hai người chọn cùng lúc thì một người nhận 409
  `SLOT_R1`.
- Đổi lịch một lần, trước giờ phỏng vấn ít nhất 24 tiếng (`SLOT_R4`), với cùng người phỏng vấn. Đổi không được thì lịch cũ
  giữ nguyên. Khung giờ cũ mở lại cho người khác; nếu recruiter đổi hoặc huỷ thì khung giờ đó đóng luôn.
- Nhắc trước 24 giờ và 2 giờ (`ats.interviews.reminder-cron`), mỗi lần nhắc chỉ một lần dù chạy nhiều instance.

### Offer (UC-02.18 – 02.20, UC-03.8, UC-01.12, UC-04.7)

```
DRAFT → PENDING_APPROVAL → APPROVED → SENT → ACCEPTED / DECLINED / EXPIRED
  ↑___ bị từ chối ___|          DRAFT / APPROVED / SENT → WITHDRAWN
```

- Đơn phải ở `OFFERED`. Mỗi đơn chỉ có một offer đang mở (BRULE-16, `OFFER_R2`). Bản nháp được thiếu trường, khi gửi duyệt
  mới bắt buộc đủ. Đã gửi duyệt thì không sửa được; **Revise** rút bản cũ và tạo version mới cùng nội dung, phải duyệt lại.
- Người duyệt (BRULE-17) chốt lúc gửi duyệt: cấp 1 là Hiring Manager của job; cấp 2 là HR Director khi lương vượt mức tối đa
  của job, khác loại tiền với job, hoặc job không có mức tối đa mà lương vượt hạn mức trong `offer-policy` (hay chưa đặt
  hạn mức). HR Director không có tài khoản, chỉ duyệt qua link. Từ chối phải có lý do và offer về `DRAFT`.
- Offer hết hạn lúc 23:59:59 (giờ Việt Nam) sau 1–14 ngày kể từ ngày gửi (BRULE-19), job nền chạy mỗi phút
  (`ats.offers.expiry-cron`). Đơn vẫn ở `OFFERED`. Người duyệt chưa trả lời sau 2 ngày làm việc thì được nhắc một lần
  (`ats.offers.reminder-cron`).
- `HIRED` cần một offer đã gửi và còn hạn (`OFFER_R10`), dù ứng viên tự trả lời hay recruiter ghi nhận. Ứng viên từ chối thì
  offer đang mở cũng đóng theo.
- Muốn loại ứng viên ở `OFFERED` thì rút offer với `closeApplication` và lý do (`APPLICATION_R12` nếu kéo thẻ).
- Link (BRULE-20) chỉ lưu hash của token; mở link (GET) không đổi gì, trả lời bằng POST. Link hết tác dụng khi offer đổi
  trạng thái (`OFFER_R5`).
- Lương chỉ recruiter của job, người duyệt và ứng viên xem được (NFR-SEC-10), Admin cũng nhận 403. Event không chứa lương
 hay token: notification-service gọi API nội bộ để lấy nội dung email kèm link mới.

### Giới hạn thời gian từng vòng (UC-02.24, UC-04.8, BRULE-25)

- Vào mỗi vòng là một đồng hồ mới (`sla_clocks`), tính theo giờ làm việc: mặc định thứ 2 đến thứ 6, 08:30–12:00 và
  13:00–17:30 (GMT+7), trừ ngày lễ. Hạn được tính sẵn lúc vào vòng; Admin đổi cài đặt sau đó thì hạn cũ giữ nguyên.
- Hai vòng phỏng vấn tính từ lúc buổi phỏng vấn kết thúc: đổi lịch thì hạn dời theo, huỷ lịch thì tính từ lúc huỷ.
- Cảnh báo ở 80% và 100% cho người phụ trách, 8 giờ làm việc sau đó cho người được báo tiếp (Hiring Manager, hoặc HR Director
  chỉ qua email, địa chỉ lấy từ chính sách duyệt offer). Kiểm tra mỗi 5 phút (`ats.sla.alert-cron`), mỗi mức một lần cho mỗi
  lượt vào vòng dù chạy nhiều instance. Hệ thống ngừng một thời gian mà đã quá hạn thì bỏ qua mức 80%.
- Danh sách quá hạn gồm hồ sơ đã qua 80% thời gian, hạn sớm đứng trước; `minutesLeft` âm là đã trễ.
- Đơn có từ trước migration V013 chỉ có đồng hồ từ lần chuyển vòng tiếp theo.
- Ngày nghỉ trong lịch này cũng không được tự chọn khi xem trước khung giờ phỏng vấn.

### Điểm phù hợp và ứng viên cũ (UC-02.22, UC-02.23, BRULE-23, BRULE-24)

- Form job có thêm `preferredSkillIds` (kỹ năng nào trong `skillIds` là Preferred, còn lại là Required) và
  `minExperienceYears` (0–30, tuỳ chọn), sửa được cả khi job đang đăng.
- Điểm = 60 kỹ năng Required + 20 Preferred + 20 kinh nghiệm. Phần job không dùng thì chia trọng số cho các phần còn lại. Chỉ so kỹ
  năng và kinh nghiệm; mỗi điểm lưu cách tính và phiên bản công thức. Điểm chỉ để sắp xếp, không loại hay ẩn đơn nào.
- Tính ở nền sau khi parse CV, sửa hồ sơ, sửa yêu cầu của job (mọi đơn đang mở) hoặc mở lại đơn. Yêu cầu tính được ghi trong cùng
  transaction, nên service dừng giữa chừng thì job nền mỗi phút (`ats.matching.score-cron`) tính nốt.
- Kinh nghiệm đọc từ các khoảng thời gian trong mục kinh nghiệm của CV, khoảng trùng nhau chỉ tính một lần. Không đọc được thì điểm
  có `incomplete`; recruiter nhập `experienceYears` ở hồ sơ, số đã nhập không bị CV ghi đè. CV parse trước migration V015 chưa có số
  này: parse lại hoặc nhập tay.
- Tên khác của kỹ năng (ReactJS là React) được dùng cho các CV parse sau khi thêm.
- Ứng viên cũ: job đang đăng, trong phạm vi recruiter được xem, còn đồng ý lưu hồ sơ, có ít nhất một kỹ năng của job, chưa nộp job
  này và chưa từng được tuyển; lấy 20 người điểm cao nhất. Mời không tạo đơn. Đã được mời cho job khác trong 30 ngày → 409
  (`MATCHING_R3`), gửi lại với `confirmed=true` để vẫn mời.

### Nhận tin việc làm mới (SRS 3.2.1)

- Khách nhập email (và bộ lọc đang chọn), xác nhận bằng link trong email rồi mới nhận tin; không xác nhận thì xoá sau 48 giờ.
- Mỗi giờ (`ats.job-alerts.cron`) gửi một email gồm các job mới đăng khớp bộ lọc. Email nào cũng có link để dừng.
- Người yêu cầu xoá dữ liệu cá nhân cũng bị xoá khỏi danh sách này.

### Dữ liệu cá nhân (UC-01.14, UC-04.9, BRULE-26 – 29)

- **Form nộp đơn phải gửi `privacyConsent=true`**, nếu không nhận 400 (`PRIVACY_R1`); đồng ý lưu hồ sơ cho job khác
  (`talentPoolConsent`) là tuỳ chọn. Thông báo đổi phiên bản trong lúc điền form → 409 (`PRIVACY_R2`). Recruiter import CV
  phải xác nhận ứng viên đã đồng ý (`candidatesAgreed=true`).
- Ứng viên nhập email để nhận link (24 giờ, dùng cho một lựa chọn, chỉ lưu hash). Email lạ cũng nhận cùng câu trả lời.
- Xoá: đóng offer (trả lại chỗ tuyển) và đơn đang mở mà không gửi thư từ chối, xoá tên, liên hệ, kỹ năng, CV, ghi chú, nhận xét,
  file; giữ ngày, vòng và kết quả cho báo cáo. Yêu cầu chỉ `COMPLETED` khi cả ba service đã xác nhận; hỏi lại mỗi giờ, quá 24 giờ
  thì báo Admin một lần. Người đã được tuyển thì Admin đóng hoặc từ chối yêu cầu.
- Hết hạn lưu (chạy 02:00 mỗi đêm, `ats.privacy.retention-cron`): 30 ngày sau khi đơn cuối đóng, 12 tháng nếu đồng ý lưu hồ sơ.
  Thời hạn không bắt đầu trước lúc chạy migration V014, nên ứng viên cũ không bị xoá ngay đêm đầu.
- notification-service và identity-service nhận event `CandidateErasureRequested`, xoá phần của mình rồi báo lại bằng
  `CandidateErasureConfirmed`; đủ cả hai thì yêu cầu mới xong và ứng viên nhận email cuối.

### File tải lên (NFR-SEC-07, NFR-SEC-08, NFR-SAFE-02)

- CV và file phỏng vấn được mã hoá AES-256-GCM bằng `ATS_FILE_KEY` trước khi ghi ra đĩa. Mất khoá là không đọc lại được, nên phải
  cất một bản. File cũ chưa mã hoá vẫn đọc bình thường.
- Quét virus bằng ClamAV: `ATS_CLAMAV_HOST=clamav` trong `.env` rồi `docker compose --profile antivirus up -d` (tốn khoảng 1,5 GB
  RAM). Có virus thì 400 `FILE_R1`; đã bật mà ClamAV không trả lời thì từ chối file (503).
- File không gắn với bản ghi nào quá 12 giờ được dọn mỗi 6 giờ.
- Email, số điện thoại và nội dung CV trong database chưa mã hoá theo cột, vì hệ thống phải tìm kiếm và chống trùng theo chúng. Khi
  triển khai thật, đặt PostgreSQL trên ổ đĩa được mã hoá.

### Nhật ký thay đổi (SRS entity 18, UC-04.7, NFR-SEC-05)

- `AuditInterceptor` (ats-common) so dòng dữ liệu trước và sau mỗi INSERT/UPDATE/DELETE của các bảng khai trong
  `ats.audit.entities`, nên module không phải tự ghi. Thêm bảng mới thì chỉ cần khai trong `application.yaml`.
- core-service giữ nhật ký chung ở bảng `audit_logs`; identity và notification gửi sang bằng event `AuditRecorded`.
- Mỗi dòng có ai làm, IP, giờ, giá trị cũ và mới. Bảng về con người (`ats.audit.personal`) chỉ hiện trạng thái, số, ngày; tên, email,
  ghi chú hiện `(hidden)`, nên xoá ứng viên không cần sửa nhật ký. Request bị từ chối 403 cũng được ghi (`ACCESS_DENIED`).

### Đăng nhập của nhân viên (UC-00.1, UC-04.1)

- Admin tạo cấu hình ở `/api/v1/sso-configurations`: Keycloak, Azure AD hoặc Google, đều qua OpenID Connect. LDAP và Active
  Directory thì nối vào Keycloak (user federation). Khi lưu, hệ thống thử kết nối tới `issuerUri`; sai thì 400 `SSO_R4`.
- Client secret không lưu trong database. `clientSecretRef` là tên biến môi trường của identity-service, bắt đầu bằng
  `ATS_SSO_`, ví dụ `ATS_SSO_CLIENT_SECRET` trong `.env`.
- Luồng: `GET /api/v1/auth/sso/options` cho danh sách nút, trình duyệt mở `/api/v1/auth/sso/{id}/authorize`, nhà cung cấp trả về
  `<portal>/auth/sso/callback`, trang đó gọi `/api/v1/auth/sso/callback?code=&state=` (kèm cookie) để lấy token ATS.
- Hệ thống không tự tạo tài khoản nhân viên. Admin tạo trước với đúng email công ty (`POST /api/v1/users/local`, không cần
  mật khẩu); chưa có hoặc đã khoá thì 403.
- Admin đầu tiên: đặt `ATS_FIRST_ADMIN_EMAIL` trong `.env`. Hệ thống chưa có Admin nào thì tạo tài khoản đó lúc khởi động; đăng
  nhập bằng Google (`/api/v1/auth/google/authorize`) rồi cấu hình SSO.
- Refresh token của nhân viên sống 30 phút và được gia hạn mỗi lần dùng, nên không thao tác 30 phút là hết phiên.
- 10 lần đăng nhập sai từ cùng một IP trong 15 phút: Admin nhận email và thông báo (NFR-SEC-03).

### Tài khoản ứng viên (UC-01.7 – 01.10)

- Đăng ký bằng họ tên, email, mật khẩu (≥ 8 ký tự, có chữ hoa, số, ký tự đặc biệt; BCrypt cost 12) → đăng nhập ngay
  và nhận email xác minh. Email trùng → 409 "Email already registered".
- Đăng nhập email/mật khẩu chỉ dành cho ứng viên (nhân viên dùng SSO, NFR-SEC-01). Sai 5 lần liên tiếp → khoá 15 phút.
- Quên mật khẩu: luôn trả cùng một thông báo; link dùng 1 lần, hết hạn sau 30 phút; đặt lại xong thì mở khoá, đăng
  xuất mọi phiên cũ và coi như email đã xác minh.
- LinkedIn (OpenID Connect): cấu hình `LINKEDIN_CLIENT_ID/SECRET/REDIRECT_URI`; email phải được LinkedIn xác minh.
  Tài khoản cùng email (tạo sẵn, chưa có mật khẩu) được liên kết như với Google.
- "Đơn của tôi" (`/api/v1/me/applications`): khớp theo email đã xác minh, trạng thái hiển thị cho ứng viên
  (`UNDER_REVIEW`, `INTERVIEWING`, `OFFERED`, `HIRED`, `NOT_SELECTED`...), không lộ vòng nội bộ.

### Báo cáo (UC-03.5, UC-03.6)

- Phễu: số đơn đã đi tới từng bước (Applied → CV Screening → CV Passed → Technical Interview → Technical Passed →
  HM Interview → Offered → Hired), tính từ lịch sử `stage_transitions` (đơn bị loại vẫn được tính ở các bước đã qua).
- Tỉ lệ chuyển đổi theo SRS: Application → CV Pass, CV Pass → Technical, Technical → Tech Pass, Tech Pass → HM,
  HM → Offer, Offer → Hire, tổng thể. Kèm kết quả (đang xử lý / tuyển / loại / từ chối offer / chuyển job), số ngày
  trung bình tới khi tuyển, phân bổ ứng viên theo team.
- Nguồn: theo `utm_source` (không có thì theo nguồn khai báo, không có nữa là "Direct"), hoặc theo medium/campaign.
- Xuất `format=XLSX` (mỗi phần một sheet), `PDF` (có biểu đồ phễu) hoặc `CSV` (UTF-8 có BOM, chặn công thức) để gửi HR Director.
- Cost-per-hire: SRS không nói chi phí lấy từ đâu, nên Admin hoặc recruiter của job nhập tay ở `/api/v1/recruitment-costs` (ngày, số
  tiền VND, nguồn, job, ghi chú). Báo cáo chia tổng chi phí trong khoảng ngày cho số người được tuyển, chung và theo từng nguồn.

### Email tự động (UC-01.3 – 01.6, 02.14, 02.17, 03.1, 04.4)

| Khi nào | Email |
|---|---|
| Nộp đơn | Auto-reply cho ứng viên (gửi nền ngay sau commit) |
| Đơn chuyển sang `REJECTED` (recruiter, HM hoặc HM qua email) | Thư từ chối (tắt bằng `ATS_AUTO_REJECTION_LETTER=false`) |
| Lên lịch / đổi lịch phỏng vấn | Thư mời ứng viên; vòng 2: người phỏng vấn kèm CV + mẫu Interview Notes; vòng 3: HM kèm CV |
| Huỷ phỏng vấn | Người phỏng vấn; ứng viên nếu recruiter huỷ |
| Recruiter bấm gửi | Kết quả vòng kỹ thuật (Pass/Fail), thư từ chối hàng loạt (bỏ qua ai đã nhận), thông báo tiến triển |
| Recruiter chia sẻ hồ sơ | Email cho HM có nút Approve / Reject dùng 1 lần, hết hạn sau 48 giờ; Reject chỉ được ở `CV_SCREENING`, `TECHNICAL_INTERVIEW` (`EMAIL_R6`) |
| Đăng ký / quên mật khẩu | Link xác minh email, link đặt lại mật khẩu |

- Admin sửa mẫu (HTML, biến `{{candidateName}}`, `{{jobTitle}}`...). Mỗi lần lưu tăng version; biến không thuộc
  loại email bị từ chối (`EMAIL_R1`). Mẫu bị tắt thì email loại đó không gửi.
- Mọi email ghi vào `email_logs` (người nhận, tiêu đề, nội dung, version mẫu, trạng thái, số lần thử) — BRULE-07.
  Gửi lỗi thì thử lại sau 1, 5, 15 phút rồi `FAILED`; admin xem và bấm gửi lại (BRULE-15). Email chứa link dùng
  1 lần được lưu với link đã xoá và không tự gửi lại.
- SMTP: đặt `ATS_MAIL_ENABLED=true` và `SPRING_MAIL_HOST/PORT/USERNAME/PASSWORD` (xem `.env.example`). Chưa có SMTP
  thì email vẫn được dựng và ghi log với trạng thái `SKIPPED`.

## Response

```json
{ "result": "OK", "code": 200, "data": { ... } }
{ "result": "NG", "code": 400, "message": "Validation failed", "data": [ { "field": "email", "code": "Email", "message": "Email is invalid" } ] }
{ "result": "NG", "code": 409, "message": "Deleted user cannot be changed", "data": { "rule": "USER_R1" } }
```

| Lỗi | HTTP |
|---|---|
| Validate, `IllegalArgumentException`, `RuleViolationException(invalidInput=true)` | 400 |
| Thiếu/sai token, đăng nhập thất bại | 401 |
| `AccessDeniedException` | 403 |
| `ResourceNotFoundException`, sai đường dẫn | 404 |
| `ConflictException`, `BusinessRuleException`, `RuleViolationException(invalidInput=false)` | 409 |
| Google không phản hồi, Redis không phản hồi | 503 |

## Test

```powershell
mvn test
```

Mỗi service có unit test của mình và chạy trên H2 chế độ PostgreSQL.
- `identity-service`: `ApiIntegrationTest` (filter, controller, MyBatis, Flyway qua HTTP), `IdentityServiceContextTest`,
  `AccessGrantsIntegrationTest` (đổi role, khoá, xoá tài khoản với cùng một token).
- `ats-common`: `RedisAccessGrantsCacheTest`, cần Redis thật: đặt biến `ATS_TEST_REDIS_PORT=6379` (không có thì 3 test bị bỏ qua).

- `notification-service`: `EventNotificationIntegrationTest` (mọi loại event tới email và thông báo, file .ics, gửi lại với link mới,
  xoá dữ liệu ứng viên).
- `tests/system-tests` (`RecruitmentSystemTest`): từ nộp đơn đến nhận offer và xoá dữ liệu cá nhân, đọc email từ Mailpit. Chạy
  khi docker compose đang chạy: `mvn -Psystem-tests verify -pl tests/system-tests`. Cần một tài khoản Admin có
  thật: đặt `ATS_FIRST_ADMIN_EMAIL` khi database còn trống (id 1), hoặc chỉ id khác bằng `ATS_ADMIN_ID`

- `JobOpeningsIntegrationTest` (core-service): giới hạn chỗ tuyển, 20 offer cùng gửi cho chỗ cuối, sửa
  job trên bản cũ.
- `InterviewBookingIntegrationTest` (core-service): mở khung giờ, 50 người cùng chọn một giờ, đổi lịch một lần,
  hạn của thư mời, nhắc lịch.
- `StageTimeLimitIntegrationTest` (core-service): cảnh báo từng mức, nhiều instance cùng kiểm tra, đồng hồ đi theo
  lịch phỏng vấn, đổi cài đặt.
- `PrivacyIntegrationTest` (core-service): link một lần, tải dữ liệu, xoá khi đang có offer, service khác bị tắt,
  người đã được tuyển, hết hạn lưu, đồng ý khi nộp đơn và import.
- `MatchingIntegrationTest` (core-service): xếp hạng, đổi yêu cầu job, CV đang parse, tên khác của kỹ năng, gợi ý và
  mời ứng viên cũ.
- `OfferFlowIntegrationTest` (core-service): duyệt 1 và 2 cấp, từ chối, revise, rút offer, trả lời qua link,
  hết hạn, nhắc duyệt, phân quyền xem lương, cùng lúc nhận và rút offer.
- Unit test: chỉ số báo cáo, LinkedIn login, quy tắc mật khẩu/khoá/link 1 lần, Google login, refresh token, JWT, trạng thái Job, lọc HTML, kiểm tra file CV, đọc PDF/DOCX, trích xuất CV,
  máy trạng thái đơn ứng tuyển (`JobApplicationTest`), phỏng vấn, kiểm tra mẫu Interview Notes, đọc Excel.

Chạy test tích hợp trên PostgreSQL thật thay cho H2:

```powershell
mvn test "-Dspring.datasource.url=jdbc:postgresql://localhost:5432/ats_test" "-Dspring.datasource.username=ats" "-Dspring.datasource.password=ats" "-Dspring.datasource.driver-class-name=org.postgresql.Driver"
```

## Thêm module mới (ví dụ `interview`)

1. Tạo `com.ats.interview` với `package-info.java` có `@ApplicationModule(displayName = "Interview")`.
2. Chỉ tạo các package con cần dùng (`api/`, `application/`, `domain/`, `infrastructure/`).
3. Bảng mới đặt trong migration `db/migration/V00N__...sql`; chỉ module đó đọc/ghi bảng đó.
4. Cần dữ liệu module khác thì gọi `application.contract` của module đó; nếu chưa có, thêm interface vào
   contract của module kia và đánh dấu package bằng `@NamedInterface`.
