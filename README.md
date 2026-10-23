# Applicant Tracking System

Một ứng dụng Spring Boot duy nhất (modular monolith) theo kiến trúc DDD phân tầng.
Thay cho bộ cũ gồm `eureka-service` + `api-gateway` + `user-service`: giờ chỉ còn **1 jar + 1 PostgreSQL**.

Stack: Java 21, Spring Boot 4.1, MyBatis, Flyway, Spring Modulith, PostgreSQL.

## Chạy

```powershell
# Ứng dụng + PostgreSQL
docker compose up --build

# Kèm Prometheus + Grafana
docker compose --profile monitoring up --build
```

Sao chép `.env.example` thành `.env` để điền Google OAuth và `ATS_JWT_SECRET`.

Chạy từ IDE / Maven (cần PostgreSQL ở `localhost:5432`, DB `ats`, user/pass `ats`/`ats`):

```powershell
docker compose up -d db
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

| URL | |
|---|---|
| http://localhost:8080/api/v1/... | API |
| http://localhost:8080/actuator/health | Health |
| http://localhost:9090 | Prometheus (profile `monitoring`) |
| http://localhost:3000 | Grafana `admin`/`admin` (profile `monitoring`) |

## Module (bounded context)

```
com.ats
├── AtsApplication.java
├── shared/          # kỹ thuật dùng chung, không chứa nghiệp vụ (OPEN module)
│   ├── exception/   # ApplicationException, RuleViolationException, ResourceNotFoundException, ConflictException...
│   ├── web/         # ApiResponse, FieldErrorDetail, GlobalExceptionHandler, CurrentUserArgumentResolver
│   ├── security/    # CurrentUser, @RequiresRole, Roles, SecureTokens, HtmlSanitizer
│   ├── validation/  # @AllowedSortKeys
│   └── infrastructure/{time,mybatis,async}
├── organization/    # departments                — công bố: DepartmentDirectory
├── user/            # users                      — công bố: UserAccountContract, UserResponse
├── auth/            # refresh_tokens, sso_configurations, auth_tokens, login_lockouts: Google/LinkedIn login,
│                    # tài khoản ứng viên (email + mật khẩu), token, SSO, filter JWT — công bố: event reset/verify
├── job/             # jobs, job_skills, skills: tin tuyển dụng, duyệt, Career Site
│                    #                            — công bố: JobDirectory, SkillCatalog, JobApplicationCounter (SPI)
├── candidate/       # candidates, candidate_skills, cvs, applications, pipeline_stages, stage_transitions,
│                    # evaluation_notes: nộp đơn, CV, parse, tìm kiếm, pipeline tuyển dụng (Kanban)
│                    #                            — công bố: ApplicationDirectory, ApplicationSubmittedEvent,
│                    #                              ApplicationStatusChangedEvent, CandidateTransferredEvent
├── interview/       # interviews, interview_templates: lịch phỏng vấn vòng 2/3, mẫu Excel, import kết quả
│                    #                            — công bố: InterviewDirectory, InterviewScheduledEvent,
│                    #                              InterviewCancelledEvent
├── notification/    # email_templates, email_logs, actionable_email_tokens: email tự động, mẫu email,
│                    # nhật ký gửi + gửi lại, email có nút duyệt/từ chối cho HM (không module nào phụ thuộc)
└── reporting/       # không có bảng riêng: đọc applications, stage_transitions, jobs (read model) để làm
                     # báo cáo phễu, tỉ lệ chuyển đổi, nguồn UTM, xuất Excel/CSV
