/* ==========================================================================
   ChatPulse Main Application Controller
   Coordinates State, API, WebSocket and UI
   ========================================================================== */

import { state } from './state.js';
import { api } from './api.js';
import { wsManager } from './websocket.js';
import { CONFIG, PRESET_USERS } from './config.js';
import { EMOJI_CATEGORIES, searchEmojis } from './emojis.js';
import {
  renderConversationsList,
  renderActiveChat,
  renderMessages,
  renderPinnedBar,
  renderTyping,
  renderDrawer,
  showToast
} from './ui.js';

let typingTimeout = null;
let activeReply = null;
let activeEdit = null;
let isStateSubscribed = false;

function setReplyTarget(messageId, senderName, content) {
  clearEditTarget();
  activeReply = { messageId, senderName, content };
  const bar = document.getElementById('reply-preview-bar');
  const senderEl = document.getElementById('reply-preview-sender');
  const textEl = document.getElementById('reply-preview-text');
  const textarea = document.getElementById('chat-textarea');

  if (bar && senderEl && textEl) {
    senderEl.textContent = senderName;
    textEl.textContent = content || '[Tệp đính kèm]';
    bar.style.display = 'flex';
  }
  textarea?.focus();
}

function clearReplyTarget() {
  activeReply = null;
  const bar = document.getElementById('reply-preview-bar');
  if (bar) bar.style.display = 'none';
}

function setEditTarget(messageId, content) {
  clearReplyTarget();
  activeEdit = { messageId, originalContent: content };
  const bar = document.getElementById('edit-preview-bar');
  const textEl = document.getElementById('edit-preview-text');
  const textarea = document.getElementById('chat-textarea');

  if (bar && textEl) {
    textEl.textContent = content;
    bar.style.display = 'flex';
  }
  if (textarea) {
    textarea.value = content;
    textarea.style.height = 'auto';
    textarea.style.height = Math.min(textarea.scrollHeight, 120) + 'px';
    textarea.focus();
    textarea.selectionStart = textarea.selectionEnd = textarea.value.length;
  }
}

function clearEditTarget() {
  activeEdit = null;
  const bar = document.getElementById('edit-preview-bar');
  if (bar) bar.style.display = 'none';
  const textarea = document.getElementById('chat-textarea');
  if (textarea && textarea.value) {
    textarea.value = '';
    textarea.style.height = 'auto';
  }
}

document.addEventListener('DOMContentLoaded', async () => {
  initTheme();
  initAuthEvents();
  initNavigationEvents();
  initChatInputEvents();
  initEmojiPicker();
  initModalEvents();
  initWebSocketEvents();

  // If already logged in, boot app
  if (state.currentUser && state.token) {
    await bootApp();
  } else {
    showAuthOverlay(true);
  }
});

/* ==========================================================================
   Theme Initialization
   ========================================================================== */
function initTheme() {
  const currentTheme = state.theme;
  document.documentElement.setAttribute('data-theme', currentTheme);
  updateThemeIcon(currentTheme);

  document.getElementById('theme-toggle-btn')?.addEventListener('click', () => {
    const nextTheme = state.theme === 'dark' ? 'light' : 'dark';
    state.setTheme(nextTheme);
    updateThemeIcon(nextTheme);
  });
}

function updateThemeIcon(theme) {
  const btn = document.getElementById('theme-toggle-btn');
  if (!btn) return;
  if (theme === 'dark') {
    btn.innerHTML = `
      <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
        <circle cx="12" cy="12" r="5"></circle>
        <line x1="12" y1="1" x2="12" y2="3"></line>
        <line x1="12" y1="21" x2="12" y2="23"></line>
        <line x1="4.22" y1="4.22" x2="5.64" y2="5.64"></line>
        <line x1="18.36" y1="18.36" x2="19.78" y2="19.78"></line>
        <line x1="1" y1="12" x2="3" y2="12"></line>
        <line x1="21" y1="12" x2="23" y2="12"></line>
        <line x1="4.22" y1="19.78" x2="5.64" y2="18.36"></line>
        <line x1="18.36" y1="5.64" x2="19.78" y2="4.22"></line>
      </svg>
    `;
    btn.setAttribute('title', 'Chuyển sang chế độ sáng');
  } else {
    btn.innerHTML = `
      <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
        <path d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z"></path>
      </svg>
    `;
    btn.setAttribute('title', 'Chuyển sang chế độ tối');
  }
}

/* ==========================================================================
   Auth Handlers & Fast Switcher
   ========================================================================== */
function showAuthOverlay(show = true) {
  const overlay = document.getElementById('auth-overlay');
  if (!overlay) return;
  if (show) {
    overlay.classList.remove('hidden');
  } else {
    overlay.classList.add('hidden');
  }
}

