# ChatPulse — Frontend UI/UX Design Specification
**Powered by `ui-ux-pro-max` Design Intelligence System**

---

## 1. Executive Summary & Design Vision

**ChatPulse** is a modern, high-performance real-time messaging and collaboration web application built to connect seamlessly with the Spring Boot WebSocket & REST backend.

### Core Design Philosophy: Modern Swiss Minimalism + Glassmorphism
* **Precision & Clarity (Swiss Style):** Clear information hierarchy, high readability typography (`Plus Jakarta Sans`), strict grid alignment, and efficient utilization of screen real estate.
* **Tactile Depth (Glassmorphism & Micro-elevations):** Frosted glass surfaces (`backdrop-filter: blur(12px)`), translucent layers with 1px hairline borders (`rgba(255,255,255,0.08)` / `rgba(0,0,0,0.06)`), and subtle ambient shadows for depth without visual clutter.
* **Fluid Responsiveness:** Micro-interactions (150ms–250ms transitions), spring-based modal entrances, bouncing typing indicators, and seamless dark/light theme switching.

---

## 2. Design Dials Configuration (`ui-ux-pro-max`)

| Dial | Setting | Value | Implementation Impact |
|---|:---:|---|---|
| **Variance** | `8 / 10` | Bold / Asymmetric | Modern asymmetric cards, visual accent highlights on active chats, distinct bubble contours for sender vs receiver. |
| **Motion** | `6 / 10` | Standard Fluid | Staggered conversation list entrance, springy modal pops (`cubic-bezier(0.16, 1, 0.3, 1)`), smooth auto-scroll. Honors `prefers-reduced-motion`. |
| **Density** | `7 / 10` | Information Dense | Compact 3-column messenger layout, 8px/12px inner element spacing, optimized message thread scrolling for high-throughput messaging. |

---

## 3. Design Tokens & Color Palette

### 3.1. Color Roles & Palette Mapping

```css
:root {
  /* Brand Accents */
  --color-primary: #2563EB;             /* Messenger Electric Blue */
  --color-primary-hover: #1D4ED8;
  --color-primary-subtle: rgba(37, 99, 235, 0.12);
  --color-on-primary: #FFFFFF;

  --color-secondary: #6366F1;           /* Indigo Accent */
  --color-secondary-subtle: rgba(99, 102, 241, 0.12);

  --color-accent: #059669;              /* Presence Emerald Green */
  --color-accent-subtle: rgba(5, 150, 105, 0.15);
  --color-on-accent: #FFFFFF;

  --color-destructive: #DC2626;         /* Crimson Red */
  --color-destructive-hover: #B91C1C;
  --color-destructive-subtle: rgba(220, 38, 38, 0.12);

  /* Light Mode Surfaces */
  --color-bg-app: #F8FAFC;
  --color-bg-surface: #FFFFFF;
  --color-bg-elevated: #F1F5F9;
  --color-bg-subtle: #E2E8F0;
  --color-border: #E2E8F0;
  --color-border-subtle: #EDF2F7;

  /* Typography */
  --color-text-primary: #0F172A;
  --color-text-secondary: #475569;
  --color-text-muted: #94A3B8;

  /* Chat Bubbles */
  --bubble-incoming-bg: #FFFFFF;
  --bubble-incoming-text: #0F172A;
  --bubble-incoming-border: #E2E8F0;
  --bubble-outgoing-bg: #2563EB;
  --bubble-outgoing-text: #FFFFFF;

  /* Glassmorphism */
  --glass-bg: rgba(255, 255, 255, 0.75);
  --glass-border: rgba(255, 255, 255, 0.35);
  --glass-blur: 14px;
}

[data-theme="dark"] {
  /* Dark Mode Surfaces */
  --color-bg-app: #0B0F19;              /* Deep Midnight Blue-Black */
  --color-bg-surface: #111827;          /* Slate 900 Surface */
  --color-bg-elevated: #1E293B;         /* Slate 800 */
  --color-bg-subtle: #334155;
  --color-border: #1F2937;
  --color-border-subtle: #374151;

  /* Typography */
  --color-text-primary: #F8FAFC;
  --color-text-secondary: #94A3B8;
  --color-text-muted: #64748B;

  /* Chat Bubbles */
  --bubble-incoming-bg: #1E293B;
  --bubble-incoming-text: #F8FAFC;
  --bubble-incoming-border: #334155;
  --bubble-outgoing-bg: #2563EB;
  --bubble-outgoing-text: #FFFFFF;

  /* Glassmorphism */
  --glass-bg: rgba(17, 24, 39, 0.75);
  --glass-border: rgba(255, 255, 255, 0.08);
  --glass-blur: 14px;
}
```