```

Các bảng ít quan trọng được gộp vào module dùng chúng nhiều nhất thay vì tách module riêng:
`skills` nằm trong `job`; `cvs`, `candidate_skills`, `applications` nằm trong `candidate`.

Mỗi module chia 4 tầng: `api` → `application` → `domain` ← `infrastructure`.

- `domain`: Java thuần (aggregate, value object, enum, `<Entity>RuleViolation`, interface repository).
- `application`: mỗi use case một class với `execute(...)`, `@Transactional` đặt ở đây; `contract/` là phần module khác được gọi.
- `api`: controller, `*Request.toCommand()`, bọc kết quả vào `ApiResponse`.
- `infrastructure`: `*Record` ↔ aggregate qua `*PersistenceConverter`, `*MyBatisMapper` + XML ở `resources/mapper/<module>/`.

Chiều phụ thuộc giữa module: `notification → interview → candidate → job → user → organization`,
`notification` cũng dùng `candidate`, `job`, `user`, `organization`; `interview → user`,
`candidate → organization` (team nhận ứng viên), `auth → user`, tất cả → `shared`.
`job` cần số đơn ứng tuyển nhưng không phụ thuộc `candidate`: nó khai báo interface `JobApplicationCounter`,
`candidate` cài đặt interface đó.
`ModularityTests` (Spring Modulith) fail nếu module nào dùng lớp nội bộ của module khác hoặc tạo vòng phụ thuộc,
và sinh sơ đồ PlantUML vào `target/spring-modulith-docs/`.

## Xác thực

Không còn API Gateway. `auth.infrastructure.security.JwtAuthenticationFilter` kiểm tra
`Authorization: Bearer <ATS access token>` cho mọi `/api/**`, trừ `ats.security.public-paths`
(`/api/v1/auth/google/`, `/api/v1/auth/refresh`, `/api/v1/auth/logout`, `/api/v1/public/`). Token hợp lệ thành
`CurrentUser`; controller nhận `CurrentUser` làm tham số. Header `X-User-Id` / `X-User-Roles` từ client bị bỏ qua.

Phân quyền 2 lớp:
- Theo màn hình: `@RequiresRole` trên controller (theo bảng Screen Authorization của SRS) → 403.
- Theo dữ liệu, trong use case: recruiter chỉ thấy/sửa job được giao và ứng viên của các job đó hoặc do mình import
  (BRULE-01); hiring manager chỉ duyệt job mình phụ trách (BRULE-05/11); admin thấy tất cả.

## API chính

| Method | Path | Ai dùng |
|---|---|---|
| GET | `/api/v1/public/jobs?keyword=&departmentId=&location=&employmentType=&sort=MOST_RECENT&page=&size=` | Công khai |
| GET | `/api/v1/public/jobs/{id}`, `/api/v1/public/jobs/filters` | Công khai |
| POST | `/api/v1/public/jobs/{id}/applications` (multipart: fullName, email, phone, cv, coverLetter, source, referralCode, utm*) | Công khai |
| GET/POST | `/api/v1/jobs`, `/api/v1/jobs/stats`, `/api/v1/jobs/{id}` (GET/PUT/DELETE) | Recruiter, Admin (HM xem) |
| POST | `/api/v1/jobs/{id}/submit` `publish` `unpublish` `close` `reopen`, `/api/v1/jobs/bulk-actions` | Recruiter, Admin |
| POST | `/api/v1/jobs/{id}/approve`, `/api/v1/jobs/{id}/reject` | Hiring Manager của job |
| GET/POST | `/api/v1/skills` | Đọc: nội bộ; tạo: Admin |
| GET | `/api/v1/candidates?keyword=&skillIds=&jobId=&source=&parseStatus=&duplicate=` | Recruiter, Admin |
| GET/PUT | `/api/v1/candidates/{id}` | Recruiter, Admin (HM xem) |
| POST | `/api/v1/candidates/import` (multipart `files`, `jobId` tuỳ chọn) | Recruiter, Admin |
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
| GET/POST/PUT | `/api/v1/interview-templates`, GET `/{id}/file` | Đọc/tải: Recruiter; tạo/sửa: Admin |
| POST | `/api/v1/notifications/interview-results` `{interviewIds}`, `/decisions` `{applicationIds, decision, message}` | Recruiter của job, Admin |
| POST | `/api/v1/notifications/hm-profile-share` `{applicationId, message}` | Recruiter của job, Admin |
| GET/POST | `/api/v1/public/hm-actions/{token}` `{decision: APPROVE\|REJECT, comment}` | HM qua link email (không cần đăng nhập) |
| GET/PUT | `/api/v1/email-templates`, `/{type}`, POST `/{type}/preview` | Đọc/xem trước: Recruiter; sửa: Admin |
| GET | `/api/v1/email-logs?applicationId=&type=&status=`, GET `/{id}`, POST `/{id}/retry` | Admin (Recruiter/HM: theo `applicationId`) |
| POST | `/api/v1/auth/register`, `/login`, `/password/forgot`, `/password/reset`, `/email/verify` | Công khai (ứng viên) |
| GET | `/api/v1/auth/linkedin/authorize`, `/api/v1/auth/linkedin/callback` | Công khai (ứng viên) |
| POST | `/api/v1/auth/me/email-verification` (gửi lại link xác minh) | Candidate |
| GET | `/api/v1/me/applications` | Candidate (email đã xác minh) |
| GET | `/api/v1/reports/pipeline`, `/sources?groupBy=SOURCE\|MEDIUM\|CAMPAIGN`, `/export?format=XLSX\|CSV` (lọc `jobId`, `departmentId`, `from`, `to`) | Recruiter/HM (job của mình), Admin |
| GET | `/api/v1/users?role=HIRING_MANAGER&status=ACTIVE` | Admin, Recruiter |

Luồng job: `DRAFT` → submit → `PENDING_APPROVAL` (nếu cần duyệt) → HM approve → `DRAFT` sẵn sàng publish →
`PUBLISHED` → `CLOSED` (thủ công hoặc tự động 23:59 ngày hạn chót, giờ Việt Nam) → reopen → `DRAFT`.

CV: PDF/DOCX tối đa 5 MB (kiểm tra cả chữ ký file). File lưu ở `ATS_CV_DIRECTORY` (Docker: volume `cv-data`).
Sau khi lưu, CV được parse ở nền: họ tên, email, SĐT, kỹ năng (khớp với danh mục skill), học vấn, kinh nghiệm
(tiêu đề tiếng Anh hoặc tiếng Việt). Thiếu trường chính → `PARTIAL`; không đọc được → `FAILED`.

### Pipeline tuyển dụng (BRULE-12)

```
NEW → CV_SCREENING → CV_PASSED → TECHNICAL_INTERVIEW → TECH_PASSED → HM_INTERVIEW → OFFERED → HIRED
                                                                                           ↘ OFFER_DECLINED
Bất kỳ bước nào trước OFFERED → REJECTED          NEW / CV_SCREENING → TRANSFERRED (sang job khác)
```

- Không được nhảy cóc (409 `APPLICATION_R3`, kèm danh sách `allowed`). `REJECTED` / `OFFER_DECLINED` chỉ quay lại
  bằng **Reopen** (về đúng trạng thái trước đó).
- `OFFERED` chỉ đạt được qua quyết định của Hiring Manager của job (BRULE-05): duyệt bắt buộc chọn team
  (một `department`), từ chối bắt buộc có lý do.
- Transfer (BRULE-04) chỉ trong Round 1 (`NEW`, `CV_SCREENING`) hoặc khi bị loại ở Round 1: đơn cũ thành
  `TRANSFERRED`, job đích có đơn `NEW` mới trỏ về đơn cũ (`transferredFromId`). Job đích phải đang nhận đơn và
  ứng viên chưa nộp vào đó.
- Mọi lần đổi trạng thái được ghi vào `stage_transitions` (ai, lúc nào, từ → đến, ghi chú) và phát
  `ApplicationStatusChangedEvent` sau commit.
- Trạng thái là cố định theo BRULE-12; Admin chỉ đổi tên, thứ tự, màu cột Kanban (`pipeline_stages`).

### Phỏng vấn (UC-02.11 – 02.15, UC-04.6)

- Admin upload mẫu Interview Notes (.xlsx, ≤ 5 MB). Mẫu phải có đủ nhãn: `Interviewer Name`, `Interview Date`,
  `Result`, `Evaluation Score`, `Comments` (nhãn tiếng Việt và ghi chú trong ngoặc như `Result (Pass/Fail):` đều
  được nhận). Giá trị nằm ở ô bên phải nhãn hoặc ô ngay dưới (dạng bảng). Nhãn `Application ID` là tuỳ chọn; nếu
  có thì phải khớp đơn ứng tuyển.
- Lên lịch vòng kỹ thuật (1 hoặc nhiều ứng viên): đơn phải ở `CV_PASSED` → tự chuyển `TECHNICAL_INTERVIEW`.
  Người phỏng vấn không có tài khoản (BRULE-02), chỉ cần tên và email; mẫu Excel mặc định là mẫu active mới nhất.
- Import file kết quả (BRULE-03): sai mẫu → 400 `INTERVIEW_R5` kèm danh sách lỗi từng trường; đúng → interview
  `COMPLETED` với Pass/Fail, điểm 1–10, nhận xét. Recruiter tự quyết định kéo thẻ sang `TECH_PASSED` / `REJECTED`.
- Lên lịch vòng HM: đơn phải ở `TECH_PASSED` → tự chuyển `HM_INTERVIEW`; mặc định là HM của job. Quyết định của HM
  (duyệt/từ chối) tự đánh dấu buổi phỏng vấn HM là `COMPLETED` (PASS/FAIL).
- Đơn bị loại hoặc chuyển job → các buổi phỏng vấn còn mở tự huỷ. File lưu ở `ATS_INTERVIEW_DIRECTORY`.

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
- Xuất Excel (mỗi phần một sheet) hoặc CSV (UTF-8 có BOM, chặn công thức) để gửi HR Director.
- Chưa có Cost-per-hire vì hệ thống chưa lưu chi phí tuyển dụng.

### Email tự động (UC-01.3 – 01.6, 02.14, 02.17, 03.1, 04.4)

| Khi nào | Email |
|---|---|
| Nộp đơn | Auto-reply cho ứng viên (gửi nền ngay sau commit) |
| Đơn chuyển sang `REJECTED` (recruiter, HM hoặc HM qua email) | Thư từ chối (tắt bằng `ATS_AUTO_REJECTION_LETTER=false`) |
| Lên lịch / đổi lịch phỏng vấn | Thư mời ứng viên; vòng 2: người phỏng vấn kèm CV + mẫu Interview Notes; vòng 3: HM kèm CV |
| Huỷ phỏng vấn | Người phỏng vấn; ứng viên nếu recruiter huỷ |
| Recruiter bấm gửi | Kết quả vòng kỹ thuật (Pass/Fail), thư từ chối hàng loạt (bỏ qua ai đã nhận), thông báo tiến triển |
| Recruiter chia sẻ hồ sơ | Email cho HM có nút Approve / Reject dùng 1 lần, hết hạn sau 48 giờ |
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
| Google không phản hồi | 503 |

## Test

```powershell
mvn test
```

- `ModularityTests`: kiểm tra ranh giới module.
- `ApiIntegrationTest`: toàn bộ app qua HTTP (filter, controller, MyBatis, Flyway) trên H2 chế độ PostgreSQL.
- `JobCandidateFlowIntegrationTest`: tạo job → duyệt → publish → Career Site → nộp đơn kèm CV → parse → tìm kiếm,
  import CV hàng loạt, phân quyền và cách ly dữ liệu giữa recruiter.
- `PipelineIntegrationTest`: board Kanban, chuyển trạng thái, ghi chú, transfer, quyết định HM, offer, reopen,
  assignment status, cấu hình cột Kanban và phân quyền.
- `InterviewIntegrationTest`: mẫu Interview Notes, lên lịch (đơn lẻ và theo lô), đổi lịch, import kết quả hợp lệ/sai
  mẫu, danh sách đã phỏng vấn, vòng HM và liên kết với pipeline.
- `NotificationIntegrationTest`: auto-reply, thư mời kèm file, kết quả phỏng vấn, email hàng loạt, email có nút cho HM,
  thư từ chối, sửa mẫu, log và thử lại khi gửi lỗi (SMTP được thay bằng `RecordingEmailGateway`).
- `CandidateAccountIntegrationTest`: đăng ký, xác minh email, đơn của tôi, đăng nhập và khoá tài khoản, quên/đặt lại
  mật khẩu, chuyển hướng LinkedIn.
- `ReportingIntegrationTest`: phễu, tỉ lệ chuyển đổi, team, nguồn UTM, phạm vi dữ liệu, xuất Excel/CSV.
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