function initAuthEvents() {
  // Update Backend display in Auth Footer
  const backendDisplay = document.getElementById('auth-backend-url-display');
  if (backendDisplay) {
    try {
      const parsed = new URL(CONFIG.API_BASE_URL);
      backendDisplay.textContent = parsed.host;
    } catch {
      backendDisplay.textContent = CONFIG.API_BASE_URL;
    }
  }

  document.getElementById('auth-backend-info')?.addEventListener('click', () => {
    const current = localStorage.getItem('chatpulse_backend_url') || CONFIG.API_BASE_URL;
    const input = prompt('Nhập địa chỉ Backend API (ví dụ: https://chatpulse-api-dddm.onrender.com):', current);
    if (input !== null) {
      const clean = input.trim().replace(/\/+$/, '');
      if (clean) {
        localStorage.setItem('chatpulse_backend_url', clean);
      } else {
        localStorage.removeItem('chatpulse_backend_url');
      }
      window.location.reload();
    }
  });

  // Quick user chips
  document.querySelectorAll('.quick-user-card').forEach(card => {
    card.addEventListener('click', async () => {
      const username = card.getAttribute('data-username');
      const preset = PRESET_USERS.find(u => u.username === username);
      if (preset) {
        await executeLogin(preset.username, preset.password, preset);
      }
    });
  });

  // Switcher Tabs between Sign In, Sign Up, and Email OTP Verify
  const tabLogin = document.getElementById('tab-auth-login');
  const tabSignup = document.getElementById('tab-auth-signup');
  const loginForm = document.getElementById('auth-form');
  const signupForm = document.getElementById('signup-form');
  const verifyForm = document.getElementById('verify-email-form');
  const verifyEmailInput = document.getElementById('verify-email-input');
  const verifyOtpInput = document.getElementById('verify-otp-input');
  let pendingRegisteredUsername = '';

  function showAuthForm(mode) {
    if (!loginForm || !signupForm || !verifyForm) return;
    tabLogin?.classList.toggle('active', mode === 'login');
    tabSignup?.classList.toggle('active', mode === 'signup');
    loginForm.style.display = mode === 'login' ? 'flex' : 'none';
    signupForm.style.display = mode === 'signup' ? 'flex' : 'none';
    verifyForm.style.display = mode === 'verify' ? 'flex' : 'none';
  }

  function openVerifyEmailFlow(email = '') {
    showAuthForm('verify');
    if (verifyEmailInput && email) {
      verifyEmailInput.value = email;
    }
    if (verifyOtpInput) {
      verifyOtpInput.value = '';
      verifyOtpInput.focus();
    }
  }

  tabLogin?.addEventListener('click', () => showAuthForm('login'));
  tabSignup?.addEventListener('click', () => showAuthForm('signup'));

  document.getElementById('open-verify-email-link')?.addEventListener('click', () => {
    openVerifyEmailFlow(verifyEmailInput?.value || '');
  });

  document.getElementById('back-to-login-btn')?.addEventListener('click', () => {
    showAuthForm('login');
  });

  // Standard Login Form
  loginForm?.addEventListener('submit', async (e) => {
    e.preventDefault();
    const username = document.getElementById('auth-username').value.trim();
    const password = document.getElementById('auth-password').value.trim();
    if (!username || !password) return;

    await executeLogin(username, password);
  });

  // Sign Up Form Submit (Real Email + OTP Verification)
  signupForm?.addEventListener('submit', async (e) => {
    e.preventDefault();
    const firstName = document.getElementById('signup-firstname').value.trim();
    const lastName = document.getElementById('signup-lastname').value.trim();
    const username = document.getElementById('signup-username').value.trim();
    const email = document.getElementById('signup-email').value.trim();
    const phone = document.getElementById('signup-phone').value.trim();
    const password = document.getElementById('signup-password').value.trim();
    const gender = document.getElementById('signup-gender').value;

    const submitBtn = document.getElementById('signup-submit-btn');
    if (submitBtn) submitBtn.disabled = true;

    try {
      const res = await api.signUp({ firstName, lastName, username, email, phone, password, gender });
      pendingRegisteredUsername = res?.data?.username || username;
      const targetEmail = res?.data?.email || email;
      showToast(res?.message || 'Mã xác thực OTP đã được gửi tới email của bạn.', 'success');
      openVerifyEmailFlow(targetEmail);
    } catch (err) {
      showToast(err.message || 'Đăng ký thất bại', 'error');
    } finally {
      if (submitBtn) submitBtn.disabled = false;
    }
  });

  // Verify Email OTP Form Submit
  verifyForm?.addEventListener('submit', async (e) => {
    e.preventDefault();
    const email = verifyEmailInput?.value.trim();
    const code = verifyOtpInput?.value.trim();
    if (!email || !code) return;

    const submitBtn = document.getElementById('verify-submit-btn');
    if (submitBtn) submitBtn.disabled = true;

    try {
      const res = await api.verifyEmail(email, code);
      showToast(res?.message || 'Xác thực email thành công! Bạn có thể đăng nhập ngay.', 'success');
      showAuthForm('login');
      const authUserInput = document.getElementById('auth-username');
      const authPassInput = document.getElementById('auth-password');
      if (authUserInput && pendingRegisteredUsername) {
        authUserInput.value = pendingRegisteredUsername;
      }
      if (authPassInput) {
        authPassInput.value = '';
        authPassInput.focus();
      }
    } catch (err) {
      showToast(err.message || 'Xác thực email thất bại', 'error');
    } finally {
      if (submitBtn) submitBtn.disabled = false;
    }
  });

  // Resend Verification OTP
  document.getElementById('resend-otp-btn')?.addEventListener('click', async () => {
    const email = verifyEmailInput?.value.trim();
    if (!email) {
      showToast('Vui lòng nhập email trước khi gửi lại mã OTP', 'error');
      verifyEmailInput?.focus();
      return;
    }

    const resendBtn = document.getElementById('resend-otp-btn');
    if (resendBtn) resendBtn.disabled = true;
    try {
      const res = await api.resendVerification(email);
      showToast(res?.message || 'Đã gửi lại mã OTP tới email của bạn.', 'info');
    } catch (err) {
      showToast(err.message || 'Không thể gửi lại mã OTP', 'error');
    } finally {
      if (resendBtn) resendBtn.disabled = false;
    }
  });

  // Logout Button
  document.getElementById('logout-btn')?.addEventListener('click', () => {
    wsManager.disconnect();
    api.clearTokens();
    state.setCurrentUser(null, null);
    state.setActiveConversation(null);
    state.setMessages([]);
    showToast('Đã đăng xuất', 'info');
    showAuthOverlay(true);
  });

  // Token lifecycle events from ApiClient
  window.addEventListener('chatpulse:tokenRefreshed', (e) => {
    const newAccessToken = e.detail?.accessToken;
    if (newAccessToken) {
      state.token = newAccessToken;
      if (!wsManager.isConnected && !state.isDemoMode) {
        wsManager.connect(newAccessToken);
      }
    }
  });

  window.addEventListener('chatpulse:sessionExpired', () => {
    wsManager.disconnect();
    state.setCurrentUser(null, null);
    state.setActiveConversation(null);
    state.setMessages([]);
    showToast('Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.', 'error');
    showAuthOverlay(true);
  });
}

async function executeLogin(username, password, fallbackUser = null) {
  const btn = document.getElementById('auth-submit-btn');
  if (btn) btn.disabled = true;

  try {
    const res = await api.login(username, password);
    let user = fallbackUser || res.user;

    // Fetch actual profile from backend if not mock mode
    if (!res.isDemo) {
      const profile = await api.getProfile();
      if (profile) {
        user = {
          id: profile.id,
          username: profile.username,
          firstName: profile.firstName,
          lastName: profile.lastName,
          fullName: `${profile.firstName} ${profile.lastName}`.trim() || profile.username,
          email: profile.email,
          phone: profile.phone,
          gender: profile.gender,
          role: profile.userType || 'User',
          avatarUrl: profile.avatarUrl
        };
      }
    }

    if (!user) {
      user = {
        id: username === 'admin' ? 1 : (username === 'john_doe' ? 2 : 3),
        username,
        firstName: username,
        lastName: '',
        fullName: username,
        role: username === 'admin' ? 'Admin' : 'User'
      };
    }

    state.setCurrentUser(user, res.token);
    state.setDemoMode(res.isDemo);

    showToast(`Chào mừng trở lại, ${user.fullName || user.username}!`, 'success');
    showAuthOverlay(false);
    await bootApp();
  } catch (err) {
    showToast(err.message || 'Đăng nhập thất bại', 'error');
  } finally {
    if (btn) btn.disabled = false;
  }
}

/* ==========================================================================
   Application Bootstrapper
   ========================================================================== */
async function bootApp() {
  updateUserRailProfile();

  // Connect WebSocket STOMP
  wsManager.connect(state.token);

  // Load conversations from API / Mock
  const convs = await api.getConversations();
  state.setConversations(convs);

  // Subscribe state listeners once for automatic re-renders
  if (!isStateSubscribed) {
    state.subscribe('conversations', renderConversationsList);
    state.subscribe('filter', renderConversationsList);
    state.subscribe('search', renderConversationsList);
    state.subscribe('activeConversation', renderActiveChat);
    state.subscribe('messages', renderMessages);
    state.subscribe('messagesPrepend', () => renderMessages({ preserveScroll: true }));
    state.subscribe('typing', ({ conversationId, typingUsers }) => {
      if (state.activeConversationId === conversationId) {
        renderTyping(typingUsers);
      }
    });
    isStateSubscribed = true;
  }

  renderConversationsList();

  // Select first conversation by default if none selected
  if (!state.activeConversationId && convs.length > 0) {
    await selectConversation(convs[0].id);
  }
}

function updateUserRailProfile() {
  const user = state.currentUser;
  const avatarSlot = document.getElementById('rail-user-avatar');
  if (user && avatarSlot) {
    const initials = (user.fullName || user.username || 'U')
      .split(' ')
      .map(p => p[0])
      .slice(0, 2)
      .join('')
      .toUpperCase();
    avatarSlot.textContent = initials;
    avatarSlot.parentElement.setAttribute('title', `${user.fullName || user.username} (${user.role || 'User'})`);
  }
}

/* ==========================================================================
   Navigation & Conversation Selection
   ========================================================================== */