### 3.2. Typography

* **Font Family:** `Plus Jakarta Sans`, sans-serif (Google Fonts)
* **Weights:** `400` (Regular), `500` (Medium), `600` (SemiBold), `700` (Bold)
* **Hierarchy:**
  * App Header / Brand: `18px`, Weight 700, Letter spacing `-0.02em`
  * Chat Title / User Name: `15px`, Weight 600
  * Message Body: `14px`, Weight 400, Line height `1.5`
  * Secondary Metadata / Timestamps: `12px`, Weight 500
  * Badges & Tags: `11px`, Weight 600, Text transform uppercase

### 3.3. Spacing, Borders & Shadows

* **Spacing Scale (4/8pt Rhythm):** `4px`, `8px`, `12px`, `16px`, `20px`, `24px`, `32px`
* **Border Radii:**
  * Small (Buttons, badges): `8px`
  * Medium (Inputs, message bubbles, cards): `14px`
  * Large (Modals, drawers): `20px`
  * Circular (Avatars, pills, status dots): `9999px`
* **Shadows:**
  * `--shadow-sm`: `0 1px 2px rgba(0, 0, 0, 0.06)`
  * `--shadow-md`: `0 4px 12px rgba(0, 0, 0, 0.08)`
  * `--shadow-lg`: `0 12px 32px rgba(0, 0, 0, 0.16)`
  * `--shadow-glow`: `0 0 16px rgba(37, 99, 235, 0.35)`

---

## 4. Layout & Information Architecture

```
+--------------------------------------------------------------------------------------------------------+
|                                              CHATPULSE APP                                             |
+----+-----------------------------+----------------------------------------------+----------------------+
|    | [🔍 Search chats...       ] | 💬 General Team Chat    🟢 Online   [📞][📹] | Conversation Info    |
| ⚙️ | All (12) | Direct | Groups  | -------------------------------------------- | -------------------- |
| 🔔 |                             |  (Yesterday)                                 | 👥 4 Members         |
| 💬 | 🟢 John Doe                 |  [John Doe]: Hey everyone, check out API!    |  • Admin (Owner)     |
| 👥 |    "Sounds good, see you..."|  10:24 AM                                    |  • John Doe (Member) |
| 👤 |                             |                                              |  • Jane Doe (Member) |
|    | 🔵 Product Design Team (5)  |  [You]: Looks great, deploying now. ✓✓      |                      |
|    |    "Jane: Specs updated"    |  10:26 AM                                    | [+ Add Member]       |
| 🌓 |                             |                                              |                      |
|    | ⚪ Jane Doe                 |  ✍️ Jane Doe is typing...                    | 📁 Shared Media (12) |
| 🚪 |    "Sent file attachment"   | -------------------------------------------- |                      |
|    |                             | [📎] [Type a message...]                [🚀] | [🚪 Leave Group]     |
+----+-----------------------------+----------------------------------------------+----------------------+
  64px             320px                               Flex-1                                280px (Toggleable)
```

### 4.1. The 4 Functional Columns

1. **Navigation Rail (64px width, fixed left):**
   * Brand icon with status glow.
   * Navigation items: Chat icon, Contacts icon, Settings icon.
   * Theme switcher button (Dark / Light toggle with SVG animation).
   * User profile avatar with active online presence indicator and logout trigger.
2. **Conversations Sidebar (320px width):**
   * Real-time search filter with quick clear.
   * Pill tab filters: `All`, `Direct (1-on-1)`, `Groups`.
   * Floating "New Chat / Group" button with modal launcher.
   * Conversation list item with:
     * User/Group Avatar + dynamic gradient initials fallback.
     * Online status indicator ring.
     * Conversation Title + Member count for groups.
     * Last message preview with sender name.
     * Formatted timestamp (e.g. `10:45 AM`, `Yesterday`).
     * Unread message badge.
