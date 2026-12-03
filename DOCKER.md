# 🐳 ChatPulse Docker & Docker Compose Guide

Hướng dẫn chi tiết về đóng gói container và triển khai toàn bộ hệ sinh thái **ChatPulse** (PostgreSQL, Spring Boot 3 Backend, Nginx Frontend) với Docker & Docker Compose.

---

## 🏛️ Kiến trúc Container (Container Architecture)

```
                    ┌────────────────────────┐
                    │    Client / Browser    │
                    └───────────┬────────────┘
                                │
               ┌────────────────┴────────────────┐
               │                                 │
     (Port 3000 / 80)                   (Port 8080)
               ▼                                 ▼
    ┌──────────────────────┐          ┌──────────────────────┐
    │     chatpulse-ui     │          │  chatpulse-service   │
    │    (Nginx Alpine)    │──Proxy──▶│  (Spring Boot JRE17) │
    │                      │  /auth   │                      │
    │  - Static Web App    │  /ws     │  - REST API Engine   │
    │  - Reverse Proxy     │  /msg    │  - Flyway Migration  │
    │  - Gzip Compression  │          │  - STOMP WebSocket   │
    └──────────────────────┘          └──────────┬───────────┘
                                                 │
                                           (Port 5432)
                                                 │
                                                 ▼
                                      ┌──────────────────────┐
                                      │  chatpulse-postgres  │
                                      │  (PostgreSQL 16)     │
                                      │                      │
                                      │  - Persistent Volume │
                                      │  - Health Check      │
                                      └──────────────────────┘
```

---

## 🚀 Khởi chạy nhanh (Quick Start)

### 1. Chuẩn bị biến môi trường
Tệp cấu hình `.env` đã được chuẩn bị sẵn từ `.env.example`:
```bash
cp .env.example .env
```

Các biến mặc định:
```env
POSTGRES_DB=chat_db
POSTGRES_USER=postgres
POSTGRES_PASSWORD=postgres
POSTGRES_PORT=5432
BACKEND_PORT=8080
FRONTEND_PORT=3000
```

### 2. Khởi chạy toàn bộ hệ thống
- **Trên Windows**:
  Nhấp đúp vào `docker-start.bat` hoặc chạy trong PowerShell / CMD:
  ```bash
  docker-compose up -d --build
  ```
- **Trên Linux / macOS**:
  ```bash
  chmod +x docker-start.sh
  ./docker-start.sh
  ```

---

## 🌐 Các cổng & Endpoint dịch vụ

| Dịch vụ | Địa chỉ truy cập | Mô tả |
|---|---|---|
| **Frontend Web UI** | `http://localhost:3000` | Giao diện ChatPulse hiện đại (Vanilla JS + CSS tokens) |
| **Backend REST API** | `http://localhost:8080` | Spring Boot 3 API Service |
| **Swagger / OpenAPI** | `http://localhost:8080/swagger-ui/index.html` | Tài liệu API tương tác trực tiếp |
| **WebSocket STOMP** | `ws://localhost:8080/ws` hoặc `ws://localhost:3000/ws` | Kênh WebSocket truyền tin nhắn & phản ứng thời gian thực |
| **Health Check** | `http://localhost:8080/actuator/health` | Kiểm tra tình trạng hoạt động của service & database |
| **PostgreSQL Database** | `localhost:5432` | Cơ sở dữ liệu quan hệ (`chat_db` / `postgres`) |

---

## 👤 Tài khoản đăng nhập mẫu sẵn sàng (Pre-seeded Accounts)

Hệ thống tự động chạy Flyway migration để tạo schema và nạp sẵn 3 tài khoản:

| Username | Password | Full Name | Vai trò mặc định |
|---|---|---|---|
| `admin` | `admin123` | System Admin | Administrator (`Admin`) |
| `john_doe` | `user123` | John Doe | Thành viên tiêu chuẩn (`User`) |
| `jane_doe` | `user123` | Jane Doe | Thành viên tiêu chuẩn (`User`) |

---

## 🛠️ Các lệnh quản trị thông dụng

### 1. Xem logs thời gian thực
```bash
# Xem logs toàn bộ hệ thống
docker-compose logs -f

# Xem riêng logs của backend
docker-compose logs -f chat-service

# Xem riêng logs của database
docker-compose logs -f postgres
```

### 2. Dừng hệ thống
```bash
docker-compose down
```

### 3. Khởi tạo lại toàn bộ Database (Reset sạch data)
```bash
# Xóa container kèm volumes lưu trữ
docker-compose down -v

# Khởi chạy lại từ đầu (Flyway sẽ tự động chạy V1, V2, V3)
docker-compose up -d --build
```

### 4. Kiểm tra trạng thái các Container
```bash
docker-compose ps
```

---

## 🔒 Tính năng bảo mật & Tối ưu Production

1. **Multi-Stage Build**: `chat-service/Dockerfile` sử dụng `maven:3.9.6-eclipse-temurin-17-alpine` để build và chuyển sang `eclipse-temurin:17-jre-alpine` để chạy, giảm thiểu tối đa kích thước image.
2. **Non-Root User**: Service backend chạy dưới quyền người dùng không đặc quyền `appuser` (nhóm `appgroup`).
3. **Container Healthcheck**:
   - `postgres`: Kiểm tra bằng `pg_isready`.
   - `chat-service`: Chỉ khởi động sau khi postgres healthy (`condition: service_healthy`), kiểm tra bằng `curl /actuator/health`.
   - `chat-ui`: Kiểm tra bằng `wget http://localhost:80/`.
4. **Persistent Volumes**:
   - `chatpulse_postgres_data`: Lưu trữ dữ liệu database bền vững.
   - `chatpulse_uploads_data`: Lưu trữ toàn bộ file đính kèm, ảnh chat, avatar người dùng tải lên.
5. **Nginx Reverse Proxy**:
   - Tự động nén Gzip cho các tài nguyên tĩnh (`.js`, `.css`, `.json`, `.svg`).
   - Proxy WebSocket `/ws` với timeout 3600s, triệt tiêu hoàn toàn rủi ro CORS giữa frontend và backend.