function initNavigationEvents() {
  // Filter tabs (All, Direct, Groups)
  document.querySelectorAll('.filter-tab').forEach(tab => {
    tab.addEventListener('click', () => {
      document.querySelectorAll('.filter-tab').forEach(t => t.classList.remove('active'));
      tab.classList.add('active');
      state.setFilter(tab.getAttribute('data-filter'));
    });
  });

  // Search input
  const searchInput = document.getElementById('conversations-search-input');
  const clearBtn = document.getElementById('search-clear-btn');

  searchInput?.addEventListener('input', (e) => {
    const val = e.target.value;
    state.setSearchQuery(val);
    if (clearBtn) {
      clearBtn.style.display = val ? 'block' : 'none';
    }
  });

  clearBtn?.addEventListener('click', () => {
    if (searchInput) {
      searchInput.value = '';
      searchInput.focus();
    }
    state.setSearchQuery('');
    clearBtn.style.display = 'none';
  });

  // Conversation list delegation
  const listContainer = document.getElementById('conversations-list-container');
  listContainer?.addEventListener('click', async (e) => {
    const item = e.target.closest('.conversation-item');
    if (item) {
      const convId = Number(item.getAttribute('data-id'));
      await selectConversation(convId);
    }
  });

  // Drawer toggle
  document.getElementById('toggle-drawer-btn')?.addEventListener('click', () => {
    state.toggleDrawer();
    renderDrawer(state.getActiveConversation());
  });

  document.getElementById('drawer-close-btn')?.addEventListener('click', () => {
    state.toggleDrawer();
    renderDrawer(state.getActiveConversation());
  });

  // User Profile Modal Trigger
  const railProfileBtn = document.getElementById('rail-user-profile-btn');
  const profileModal = document.getElementById('user-profile-modal');

  railProfileBtn?.addEventListener('click', async () => {
    let user = state.currentUser;
    // Attempt to refresh profile from backend if online
    if (state.token && !state.isDemoMode) {
      const fresh = await api.getProfile();
      if (fresh) user = { ...user, ...fresh };
    }

    if (!user) return;

    const nameEl = document.getElementById('modal-profile-name');
    const userEl = document.getElementById('modal-profile-username');
    const roleEl = document.getElementById('modal-profile-role');
    const emailEl = document.getElementById('modal-profile-email');
    const phoneEl = document.getElementById('modal-profile-phone');
    const genderEl = document.getElementById('modal-profile-gender');
    const statusEl = document.getElementById('modal-profile-status');
    const avatarEl = document.getElementById('modal-profile-avatar');

    if (nameEl) nameEl.textContent = `${user.firstName || ''} ${user.lastName || ''}`.trim() || user.username;
    if (userEl) userEl.textContent = `@${user.username}`;
    if (roleEl) roleEl.textContent = user.role || user.userType || 'Thành viên';
    if (emailEl) emailEl.textContent = user.email || 'Chưa cập nhật';
    if (phoneEl) phoneEl.textContent = user.phone || 'Chưa cập nhật';
    if (genderEl) {
      const genderLabel = user.gender === 'MALE' ? 'Nam' : user.gender === 'FEMALE' ? 'Nữ' : 'Khác';
      genderEl.textContent = genderLabel;
    }
    if (statusEl) statusEl.textContent = (!user.status || user.status === 'ACTIVE') ? 'Đang hoạt động' : user.status;

    if (avatarEl) {
      const initials = (user.firstName || user.username || 'U')[0].toUpperCase();
      avatarEl.textContent = initials;
    }

    profileModal?.classList.remove('hidden');
  });

  // Mobile Back Button
  document.getElementById('mobile-back-btn')?.addEventListener('click', () => {
    document.getElementById('app-root').classList.remove('mobile-chat-active');
  });
}

async function selectConversation(convId) {
  if (state.activeConversationId === convId) return;

  // Unsubscribe old conversation STOMP topics
  if (state.activeConversationId) {
    wsManager.unsubscribe(`/topic/conversation/${state.activeConversationId}`);
    wsManager.unsubscribe(`/topic/conversation/${state.activeConversationId}/typing`);
    wsManager.unsubscribe(`/topic/conversation/${state.activeConversationId}/read`);
    wsManager.unsubscribe(`/topic/conversation/${state.activeConversationId}/reaction`);
  }

  clearReplyTarget();
  clearEditTarget();
  state.setActiveConversation(convId);
  document.getElementById('app-root').classList.add('mobile-chat-active');

  // Clear unread in state & notify backend
  state.clearUnread(convId);
  api.markRead(convId);
  wsManager.sendMarkRead(convId);

  // Load messages & pinned messages
  const [msgPage, pinnedMsgs] = await Promise.all([
    api.getMessagesPage(convId, 1, 30),
    api.getPinnedMessages(convId)
  ]);
  state.setMessagePagination(msgPage.pageNumber, msgPage.totalPages);
  state.setMessages(msgPage.messages);
  state.setPinnedMessages(pinnedMsgs);

  // Subscribe to real-time messages and group events for this conversation
  wsManager.subscribe(`/topic/conversation/${convId}`, async (incoming) => {
    if (incoming && incoming.type === 'MESSAGE_EDITED') {
      state.editMessage(incoming.messageId, incoming.content, true, incoming.updatedAt);
      return;
    }
    if (incoming && incoming.type === 'MESSAGE_PINNED') {
      state.togglePinMessage(
        incoming.messageId,
        incoming.isPinned,
        incoming.pinnedAt,
        incoming.pinnedBy,
        incoming.pinnedByUsername
      );
      renderPinnedBar(0);
      renderDrawer(state.getActiveConversation());
      return;
    }
    if (incoming && incoming.type && (incoming.type.startsWith('CONVERSATION_') || incoming.type.startsWith('MEMBER_') || incoming.type.startsWith('ROLE_'))) {
      const freshConv = await api.getConversationDetail(convId);
      if (freshConv) {
        state.updateConversation(convId, freshConv);
        renderDrawer(freshConv);
      }
      return;
    }
    state.addMessage(incoming);
    // Auto mark as read if message belongs to currently active conversation
    api.markRead(convId);
    wsManager.sendMarkRead(convId);
  });

  // Subscribe to typing indicator for this conversation
  wsManager.subscribe(`/topic/conversation/${convId}/typing`, (notification) => {
    if (notification && notification.username !== state.currentUser?.username) {
      state.setTyping(convId, notification.username, notification.typing);
      setTimeout(() => {
        state.setTyping(convId, notification.username, false);
      }, 3000);
    }
  });

  // Subscribe to read receipts for this conversation
  wsManager.subscribe(`/topic/conversation/${convId}/read`, () => {
    state.markMessagesAsRead(convId);
  });

  // Subscribe to reactions for this conversation
  wsManager.subscribe(`/topic/conversation/${convId}/reaction`, (data) => {
    if (data && data.messageId) {
      state.updateMessageReactions(data.messageId, data.reactions);
    }
  });

  renderActiveChat();
}

/* ==========================================================================
   Chat Messaging & Typing Input Events
   ========================================================================== */
