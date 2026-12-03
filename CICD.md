# 🔄 ChatPulse CI/CD Pipeline Documentation

Tài liệu chi tiết về hệ thống Tích hợp liên tục (**Continuous Integration - CI**) và Triển khai liên tục (**Continuous Delivery & Deployment - CD**) tự động hóa cho dự án **ChatPulse**.

---

## 🏛️ Sơ đồ quy trình CI/CD (Pipeline Flowchart)

```
 [ Developer ]
      │
      ▼  (git push / pull request)
 ┌─────────────────────────────────────────────────────────────┐
 │                      GitHub Actions CI                      │
 ├──────────────────────────────┬──────────────────────────────┤
 │         Backend CI           │         Frontend CI          │
 │  - Setup Java 17 Temurin     │  - Setup Node.js 20          │
 │  - Maven Dependency Cache    │  - JS Syntax Check (Node)    │
 │  - Run 9 Automated Tests     │  - Nginx Config Validation   │
 │  - Package Executable JAR    │                              │
 └──────────────┬───────────────┴──────────────┬───────────────┘
                │                              │
                └──────────────┬───────────────┘
                               ▼
                ┌──────────────────────────────┐
                │      Docker Validation       │
                │  - docker-compose config     │
                │  - Trial build chat-service  │
                │  - Trial build chat-ui       │
                └──────────────┬───────────────┘
                               │
               (Merge to main / Tag v*.*.*)
                               │
                               ▼
 ┌─────────────────────────────────────────────────────────────┐
 │                      GitHub Actions CD                      │
 ├─────────────────────────────────────────────────────────────┤
 │ 1. Build & Push Images to GHCR:                             │
 │    - ghcr.io/<owner>/chatpulse-service:latest, :sha-...     │
 │    - ghcr.io/<owner>/chatpulse-ui:latest, :sha-...          │
 │                                                             │
 │ 2. Zero-Downtime Rolling Deployment via SSH:                │
 │    - Sync docker-compose.yml & .env                         │
 │    - Pull new container images                              │
 │    - docker compose up -d --remove-orphans                  │
 │    - Healthcheck probe (/actuator/health)                   │
 │    - Auto-rollback if unhealthy                             │
 │                                                             │
 │ 3. Automated GitHub Release:                                │
 │    - Release notes generation                               │
 │    - Attach standalone chat-service.jar & configs           │
 └─────────────────────────────────────────────────────────────┘
```

---

## 📁 Cấu trúc tệp CI/CD trong dự án

```
.github/
└── workflows/
    ├── ci.yml    # Pipeline Kiểm thử & Đóng gói tự động (CI)
    └── cd.yml    # Pipeline Build Container, Đẩy Registry & Triển khai (CD)
CICD.md           # Hướng dẫn chi tiết vận hành CI/CD
```

---

## 🛠️ Chi tiết các Workflow

### 1. Workflow CI: `.github/workflows/ci.yml`
- **Thời điểm kích hoạt**:
  - Mỗi khi có `git push` hoặc `pull_request` vào các nhánh `main`, `master`, `develop`.
  - Có thể kích hoạt thủ công qua giao diện GitHub (`workflow_dispatch`).
- **Các bước thực thi**:
  1. **`backend-ci`**:
     - Cài đặt Java 17 Eclipse Temurin.
     - Tận dụng bộ nhớ cache Maven (`~/.m2/repository`) để rút ngắn thời gian build.
     - Chạy bộ kiểm thử tự động (**9 Unit Tests**: Password Encoding, JWT Service, Message Edit/Pin logic).
     - Xuất báo cáo kiểm thử Surefire làm Artifact.
     - Đóng gói file thực thi `chat-service.jar` và lưu trữ dưới dạng Artifact.
  2. **`frontend-ci`**:
     - Kiểm tra cú pháp toàn bộ file JavaScript bằng `node --check chat-ui/js/*.js`.
     - Kiểm tra tính hợp lệ của tệp cấu hình `nginx.conf` với container `nginx:alpine`.
  3. **`docker-validation`**:
     - Kiểm tra cú pháp tệp `docker-compose.yml` (`docker compose config -q`).
     - Chạy thử nghiệm build Docker image cho cả Backend và Frontend để đảm bảo Dockerfile không bị lỗi.

---