3. **Active Chat Stage (Flex-1 width):**
   * **Header:** Title, conversation type badge, online status / participant presence, quick call/video placeholders, search in chat, and toggle button for details drawer.
   * **Message Scroll Area:**
     * Auto-scroll with scroll-to-bottom floating button when scrolled up.
     * Sticky date separators (`Today`, `Yesterday`, `MM/DD/YYYY`).
     * Incoming & outgoing message bubbles with distinct shapes, high contrast text, and subtle shadows.
     * Group chat sender labels with distinct colors.
     * Read receipts: single checkmark (sent) vs double blue checkmarks (delivered/read).
     * Hover action bar: Copy message text, Quote/Reply, and Delete (for current user's messages).
     * **Typing Indicator**: Floating animated speech bubble with 3-dot harmonic bounce.
   * **Message Input Bar:**
     * Attachment button (`+` or paperclip SVG).
     * Emoji picker launcher.
     * Multi-line expanding textarea with keyboard shortcuts (`Enter` sends, `Shift+Enter` newline).
     * Animated Send button (`paper-plane-tilt` Phosphor SVG).
4. **Contextual Info Drawer (280px width, collapsible):**
   * Group/Direct chat profile card with editable title for Admins.
   * Member list with distinct badges for `OWNER`, `ADMIN`, `MEMBER`.
   * "Add Member" action triggering search modal.
   * Danger zone actions: "Leave Group", "Delete Conversation" (for owners).

---

## 5. WebSocket & Real-Time Interaction Model

### 5.1. Protocol & Endpoints
* **STOMP Broker Endpoint:** `ws://localhost:8080/ws` (with SockJS client fallback).
* **Connection Handshake:**
  * Sends STOMP `CONNECT` frame with header `Authorization: Bearer <JWT_ACCESS_TOKEN>`.
  * Visual connection badge in UI: `🟢 Connected (Real-Time)`, `🟡 Reconnecting...`, `🔴 Offline / Demo Mode`.

### 5.2. Destination Mappings

| Action | STOMP Channel | Direction | Payload Example |
|---|---|:---:|---|
| **Receive Message** | `/topic/conversation/{conversationId}` | Subscribe | `{ id: 101, senderUsername: "jane_doe", content: "Hello!", createdAt: "..." }` |
| **Send Message** | `/app/chat.sendMessage` | Send | `{ conversationId: 1, content: "Hello!", type: "TEXT" }` |
| **Receive Typing** | `/topic/conversation/{conversationId}/typing` | Subscribe | `{ conversationId: 1, userId: 2, username: "jane_doe", typing: true }` |
| **Broadcast Typing** | `/app/chat.typing` | Send | `{ conversationId: 1, typing: true }` |
| **Presence Status** | `/topic/user/status` | Subscribe | `{ username: "john_doe", status: "ONLINE" \| "OFFLINE", lastSeenAt: "..." }` |

---

## 6. Accessibility & Quality Rules (From `ui-ux-pro-max`)

1. **Zero Emoji As Structural Icons:**
   * All navigation, buttons, and status icons strictly use standard SVG vector graphics (Phosphor & Lucide families).
2. **Accessible Color Contrast:**
   * Body text contrast strictly exceeds 4.5:1 against light and dark backgrounds.
   * Muted timestamps and captions maintain at least 3.5:1.
3. **Focus & Keyboard Navigation:**
   * Visible, high-contrast focus rings (`outline: 2px solid var(--color-primary); outline-offset: 2px;`).
   * Escape key dismisses modals and drawers.
   * `tabindex="0"` on all interactive custom cards and list items.
4. **Accessible Forms & Alerts:**
   * ARIA labels on all icon-only buttons (`aria-label="Send message"`, `aria-label="Toggle theme"`).
   * Contextual live region for incoming message announcements (`aria-live="polite"`).
   * `role="status"` for online presence changes.
5. **Reduced Motion Support:**
   * Respects `@media (prefers-reduced-motion: reduce)` by disabling non-essential layout transforms and transitions.