function initChatInputEvents() {
  const textarea = document.getElementById('chat-textarea');
  const sendBtn = document.getElementById('chat-send-btn');

  // Auto-focus textarea on container click
  document.querySelector('.input-box-container')?.addEventListener('click', (e) => {
    if (e.target !== sendBtn && !e.target.closest('.input-action-btn') && !e.target.closest('.send-btn')) {
      textarea?.focus();
    }
  });

  // Auto-resize textarea
  textarea?.addEventListener('input', () => {
    textarea.style.height = 'auto';
    textarea.style.height = Math.min(textarea.scrollHeight, 120) + 'px';

    // Send typing broadcast (throttled)
    if (state.activeConversationId) {
      if (!typingTimeout) {
        wsManager.sendTyping(state.activeConversationId, true);
      }
      clearTimeout(typingTimeout);
      typingTimeout = setTimeout(() => {
        wsManager.sendTyping(state.activeConversationId, false);
        typingTimeout = null;
      }, 2000);
    }
  });

  // Send on Enter (without Shift)
  textarea?.addEventListener('keydown', (e) => {
    if (e.key === 'Escape' && activeEdit) {
      e.preventDefault();
      clearEditTarget();
      return;
    }
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault();
      handleSendMessage();
    }
  });

  sendBtn?.addEventListener('click', handleSendMessage);

  // Message clicks delegation (Reactions & Delete)
  const messagesContainer = document.getElementById('chat-messages-container');

  async function loadOlderMessages() {
    const convId = state.activeConversationId;
    if (!convId || state.isLoadingOlderMessages || state.messagePage >= state.messageTotalPages) {
      return;
    }
    const activeSearch = document.getElementById('chat-msg-search-input')?.value.trim();
    if (activeSearch) {
      return;
    }

    state.isLoadingOlderMessages = true;
    const loaderBtn = document.getElementById('load-older-messages-btn');
    if (loaderBtn) {
      loaderBtn.disabled = true;
      loaderBtn.textContent = 'Đang tải...';
    }

    try {
      const nextPage = await api.getMessagesPage(convId, state.messagePage + 1, 30);
      if (state.activeConversationId === convId) {
        state.setMessagePagination(nextPage.pageNumber, nextPage.totalPages);
        state.prependMessages(nextPage.messages);
      }
    } finally {
      state.isLoadingOlderMessages = false;
    }
  }

  messagesContainer?.addEventListener('scroll', () => {
    if (messagesContainer.scrollTop < 60) {
      loadOlderMessages();
    }
  });

  messagesContainer?.addEventListener('click', async (e) => {
    const loadOlderBtn = e.target.closest('#load-older-messages-btn');
    if (loadOlderBtn) {
      await loadOlderMessages();
      return;
    }

    // Reply button click (from hover bar)
    const replyBtn = e.target.closest('.msg-action-btn.reply');
    if (replyBtn) {
      const msgId = Number(replyBtn.getAttribute('data-reply-id'));
      const sender = replyBtn.getAttribute('data-reply-sender');
      const content = replyBtn.getAttribute('data-reply-content');
      setReplyTarget(msgId, sender, content);
      return;
    }

    // Edit button click (from hover bar)
    const editBtn = e.target.closest('.msg-action-btn.edit');
    if (editBtn) {
      const msgId = Number(editBtn.getAttribute('data-edit-id'));
      const content = editBtn.getAttribute('data-edit-content');
      setEditTarget(msgId, content);
      return;
    }

    // Pin / Unpin button click (from hover bar)
    const pinBtn = e.target.closest('.msg-action-btn.pin');
    if (pinBtn) {
      const msgId = Number(pinBtn.getAttribute('data-pin-id'));
      try {
        const res = await api.togglePinMessage(msgId);
        state.togglePinMessage(
          msgId,
          res.isPinned,
          res.pinnedAt,
          res.pinnedBy,
          res.pinnedByUsername
        );
        renderPinnedBar(0);
        renderDrawer(state.getActiveConversation());
        showToast(res.isPinned ? 'Đã ghim tin nhắn' : 'Đã bỏ ghim tin nhắn', 'success');
      } catch (err) {
        showToast(err.message || 'Không thể cập nhật trạng thái ghim', 'error');
      }
      return;
    }

    // Quoted reply click (smooth scroll to original message)
    const quoteBox = e.target.closest('.message-reply-quote');
    if (quoteBox) {
      const targetId = quoteBox.getAttribute('data-target-msg-id');
      const targetRow = document.querySelector(`.message-row[data-message-id="${targetId}"]`);
      if (targetRow) {
        targetRow.scrollIntoView({ behavior: 'smooth', block: 'center' });
        targetRow.classList.add('highlight-pulse');
        setTimeout(() => targetRow.classList.remove('highlight-pulse'), 1800);
      } else {
        showToast('Tin nhắn được trả lời không nằm trong khung hiện tại', 'info');
      }
      return;
    }

    // Reaction choice click (from hover bar)
    const reactionChoiceBtn = e.target.closest('.reaction-choice-btn');
    if (reactionChoiceBtn) {
      const msgId = Number(reactionChoiceBtn.getAttribute('data-msg-id'));
      const emoji = reactionChoiceBtn.getAttribute('data-emoji');
      await handleToggleReaction(msgId, emoji);
      return;
    }

    // Reaction badge click (toggle existing reaction)
    const reactionBadge = e.target.closest('.reaction-badge');
    if (reactionBadge) {
      const msgId = Number(reactionBadge.getAttribute('data-msg-id'));
      const emoji = reactionBadge.getAttribute('data-emoji');
      await handleToggleReaction(msgId, emoji);
      return;
    }

    // Delete message
    const delBtn = e.target.closest('.msg-action-btn.delete');
    if (delBtn) {
      const msgId = Number(delBtn.getAttribute('data-del-id'));
      if (confirm('Bạn có chắc muốn xóa tin nhắn này không?')) {
        try {
          await api.deleteMessage(msgId);
          state.setMessages(state.messages.filter(m => m.id !== msgId));
          showToast('Đã xóa tin nhắn', 'info');
        } catch (err) {
          showToast(err.message || 'Không thể xóa tin nhắn', 'error');
        }
      }
    }
  });

  async function handleToggleReaction(msgId, emoji) {
    if (!msgId || !emoji || !state.activeConversationId) return;

    // Try WebSocket send first for real-time latency
    const sent = wsManager.sendReaction(state.activeConversationId, msgId, emoji);
    if (!sent) {
      // Fallback to REST API
      const updatedReactions = await api.reactMessage(msgId, emoji);
      if (updatedReactions) {
        state.updateMessageReactions(msgId, updatedReactions);
      }
    }
  }

  // In-Chat Message Search Toggle & Input
  const searchToggleBtn = document.getElementById('chat-search-toggle-btn');
  const searchBar = document.getElementById('chat-search-bar');
  const searchMsgInput = document.getElementById('chat-msg-search-input');
  const searchCloseBtn = document.getElementById('chat-msg-search-close-btn');

  searchToggleBtn?.addEventListener('click', () => {
    if (!state.activeConversationId) {
      showToast('Hãy chọn một cuộc trò chuyện trước', 'info');
      return;
    }
    const isVisible = searchBar.style.display !== 'none';
    searchBar.style.display = isVisible ? 'none' : 'flex';
    if (!isVisible) {
      searchMsgInput?.focus();
    }
  });

  searchCloseBtn?.addEventListener('click', async () => {
    searchBar.style.display = 'none';
    if (searchMsgInput) searchMsgInput.value = '';
    if (state.activeConversationId) {
      const msgPage = await api.getMessagesPage(state.activeConversationId, 1, 30);
      state.setMessagePagination(msgPage.pageNumber, msgPage.totalPages);
      state.setMessages(msgPage.messages);
    }
  });

  let searchTimeout = null;
  searchMsgInput?.addEventListener('input', (e) => {
    const keyword = e.target.value.trim();
    clearTimeout(searchTimeout);
    searchTimeout = setTimeout(async () => {
      if (!state.activeConversationId) return;
      if (!keyword) {
        const msgPage = await api.getMessagesPage(state.activeConversationId, 1, 30);
        state.setMessagePagination(msgPage.pageNumber, msgPage.totalPages);
        state.setMessages(msgPage.messages);
      } else {
        const results = await api.searchMessages(state.activeConversationId, keyword);
        state.setMessagePagination(1, 1);
        state.setMessages(results);
      }
    }, 300);
  });

  // File & Media Attachment
  const attachBtn = document.getElementById('attach-btn');
  const fileInput = document.getElementById('chat-file-input');

  attachBtn?.addEventListener('click', () => {
    if (!state.activeConversationId) {
      showToast('Hãy chọn một cuộc trò chuyện trước', 'info');
      return;
    }
    fileInput?.click();
  });

  fileInput?.addEventListener('change', async (e) => {
    const file = e.target.files?.[0];
    if (!file || !state.activeConversationId) return;
    fileInput.value = '';

    showToast('Đang tải tệp lên...', 'info');
    try {
      const uploadRes = await api.uploadFile(file);
      if (uploadRes && uploadRes.fileUrl) {
        const convId = state.activeConversationId;
        const msgType = uploadRes.messageType || 'FILE';
        const replyToId = activeReply ? activeReply.messageId : null;
        clearReplyTarget();
        const sentViaWs = wsManager.sendMessage(convId, uploadRes.fileUrl, msgType, replyToId);
        if (!sentViaWs) {
          const savedMsg = await api.sendMessage({
            conversationId: convId,
            content: uploadRes.fileUrl,
            type: msgType,
            replyToMessageId: replyToId
          });
          state.addMessage(savedMsg);
        }
        showToast('Đã gửi tệp đính kèm', 'success');
      }
    } catch (err) {
      showToast(err.message || 'Không thể tải tệp lên', 'error');
    }
  });

  // Cancel Reply Preview
  document.getElementById('reply-preview-cancel-btn')?.addEventListener('click', clearReplyTarget);

  // Cancel Edit Preview
  document.getElementById('edit-preview-cancel-btn')?.addEventListener('click', clearEditTarget);

  // Pinned Bar Navigation & Unpin
  const pinnedContent = document.getElementById('pinned-bar-content');
  pinnedContent?.addEventListener('click', () => {
    const targetId = pinnedContent.getAttribute('data-target-msg-id');
    if (targetId) {
      const targetRow = document.querySelector(`.message-row[data-message-id="${targetId}"]`);
      if (targetRow) {
        targetRow.scrollIntoView({ behavior: 'smooth', block: 'center' });
        targetRow.classList.add('highlight-pulse');
        setTimeout(() => targetRow.classList.remove('highlight-pulse'), 1800);
      } else {
        showToast('Tin nhắn ghim không nằm trong khung hiện tại', 'info');
      }
    }
  });

  const pinnedNextBtn = document.getElementById('pinned-bar-next-btn');
  pinnedNextBtn?.addEventListener('click', (e) => {
    e.stopPropagation();
    const bar = document.getElementById('pinned-message-bar');
    const pinned = state.getPinnedMessages() || [];
    if (pinned.length > 1) {
      const currIdx = Number(bar?.dataset.currentIndex || 0);
      const nextIdx = (currIdx + 1) % pinned.length;
      renderPinnedBar(nextIdx);
    }
  });

  const pinnedUnpinBtn = document.getElementById('pinned-bar-unpin-btn');
  pinnedUnpinBtn?.addEventListener('click', async (e) => {
    e.stopPropagation();
    const msgId = Number(pinnedUnpinBtn.dataset.pinId);
    if (msgId) {
      try {
        const res = await api.togglePinMessage(msgId);
        state.togglePinMessage(msgId, res.isPinned, res.pinnedAt, res.pinnedBy, res.pinnedByUsername);
        renderPinnedBar(0);
        renderDrawer(state.getActiveConversation());
        showToast('Đã bỏ ghim tin nhắn', 'info');
      } catch (err) {
        showToast(err.message || 'Không thể bỏ ghim tin nhắn', 'error');
      }
    }
  });

  // Drawer Pinned list clicks
  const drawerPinnedList = document.getElementById('drawer-pinned-list');
  drawerPinnedList?.addEventListener('click', async (e) => {
    const unpinTrigger = e.target.closest('.drawer-unpin-btn');
    if (unpinTrigger) {
      e.stopPropagation();
      const msgId = Number(unpinTrigger.getAttribute('data-unpin-id'));
      if (msgId) {
        try {
          const res = await api.togglePinMessage(msgId);
          state.togglePinMessage(msgId, res.isPinned, res.pinnedAt, res.pinnedBy, res.pinnedByUsername);
          renderPinnedBar(0);
          renderDrawer(state.getActiveConversation());
          showToast('Đã bỏ ghim tin nhắn', 'info');
        } catch (err) {
          showToast(err.message || 'Không thể bỏ ghim tin nhắn', 'error');
        }
      }
      return;
    }

    const item = e.target.closest('.drawer-pinned-item');
    if (item) {
      const targetId = item.getAttribute('data-target-msg-id');
      if (targetId) {
        const targetRow = document.querySelector(`.message-row[data-message-id="${targetId}"]`);
        if (targetRow) {
          targetRow.scrollIntoView({ behavior: 'smooth', block: 'center' });
          targetRow.classList.add('highlight-pulse');
          setTimeout(() => targetRow.classList.remove('highlight-pulse'), 1800);
        } else {
          showToast('Tin nhắn ghim không nằm trong khung hiện tại', 'info');
        }
      }
    }
  });
}

