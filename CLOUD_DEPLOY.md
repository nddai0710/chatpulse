# ☁️ Hướng dẫn Triển khai Cloud PaaS Miễn phí 24/7 (Có Link Công Khai)

Tài liệu hướng dẫn từng bước chi tiết để đưa toàn bộ hệ thống **ChatPulse** lên môi trường Cloud miễn phí 100%, hoạt động 24/7 (không cần bật máy tính cá nhân), có link HTTPS chính thức để chia sẻ và truy cập từ mọi thiết bị (máy tính, điện thoại, máy tính bảng).

---

## 🏛️ Kiến trúc Cloud Miễn phí 24/7 (Cloud Architecture)

```
       [ Người dùng / Điện thoại / Trình duyệt ]
                          │
                          ▼
            https://chatpulse.vercel.app
         ┌─────────────────────────────────┐
         │       Vercel / Netlify CDN      │  (Frontend UI - Miễn phí 100%,
         │          (chat-ui)              │   chạy toàn cầu, không bao giờ ngủ)
         └────────────────┬────────────────┘
                          │ HTTPS / WSS
                          ▼
        https://chatpulse-api.onrender.com
         ┌─────────────────────────────────┐
         │       Render.com Web Service    │  (Backend API - Docker JRE 17,
         │          (chat-service)         │   STOMP WebSocket + Flyway)
         └────────────────┬────────────────┘
                          │ JDBC SSL (Port 5432)
                          ▼
        ep-xyz.ap-southeast-1.aws.neon.tech
         ┌─────────────────────────────────┐
         │       Neon.tech Serverless DB   │  (PostgreSQL 16 Cloud -
         │            (chat_db)            │   Free Tier vĩnh viễn 0.5 GB)
         └─────────────────────────────────┘
```

---