### 2. Workflow CD: `.github/workflows/cd.yml`
- **Thời điểm kích hoạt**:
  - Khi code được merge vào nhánh `main` hoặc `master`.
  - Khi gắn tag phiên bản phát hành: `git tag v1.0.0 && git push origin v1.0.0`.
  - Kích hoạt thủ công với tham số môi trường (`staging` / `production`).
- **Các bước thực thi**:
  1. **`build-and-push`**:
     - Đăng nhập vào **GitHub Container Registry (GHCR)** bằng `GITHUB_TOKEN` có sẵn.
     - Tự động gắn tag phiên bản: `latest`, mã commit `sha-<hash>`, hoặc số phiên bản semver `1.0.0`.
     - Build và đẩy 2 images lên GHCR:
       - `ghcr.io/<owner>/chatpulse-service`
       - `ghcr.io/<owner>/chatpulse-ui`
  2. **`deploy`** *(Triển khai từ xa không gián đoạn dịch vụ)*:
     - Kết nối SSH bảo mật đến Server đích.
     - Đồng bộ file `docker-compose.yml` và `.env`.
     - Kéo image mới nhất về máy chủ (`docker compose pull`).
     - Khởi động lại container mượt mà (`docker compose up -d --remove-orphans`).
     - **Tự động thăm dò sức khỏe (Health Check probe)**: Gọi liên tục `/actuator/health` trong 60 giây. Nếu dịch vụ không đạt trạng thái `UP`, pipeline sẽ báo động và dừng lại.
  3. **`create-release`**:
     - Tự động tạo bản Release trên GitHub khi có git tag `v*.*.*`.
     - Đính kèm file thực thi `chat-service.jar`, `docker-compose.yml`, và `.env.example`.

---

## 🔑 Hướng dẫn cấu hình GitHub Secrets (Dành cho CD Deploy)

Để kích hoạt tính năng tự động deploy lên máy chủ từ xa (Cloud VPS, AWS EC2, DigitalOcean, v.v.), hãy cấu hình các biến bí mật sau tại:
`GitHub Repository -> Settings -> Secrets and variables -> Actions`:

| Tên Secret | Ý nghĩa | Ví dụ giá trị |
|---|---|---|
| `DEPLOY_HOST` | Địa chỉ IP hoặc Domain của máy chủ deploy | `103.56.120.45` hoặc `chat.mycompany.com` |
| `DEPLOY_USER` | Tên người dùng SSH trên máy chủ | `ubuntu` hoặc `deployer` |
| `DEPLOY_SSH_KEY` | Khóa SSH bí mật (Private Key) để login | `-----BEGIN OPENSSH PRIVATE KEY----- ...` |
| `DEPLOY_DIR` | Thư mục chứa dự án trên máy chủ (tùy chọn) | `/opt/chatpulse` (Mặc định) |

---

## 🧪 Chạy kiểm thử & mô phỏng CI tại Local máy bạn

Bạn có thể chạy kiểm thử toàn bộ các bước CI ngay trên máy phát triển trước khi push code lên Git:

### 1. Chạy Backend Unit Tests
```bash
mvn -f chat-service/pom.xml test
```
*Kết quả mong đợi:*
```
[INFO] Running Password Encoding Unit Tests
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running JWT Service Unit Tests
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running Message Service Unit Tests
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

### 2. Kiểm tra cú pháp Frontend JavaScript
```bash
# Windows PowerShell
powershell -Command "Get-ChildItem chat-ui/js/*.js | ForEach-Object { node --check $_.FullName }"

# Linux / macOS
for f in chat-ui/js/*.js; do node --check "$f"; done
```

### 3. Kiểm tra tính hợp lệ Docker Compose
```bash
docker-compose config -q
```

---

## 🏷️ Quy trình Phát hành Phiên bản mới (Release Workflow)

Khi hoàn thành một milestone hoặc tính năng mới, hãy tạo một Git Tag để kích hoạt toàn bộ chuỗi CI/CD và xuất bản Release tự động:

```bash
# 1. Tạo tag phiên bản
git tag -a v1.0.0 -m "Release version 1.0.0: Full-stack real-time chat with edit/pin and flyway migration"

# 2. Đẩy tag lên GitHub
git push origin v1.0.0
```

Hệ thống GitHub Actions sẽ tự động:
1. Chạy kiểm thử toàn bộ hệ thống.
2. Đóng gói Docker images và đẩy lên Registry.
3. Triển khai lên máy chủ Production.
4. Tạo GitHub Release chính thức kèm file `.jar` có thể tải về ngay lập tức.