async function handleSendMessage() {
  const textarea = document.getElementById('chat-textarea');
  const content = textarea?.value.trim();
  const convId = state.activeConversationId;

  if (!content || !convId) return;

  textarea.value = '';
  textarea.style.height = 'auto';

  // Stop typing broadcast
  if (typingTimeout) {
    clearTimeout(typingTimeout);
    typingTimeout = null;
    wsManager.sendTyping(convId, false);
  }

  // Handle Edit mode
  if (activeEdit) {
    const editId = activeEdit.messageId;
    clearEditTarget();
    try {
      await api.editMessage(editId, content);
      state.editMessage(editId, content, true);
      showToast('Đã chỉnh sửa tin nhắn', 'success');
    } catch (err) {
      showToast(err.message || 'Không thể chỉnh sửa tin nhắn', 'error');
    }
    return;
  }

  const replyToId = activeReply ? activeReply.messageId : null;
  clearReplyTarget();

  // Attempt real-time STOMP send first, fallback to REST
  const sentViaWs = wsManager.sendMessage(convId, content, 'TEXT', replyToId);
  if (!sentViaWs) {
    const savedMsg = await api.sendMessage({
      conversationId: convId,
      content,
      type: 'TEXT',
      replyToMessageId: replyToId
    });
    state.addMessage(savedMsg);
  }
}

/* ==========================================================================
   Emoji Picker Controller
   ========================================================================== */