## 📋 Chuẩn bị trước khi triển khai
1. Tài khoản **[GitHub](https://github.com)** (dùng để lưu trữ mã nguồn và liên kết deploy).
2. Tài khoản **[Neon.tech](https://neon.tech)** (tạo Database PostgreSQL miễn phí).
3. Tài khoản **[Render.com](https://render.com)** (chạy Backend Spring Boot 3 miễn phí).
4. Tài khoản **[Vercel.com](https://vercel.com)** (chạy Frontend Web UI miễn phí).

---

## BƯỚC 1: Tạo Database PostgreSQL Miễn phí trên Neon.tech (2 phút)

1. Truy cập **[https://neon.tech](https://neon.tech)** và chọn **Sign in with GitHub**.
2. Nhấn nút **Create Project**:
   - **Project name**: `chatpulse-db`
   - **Postgres version**: `16` (mặc định)
   - **Region**: Chọn `Singapore (ap-southeast-1)` (gần Việt Nam nhất, tốc độ phản hồi cực nhanh).
3. Sau khi tạo xong, màn hình sẽ hiển thị thông tin kết nối (**Connection Details**):
   - Chọn định dạng: **Connection string** -> chọn tab **Java / JDBC**:
   - Bạn sẽ nhận được đường dẫn dạng:
     ```
     jdbc:postgresql://ep-bold-glade-123456.ap-southeast-1.aws.neon.tech/neondb?sslmode=require
     ```
   - Ghi lại 3 thông tin quan trọng:
     - **JDBC URL**: `jdbc:postgresql://ep-bold-glade-123456.ap-southeast-1.aws.neon.tech/neondb?sslmode=require`
     - **Username**: `neondb_owner` (hoặc tên tương tự)
     - **Password**: `<mật khẩu tự sinh của bạn>`

> **Lưu ý đặc biệt**: Bạn **không cần tạo bảng thủ công**! Khi Backend Spring Boot khởi động lần đầu, **Flyway Migration** sẽ tự động chạy `V1`, `V2`, `V3` để tạo toàn bộ bảng, kiểu Enum và nạp sẵn 3 tài khoản mặc định.

---

## BƯỚC 2: Đẩy mã nguồn lên GitHub (1 phút)

Mở terminal (PowerShell hoặc Git Bash) tại thư mục dự án `d:\ProjectJava`:

```bash
# 1. Khởi tạo Git repository (nếu chưa có)
git init

# 2. Thêm tất cả các file vào Git (đã được lọc sạch bởi .gitignore)
git add .

# 3. Tạo commit đầu tiên
git commit -m "feat: complete fullstack ChatPulse with Flyway, Docker, and Cloud configurations"

# 4. Đổi tên nhánh chính sang main
git branch -M main

# 5. Tạo một repo mới trên GitHub (ví dụ: chatpulse), sau đó liên kết và push:
git remote add origin https://github.com/<tai-khoan-github-cua-ban>/chatpulse.git
git push -u origin main
```

---

## BƯỚC 3: Triển khai Backend lên Render.com (3 phút)

1. Đăng nhập vào **[https://render.com](https://render.com)** bằng tài khoản GitHub.
2. Trên Dashboard, nhấn nút **New +** ở góc phải -> Chọn **Web Service**.
3. Chọn repository **`chatpulse`** vừa push ở Bước 2.
4. Cấu hình dịch vụ như sau:
   - **Name**: `chatpulse-api`
   - **Region**: `Singapore (Southeast Asia)`
   - **Branch**: `main`
   - **Root Directory**: `chat-service`
   - **Runtime**: `Docker`
   - **Dockerfile Path**: `Dockerfile`
   - **Instance Type**: `Free`
5. Cuộn xuống mục **Environment Variables** (Biến môi trường) và nhấn **Add Environment Variable**:

| Key | Value (Giá trị từ Neon.tech ở Bước 1) |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `POSTGRES_URL` | `jdbc:postgresql://<neon-host>/neondb?sslmode=require` |
| `POSTGRES_USER` | `<neon-username>` |
| `POSTGRES_PASSWORD` | `<neon-password>` |
| `JWT_ACCESS_KEY` *(Khuyên dùng)* | Chuỗi Base64 256-bit bí mật riêng của bạn |
| `JWT_REFRESH_KEY` *(Khuyên dùng)* | Chuỗi Base64 256-bit bí mật riêng của bạn |
| `CLOUDINARY_CLOUD_NAME` *(Tùy chọn)* | Cloud Name từ Cloudinary (để lưu ảnh/file vĩnh viễn) |
| `CLOUDINARY_API_KEY` *(Tùy chọn)* | API Key từ Cloudinary |
| `CLOUDINARY_API_SECRET` *(Tùy chọn)* | API Secret từ Cloudinary |
| `BREVO_API_KEY` *(Khuyên dùng)* | API Key miễn phí từ Brevo để gửi OTP xác thực email thật |
| `EMAIL_FROM_ADDRESS` *(Khuyên dùng)* | Email người gửi đã xác minh trên Brevo / Resend |
| `EMAIL_PROVIDER` *(Tùy chọn)* | `auto` (mặc định), `brevo` hoặc `resend` |
| `EMAIL_CHECK_MX` *(Tùy chọn)* | `true` (mặc định kiểm tra tên miền email có MX thật) |
| `SWAGGER_ENABLED` | `true` |

> **Lưu ý về lưu trữ ảnh/file đính kèm**: Trên gói Free của Render, thư mục ổ đĩa cục bộ (`uploads/`) sẽ bị xóa khi server khởi động lại. Nếu bạn điền 3 biến `CLOUDINARY_*` từ tài khoản miễn phí **[Cloudinary.com](https://cloudinary.com)**, ChatPulse sẽ tự động upload ảnh/file lên Cloudinary vĩnh viễn (nếu để trống sẽ tự fallback lưu cục bộ).

6. Nhấn nút **Create Web Service**.
7. Render sẽ tự động kéo code, build Docker multi-stage JRE 17 và khởi động ứng dụng.
   - Khi thấy dòng log `Started ChatServiceApplication in ... seconds` và status chuyển sang **Live**, bạn đã có link Backend chính thức:
   👉 **`https://chatpulse-api.onrender.com`**
   - Kiểm tra Swagger API UI tại: `https://chatpulse-api.onrender.com/swagger-ui/index.html`

---

## BƯỚC 4: Triển khai Frontend Web UI lên Vercel.com (1 phút)

1. Đăng nhập vào **[https://vercel.com](https://vercel.com)** bằng GitHub.
2. Tại trang Dashboard, nhấn **Add New...** -> Chọn **Project**.
3. Tìm và nhấn **Import** bên cạnh repository `chatpulse`.
4. Trong phần cấu hình dự án:
   - **Project Name**: `chatpulse` (hoặc tên bạn thích).
   - **Root Directory**: Nhấn nút **Edit** -> Chọn thư mục **`chat-ui`** -> Nhấn **Continue**.
   - **Framework Preset**: Để nguyên là **Other**.
   - Không cần thay đổi build command vì `chat-ui` là web tĩnh thuần túy đã có file [vercel.json](file:///d:/ProjectJava/chat-ui/vercel.json) tối ưu.
5. Nhấn **Deploy**!
6. Trong vòng **30 giây**, Vercel sẽ triển khai xong và cấp link HTTPS toàn cầu:
   👉 **`https://chatpulse.vercel.app`** (hoặc `https://chatpulse-xxx.vercel.app`)

---

## BƯỚC 5: Kết nối Frontend với Backend Cloud (30 giây)

Frontend ChatPulse đã được lập trình thông minh để tự động nhận diện và lưu trữ địa chỉ Backend Cloud:

### Cách 1: Thêm tham số vào URL (Nhanh nhất)
Mở trình duyệt và truy cập theo cú pháp:
👉 `https://chatpulse.vercel.app?backend=https://chatpulse-api.onrender.com`
*(Thay link Render thật của bạn vào)*

Hệ thống sẽ tự động lưu địa chỉ Backend vào `localStorage` của trình duyệt vĩnh viễn!

### Cách 2: Đổi trực tiếp trên giao diện
1. Mở trang web Vercel: `https://chatpulse.vercel.app`.
2. Dưới nút đăng nhập, nhấp vào dòng chữ:
   `Backend: localhost:8080 ⚙️`
3. Một hộp thoại sẽ hiện ra, bạn chỉ cần dán link Render của mình vào:
   `https://chatpulse-api.onrender.com`
4. Nhấn **OK**, trang sẽ tự động tải lại và kết nối ngay lập tức!

---

## 🎯 Đăng nhập và Trải nghiệm Live

Bây giờ bạn có thể mở link Vercel trên điện thoại hoặc chia sẻ cho bạn bè đăng nhập cùng một lúc vào phòng chat:

| Tài khoản | Mật khẩu | Vai trò |
|---|---|---|
| `admin` | `admin123` | System Administrator (Quản trị viên) |
| `john_doe` | `user123` | Thành viên tiêu chuẩn |
| `jane_doe` | `user123` | Thành viên tiêu chuẩn |

### Các tính năng hoạt động trực tiếp 24/7 trên Cloud:
- ✅ **Chat thời gian thực (Real-time)** qua WebSocket STOMP (trên cả PC và Mobile).
- ✅ **Chỉnh sửa tin nhắn** (Edit Message với huy hiệu `(edited)`).
- ✅ **Ghim tin nhắn** (Pin Message với banner trượt và nhấp nháy định vị).
- ✅ **Thả cảm xúc emoji** (Reactions 👍 ❤️ 😂 😮 😢 😡).
- ✅ **Trả lời trích dẫn tin nhắn** (Reply quoting).
- ✅ **Thông báo người dùng đang soạn thảo** (Typing indicator).
- ✅ **Giao diện chuẩn Dark / Light Mode** sang trọng.

