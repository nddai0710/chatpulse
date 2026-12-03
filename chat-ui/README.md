# ChatPulse — Modern Frontend Web App
**Thiết kế với UI/UX Pro Max Intelligence**

Ứng dụng Frontend cho Real-time Chat Service kết nối với Spring Boot WebSocket & REST API.

---

## 🎨 Đặc điểm thiết kế (UI/UX Pro Max)
- **Phong cách:** Swiss Minimalism kết hợp Modern Glassmorphism.
- **Hệ màu:** Primary `#2563EB` (Electric Blue), Online status `#059669` (Emerald), Dark mode OLED surface `#080C14` / `#111827`.
- **Typography:** `Plus Jakarta Sans` (Google Fonts) sắc nét, hiện đại.
- **Dark & Light Mode:** Nút chuyển đổi nhanh Dark/Light trực tiếp trên navigation rail.
- **Không dùng emoji làm structural icon:** Sử dụng 100% SVG vector Phosphor/Lucide chuẩn accessibility.
- **Đầy đủ micro-interactions:** Typing indicator 3-dot bounce, presence pulse glow, hover cards, spring modals.

---

## 🚀 Cách khởi chạy Frontend

### Cách 1: Chạy qua npm
```bash
cd d:\ProjectJava\chat-ui
npm run dev
```
Sau đó mở trình duyệt tại: `http://localhost:3000`

### Cách 2: Mở trực tiếp hoặc dùng Python Simple Server
```bash
python -m http.server 3000 --directory "d:\ProjectJava\chat-ui"
```

---

## 🔑 Tài khoản mẫu (Preset Accounts)
Trên màn hình đăng nhập, bạn có thể click chọn nhanh 1 trong 3 tài khoản mẫu:
1. **John Doe**: `john_doe` / `user123` (Role: User)
2. **Jane Doe**: `jane_doe` / `user123` (Role: User)
3. **System Admin**: `admin` / `admin123` (Role: Admin)

---

## 🔌 Tích hợp Backend
- **REST Endpoints:** `http://localhost:8080` (Authentication, Conversation CRUD, Message History, User search).
- **WebSocket Broker:** `ws://localhost:8080/ws` (STOMP Protocol over SockJS).
- **Auto-fallback:** Nếu Spring Boot Backend chưa khởi động, giao diện tự động chuyển sang **Demo Mode** để bạn có thể trải nghiệm toàn bộ UI/UX, chat thử, tạo nhóm, chuyển theme mà không gặp lỗi!