function initEmojiPicker() {
  const popover = document.getElementById('emoji-picker-popover');
  const toggleBtn = document.getElementById('emoji-picker-btn');
  const body = document.getElementById('emoji-picker-body');
  const searchInput = document.getElementById('emoji-search-input');
  const clearBtn = document.getElementById('emoji-search-clear-btn');
  const categoriesBar = document.getElementById('emoji-categories-bar');
  const previewChar = document.getElementById('emoji-preview-char');
  const previewName = document.getElementById('emoji-preview-name');
  const textarea = document.getElementById('chat-textarea');

  if (!popover || !toggleBtn || !body) return;

  let isRendered = false;

  function escapeHtml(str) {
    return String(str).replace(/[&<>"']/g, s => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[s]));
  }

  function renderCategoryEmojis() {
    let html = '';
    for (const cat of EMOJI_CATEGORIES) {
      html += `
        <div class="emoji-section-header" id="emoji-cat-heading-${cat.id}">
          ${cat.icon} ${cat.name}
        </div>
        <div class="emoji-grid">
          ${cat.emojis.map(e => `
            <button type="button" class="emoji-item-btn" data-emoji="${e.char}" data-name="${escapeHtml(e.name)}" title="${escapeHtml(e.name)}">
              ${e.char}
            </button>
          `).join('')}
        </div>
      `;
    }
    body.innerHTML = html;
    isRendered = true;
  }

  function renderSearchResults(query) {
    const results = searchEmojis(query);
    if (results.length === 0) {
      body.innerHTML = `
        <div style="text-align: center; padding: 40px 16px; color: var(--color-text-muted); font-size: 13px;">
          <div style="font-size: 28px; margin-bottom: 8px;">🔍</div>
          <div>Không tìm thấy biểu tượng phù hợp với "<strong>${escapeHtml(query)}</strong>"</div>
        </div>
      `;
      return;
    }

    body.innerHTML = `
      <div class="emoji-section-header">
        Kết quả tìm kiếm (${results.length})
      </div>
      <div class="emoji-grid">
        ${results.map(e => `
          <button type="button" class="emoji-item-btn" data-emoji="${e.char}" data-name="${escapeHtml(e.name)}" title="${escapeHtml(e.name)}">
            ${e.char}
          </button>
        `).join('')}
      </div>
    `;
  }

  // Toggle Popover
  toggleBtn.addEventListener('click', (e) => {
    e.stopPropagation();
    const isHidden = popover.classList.contains('hidden');
    if (isHidden) {
      popover.classList.remove('hidden');
      if (!isRendered) {
        renderCategoryEmojis();
      }
      if (searchInput) {
        searchInput.value = '';
        if (clearBtn) clearBtn.style.display = 'none';
        searchInput.focus();
      }
    } else {
      popover.classList.add('hidden');
      textarea?.focus();
    }
  });

  // Category Tab Click -> Scroll to Section
  categoriesBar?.addEventListener('click', (e) => {
    const catBtn = e.target.closest('.emoji-cat-btn');
    if (!catBtn) return;

    categoriesBar.querySelectorAll('.emoji-cat-btn').forEach(b => b.classList.remove('active'));
    catBtn.classList.add('active');

    const catId = catBtn.dataset.category;
    if (searchInput && searchInput.value.trim()) {
      searchInput.value = '';
      if (clearBtn) clearBtn.style.display = 'none';
      renderCategoryEmojis();
    }

    const targetHeading = document.getElementById(`emoji-cat-heading-${catId}`);
    if (targetHeading) {
      targetHeading.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }
  });

  // Search input handler
  searchInput?.addEventListener('input', (e) => {
    const q = e.target.value.trim();
    if (q) {
      if (clearBtn) clearBtn.style.display = 'inline-block';
      renderSearchResults(q);
    } else {
      if (clearBtn) clearBtn.style.display = 'none';
      renderCategoryEmojis();
    }
  });

  // Clear search
  clearBtn?.addEventListener('click', () => {
    if (searchInput) {
      searchInput.value = '';
      clearBtn.style.display = 'none';
      renderCategoryEmojis();
      searchInput.focus();
    }
  });

  // Emoji Click -> Insert into Textarea
  body.addEventListener('click', (e) => {
    const itemBtn = e.target.closest('.emoji-item-btn');
    if (!itemBtn || !textarea) return;

    const emojiChar = itemBtn.dataset.emoji;
    const emojiName = itemBtn.dataset.name;

    // Update preview
    if (previewChar) previewChar.textContent = emojiChar;
    if (previewName) previewName.textContent = emojiName;

    // Insert at caret position
    const start = textarea.selectionStart ?? textarea.value.length;
    const end = textarea.selectionEnd ?? textarea.value.length;
    const val = textarea.value;

    textarea.value = val.substring(0, start) + emojiChar + val.substring(end);
    textarea.selectionStart = textarea.selectionEnd = start + emojiChar.length;

    // Auto resize textarea
    textarea.style.height = 'auto';
    textarea.style.height = Math.min(textarea.scrollHeight, 120) + 'px';

    textarea.focus();
  });

  // Hover Preview on Emoji
  body.addEventListener('mouseover', (e) => {
    const itemBtn = e.target.closest('.emoji-item-btn');
    if (itemBtn) {
      if (previewChar) previewChar.textContent = itemBtn.dataset.emoji;
      if (previewName) previewName.textContent = itemBtn.dataset.name;
    }
  });

  // Click outside to close
  document.addEventListener('click', (e) => {
    if (!popover.classList.contains('hidden')) {
      if (!popover.contains(e.target) && e.target !== toggleBtn && !toggleBtn.contains(e.target)) {
        popover.classList.add('hidden');
      }
    }
  });

  // ESC to close
  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape' && !popover.classList.contains('hidden')) {
      popover.classList.add('hidden');
      textarea?.focus();
    }
  });
}

/* ==========================================================================
   Modals & Action Events
   ========================================================================== */
function initModalEvents() {
  const esc = (str) => String(str || '').replace(/[&<>"']/g, s => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[s]));
  const selectedNewConvUserIds = new Set();
  let newConvSearchTimer = null;
  let addMemberSearchTimer = null;

  async function renderNewConvContacts(keyword = '') {
    const userContainer = document.getElementById('new-conv-user-list');
    if (!userContainer) return;
    userContainer.innerHTML = '<p style="padding:8px; color:var(--color-text-muted); font-size:13px;">Đang tải danh bạ...</p>';

    const users = await api.getUsers(keyword);
    const otherUsers = users.filter(u => u.username !== state.currentUser?.username);

    if (otherUsers.length === 0) {
      userContainer.innerHTML = '<p style="padding:10px 8px; color:var(--color-text-muted); font-size:13px; font-style:italic;">Không tìm thấy người dùng phù hợp.</p>';
      return;
    }

    userContainer.innerHTML = otherUsers.map(u => {
      const displayName = u.firstName ? `${u.firstName} ${u.lastName}`.trim() : u.username;
      const checked = selectedNewConvUserIds.has(Number(u.id)) ? 'checked' : '';
      return `
        <div class="user-select-item" data-id="${u.id}">
          <div style="display:flex; align-items:center; gap:8px;">
            <input type="checkbox" class="user-checkbox" value="${u.id}" ${checked} />
            <div>
              <div style="font-size:13px; font-weight:500;">${esc(displayName)}</div>
              ${u.email ? `<div style="font-size:11px; color:var(--color-text-muted);">${esc(u.email)}</div>` : ''}
            </div>
          </div>
          <span style="font-size:11px; color:var(--color-text-muted);">@${esc(u.username)}</span>
        </div>
      `;
    }).join('');
  }

  document.getElementById('new-conv-user-list')?.addEventListener('change', (e) => {
    const cb = e.target.closest('.user-checkbox');
    if (!cb) return;
    const uid = Number(cb.value);
    if (cb.checked) {
      selectedNewConvUserIds.add(uid);
    } else {
      selectedNewConvUserIds.delete(uid);
    }
  });

  document.getElementById('new-conv-user-search')?.addEventListener('input', (e) => {
    const keyword = e.target.value.trim();
    clearTimeout(newConvSearchTimer);
    newConvSearchTimer = setTimeout(() => {
      renderNewConvContacts(keyword);
    }, 250);
  });

  // New conversation button
  document.getElementById('new-chat-btn')?.addEventListener('click', async () => {
    const modal = document.getElementById('new-conversation-modal');
    modal.classList.remove('hidden');
    selectedNewConvUserIds.clear();
    const searchEl = document.getElementById('new-conv-user-search');
    if (searchEl) {
      searchEl.value = '';
      setTimeout(() => searchEl.focus(), 50);
    }
    await renderNewConvContacts('');
  });

  // Modal close buttons
  document.querySelectorAll('.modal-close-trigger').forEach(btn => {
    btn.addEventListener('click', () => {
      document.querySelectorAll('.modal-overlay').forEach(m => m.classList.add('hidden'));
    });
  });

  // Modal type switcher (Direct vs Group)
  document.getElementById('new-conv-type')?.addEventListener('change', (e) => {
    const isGroup = e.target.value === 'GROUP';
    const nameField = document.getElementById('new-conv-name-group');
    const descField = document.getElementById('new-conv-desc-group');
    const avatarField = document.getElementById('new-conv-avatar-group');
    if (nameField) nameField.style.display = isGroup ? 'flex' : 'none';
    if (descField) descField.style.display = isGroup ? 'flex' : 'none';
    if (avatarField) avatarField.style.display = isGroup ? 'flex' : 'none';
  });

  // Create Conversation Form Submit
  document.getElementById('new-conversation-form')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    const type = document.getElementById('new-conv-type').value;
    const name = document.getElementById('new-conv-name').value.trim();
    const description = document.getElementById('new-conv-desc')?.value.trim() || null;
    const avatarUrl = document.getElementById('new-conv-avatar')?.value.trim() || null;
    const memberIds = Array.from(selectedNewConvUserIds);

    if (memberIds.length === 0) {
      showToast('Vui lòng chọn ít nhất một người để nhắn tin', 'error');
      return;
    }

    try {
      const convId = await api.createConversation({
        name: type === 'GROUP' ? (name || 'Nhóm mới') : (name || 'Trò chuyện riêng'),
        type,
        memberIds,
        avatarUrl,
        description
      });

      document.getElementById('new-conversation-modal').classList.add('hidden');
      showToast('Đã tạo cuộc trò chuyện!', 'success');

      // Refresh list and select
      const updatedList = await api.getConversations();
      state.setConversations(updatedList);
      if (convId) {
        await selectConversation(convId);
      }
    } catch (err) {
      showToast(err.message || 'Không thể tạo cuộc trò chuyện', 'error');
    }
  });

  // Edit Group Modal Trigger
  document.getElementById('drawer-edit-group-btn')?.addEventListener('click', () => {
    const conv = state.getActiveConversation();
    if (!conv) return;

    document.getElementById('edit-group-name').value = conv.name || '';
    document.getElementById('edit-group-desc').value = conv.description || '';
    document.getElementById('edit-group-avatar-url').value = conv.avatarUrl || '';
    const previewWrap = document.getElementById('edit-group-avatar-preview-wrap');
    const previewImg = document.getElementById('edit-group-avatar-preview');
    if (conv.avatarUrl) {
      previewImg.src = conv.avatarUrl;
      previewWrap.style.display = 'flex';
    } else {
      previewWrap.style.display = 'none';
    }

    document.getElementById('edit-group-modal').classList.remove('hidden');
  });

  // Edit Group Avatar file choose
  let selectedGroupAvatarFile = null;
  document.getElementById('edit-group-avatar-file')?.addEventListener('change', (e) => {
    const file = e.target.files[0];
    if (file) {
      selectedGroupAvatarFile = file;
      const previewImg = document.getElementById('edit-group-avatar-preview');
      previewImg.src = URL.createObjectURL(file);
      document.getElementById('edit-group-avatar-preview-wrap').style.display = 'flex';
      document.getElementById('edit-group-avatar-url').value = '';
    }
  });

  // Edit Group Form Submit
  document.getElementById('edit-group-form')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    const conv = state.getActiveConversation();
    if (!conv) return;

    const name = document.getElementById('edit-group-name').value.trim();
    const description = document.getElementById('edit-group-desc').value.trim();
    let avatarUrl = document.getElementById('edit-group-avatar-url').value.trim();

    try {
      if (selectedGroupAvatarFile) {
        showToast('Đang tải ảnh đại diện...', 'info');
        const uploadRes = await api.uploadFile(selectedGroupAvatarFile);
        if (uploadRes && uploadRes.fileUrl) {
          avatarUrl = uploadRes.fileUrl;
        }
        selectedGroupAvatarFile = null;
      }

      await api.updateConversation({
        id: conv.id,
        name,
        avatarUrl: avatarUrl || null,
        description: description || null
      });

      document.getElementById('edit-group-modal').classList.add('hidden');
      showToast('Cập nhật nhóm thành công!', 'success');

      // Refresh detail
      const updated = await api.getConversationDetail(conv.id);
      if (updated) {
        state.updateConversation(conv.id, updated);
        renderDrawer(updated);
      }
    } catch (err) {
      showToast(err.message || 'Không thể cập nhật thông tin nhóm', 'error');
    }
  });

  async function renderAddMemberCandidates(keyword = '') {
    const conv = state.getActiveConversation();
    const container = document.getElementById('add-member-user-list');
    if (!conv || !container) return;

    container.innerHTML = '<p style="padding:8px; color:var(--color-text-muted); font-size:13px;">Đang tìm người dùng...</p>';
    const allUsers = await api.getUsers(keyword);
    const existingMemberIds = new Set((conv.members || []).map(m => m.userId || m.id));
    const candidateUsers = allUsers.filter(u => !existingMemberIds.has(u.id));

    if (candidateUsers.length === 0) {
      container.innerHTML = `<p style="padding:8px; color:var(--color-text-muted); font-size:13px; font-style:italic;">${keyword ? 'Không tìm thấy liên hệ phù hợp.' : 'Tất cả liên hệ hiện có đã tham gia nhóm này.'}</p>`;
      return;
    }

    container.innerHTML = candidateUsers.map(u => {
      const displayName = u.firstName ? `${u.firstName} ${u.lastName}`.trim() : u.username;
      return `
        <div class="user-select-item" data-id="${u.id}">
          <div style="display:flex; align-items:center; gap:8px;">
            <input type="radio" name="add-member-radio" class="user-radio" value="${u.id}" />
            <div>
              <div style="font-size:13px; font-weight:500;">${esc(displayName)}</div>
              ${u.email ? `<div style="font-size:11px; color:var(--color-text-muted);">${esc(u.email)}</div>` : ''}
            </div>
          </div>
          <span style="font-size:11px; color:var(--color-text-muted);">@${esc(u.username)}</span>
        </div>
      `;
    }).join('');
  }

  document.getElementById('add-member-user-search')?.addEventListener('input', (e) => {
    const keyword = e.target.value.trim();
    clearTimeout(addMemberSearchTimer);
    addMemberSearchTimer = setTimeout(() => {
      renderAddMemberCandidates(keyword);
    }, 250);
  });

  // Add Member Modal Trigger
  document.getElementById('drawer-add-member-btn')?.addEventListener('click', async () => {
    const conv = state.getActiveConversation();
    if (!conv) return;

    const modal = document.getElementById('add-member-modal');
    modal.classList.remove('hidden');

    const searchEl = document.getElementById('add-member-user-search');
    if (searchEl) {
      searchEl.value = '';
      setTimeout(() => searchEl.focus(), 50);
    }
    await renderAddMemberCandidates('');
  });

  // Add Member Form Submit
  document.getElementById('add-member-form')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    const conv = state.getActiveConversation();
    if (!conv) return;

    const selectedRadio = document.querySelector('input[name="add-member-radio"]:checked');
    if (!selectedRadio) {
      showToast('Vui lòng chọn thành viên cần thêm', 'error');
      return;
    }

    const targetUserId = Number(selectedRadio.value);
    try {
      await api.addMember(conv.id, targetUserId);
      document.getElementById('add-member-modal').classList.add('hidden');
      showToast('Đã thêm thành viên vào nhóm!', 'success');

      const updated = await api.getConversationDetail(conv.id);
      if (updated) {
        state.updateConversation(conv.id, updated);
        renderDrawer(updated);
      }
    } catch (err) {
      showToast(err.message || 'Không thể thêm thành viên', 'error');
    }
  });

  // Member Action Buttons delegation in Drawer
  document.getElementById('drawer-members-list')?.addEventListener('click', async (e) => {
    const conv = state.getActiveConversation();
    if (!conv) return;

    const btn = e.target.closest('.member-action-btn');
    if (!btn) return;

    const targetUserId = Number(btn.dataset.userId);
    const targetUsername = btn.dataset.username;

    if (btn.classList.contains('promote-admin')) {
      try {
        await api.changeMemberRole(conv.id, targetUserId, 'ADMIN');
        showToast(`Đã cấp quyền quản trị cho @${targetUsername}`, 'success');
        const updated = await api.getConversationDetail(conv.id);
        if (updated) {
          state.updateConversation(conv.id, updated);
          renderDrawer(updated);
        }
      } catch (err) {
        showToast(err.message || 'Không thể thay đổi vai trò', 'error');
      }
    } else if (btn.classList.contains('demote-member')) {
      try {
        await api.changeMemberRole(conv.id, targetUserId, 'MEMBER');
        showToast(`Đã chuyển @${targetUsername} về thành viên`, 'info');
        const updated = await api.getConversationDetail(conv.id);
        if (updated) {
          state.updateConversation(conv.id, updated);
          renderDrawer(updated);
        }
      } catch (err) {
        showToast(err.message || 'Không thể thay đổi vai trò', 'error');
      }
    } else if (btn.classList.contains('transfer-owner')) {
      if (confirm(`Chuyển quyền trưởng nhóm cho @${targetUsername}? Bạn sẽ trở thành quản trị viên.`)) {
        try {
          await api.changeMemberRole(conv.id, targetUserId, 'OWNER');
          showToast(`Đã chuyển quyền trưởng nhóm cho @${targetUsername}`, 'success');
          const updated = await api.getConversationDetail(conv.id);
          if (updated) {
            state.updateConversation(conv.id, updated);
            renderDrawer(updated);
          }
        } catch (err) {
          showToast(err.message || 'Không thể chuyển quyền trưởng nhóm', 'error');
        }
      }
    } else if (btn.classList.contains('kick-member')) {
      if (confirm(`Xóa @${targetUsername} khỏi nhóm này?`)) {
        try {
          await api.removeMember(conv.id, targetUserId);
          showToast(`Đã xóa @${targetUsername} khỏi nhóm`, 'info');
          const updated = await api.getConversationDetail(conv.id);
          if (updated) {
            state.updateConversation(conv.id, updated);
            renderDrawer(updated);
          }
        } catch (err) {
          showToast(err.message || 'Không thể xóa thành viên', 'error');
        }
      }
    }
  });

  // Leave Group Modal Trigger
  document.getElementById('drawer-leave-group-btn')?.addEventListener('click', () => {
    const conv = state.getActiveConversation();
    if (!conv) return;

    const modal = document.getElementById('leave-group-modal');
    const warningText = document.getElementById('leave-group-warning-text');
    const ownerSelector = document.getElementById('leave-group-owner-selector');
    const newOwnerSelect = document.getElementById('leave-group-new-owner');

    const currentUser = state.currentUser;
    const members = conv.members || [];
    const myMembership = members.find(m => 
      (currentUser && (m.username === currentUser.username || m.userId === currentUser.id))
    );
    const isOwner = myMembership?.role === 'OWNER';
    const otherMembers = members.filter(m => 
      !(currentUser && (m.username === currentUser.username || m.userId === currentUser.id))
    );

    if (isOwner && otherMembers.length > 0) {
      warningText.textContent = `Bạn đang là trưởng nhóm "${conv.name}". Vui lòng chỉ định trưởng nhóm mới trước khi rời.`;
      ownerSelector.style.display = 'block';
      newOwnerSelect.innerHTML = otherMembers.map(m => `
        <option value="${m.userId}">${m.firstName ? `${m.firstName} ${m.lastName}` : m.username} (@${m.username}) - ${m.role || 'MEMBER'}</option>
      `).join('');
    } else {
      warningText.textContent = `Bạn có chắc chắn muốn rời khỏi "${conv.name}"?`;
      ownerSelector.style.display = 'none';
    }

    modal.classList.remove('hidden');
  });

  // Confirm Leave Group Button
  document.getElementById('confirm-leave-group-btn')?.addEventListener('click', async () => {
    const conv = state.getActiveConversation();
    if (!conv) return;

    const ownerSelector = document.getElementById('leave-group-owner-selector');
    let newOwnerId = null;
    if (ownerSelector && ownerSelector.style.display !== 'none') {
      newOwnerId = Number(document.getElementById('leave-group-new-owner').value);
    }

    try {
      await api.leaveConversation(conv.id, newOwnerId);
      document.getElementById('leave-group-modal').classList.add('hidden');
      showToast('Bạn đã rời khỏi nhóm', 'info');

      state.removeConversation(conv.id);
      const remaining = state.conversations;
      if (remaining.length > 0) {
        await selectConversation(remaining[0].id);
      } else {
        state.setActiveConversation(null);
        renderActiveChat();
      }
    } catch (err) {
      showToast(err.message || 'Không thể rời nhóm', 'error');
    }
  });
}

/* ==========================================================================
   WebSocket Status & Presence Listeners
   ========================================================================== */
function subscribeToUserConversations() {
  const username = state.currentUser?.username;
  if (!username || !wsManager.isConnected) return;

  wsManager.subscribe(`/topic/user/${username}/conversations`, async (event) => {
    if (!event) return;
    if (event.type === 'CONVERSATION_CREATED' && event.conversation) {
      const existed = state.conversations.some(c => Number(c.id) === Number(event.conversation.id));
      state.upsertConversation(event.conversation);
      if (!existed && event.conversation.createdBy && state.currentUser?.id !== event.conversation.createdBy) {
        showToast(`Cuộc trò chuyện mới: ${event.conversation.name || 'Tin nhắn mới'}`, 'info');
      }
      return;
    }
    if (event.type === 'NEW_MESSAGE_PREVIEW') {
      const applied = state.applyConversationPreview(event);
      if (!applied) {
        const updatedList = await api.getConversations();
        if (Array.isArray(updatedList)) {
          state.setConversations(updatedList);
        }
      }
    }
  });
}

function initWebSocketEvents() {
  const chip = document.getElementById('ws-status-chip');
  const label = document.getElementById('ws-status-label');

  wsManager.on('status', (status) => {
    if (status === 'connected') {
      subscribeToUserConversations();
    }

    if (!chip || !label) return;

    if (status === 'connected') {
      chip.className = 'ws-status-chip';
      label.textContent = 'Trực tuyến';
      chip.setAttribute('title', 'Đã kết nối thời gian thực');
    } else if (status === 'connecting') {
      chip.className = 'ws-status-chip';
      label.textContent = 'Đang kết nối...';
    } else {
      chip.className = 'ws-status-chip disconnected';
      label.textContent = 'Ngoại tuyến';
      chip.setAttribute('title', 'Đang chạy ở chế độ ngoại tuyến');
    }
  });

  wsManager.on('userStatus', (data) => {
    if (data && data.username) {
      state.setUserStatus(data.username, data.status);
      renderConversationsList();
      renderActiveChat();
    }
  });
}
