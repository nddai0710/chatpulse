/* ==========================================================================
   ChatPulse REST API Client
   Communicates with Spring Boot Backend (http://localhost:8080)
   With Intelligent Fallback to Mock Mode if backend is unreachable
   ========================================================================== */

import { CONFIG, MOCK_CONVERSATIONS, MOCK_MESSAGES, PRESET_USERS } from './config.js';

class ApiClient {
  constructor() {
    this.baseUrl = CONFIG.API_BASE_URL;
    this.token = localStorage.getItem(CONFIG.LOCAL_STORAGE_TOKEN_KEY) || null;
    this.refreshToken = localStorage.getItem(CONFIG.LOCAL_STORAGE_REFRESH_TOKEN_KEY) || null;
    this.refreshPromise = null;
  }

  setToken(token) {
    this.setTokens(token, undefined);
  }

  setTokens(accessToken, refreshToken = null) {
    this.token = accessToken || null;
    if (accessToken) {
      localStorage.setItem(CONFIG.LOCAL_STORAGE_TOKEN_KEY, accessToken);
    } else {
      localStorage.removeItem(CONFIG.LOCAL_STORAGE_TOKEN_KEY);
    }

    if (refreshToken !== undefined) {
      this.refreshToken = refreshToken || null;
      if (refreshToken) {
        localStorage.setItem(CONFIG.LOCAL_STORAGE_REFRESH_TOKEN_KEY, refreshToken);
      } else {
        localStorage.removeItem(CONFIG.LOCAL_STORAGE_REFRESH_TOKEN_KEY);
      }
    }
  }

  clearTokens() {
    this.setTokens(null, null);
  }

  getHeaders(isFormData = false) {
    const headers = {};
    if (!isFormData) {
      headers['Content-Type'] = 'application/json';
    }
    if (this.token) {
      headers['Authorization'] = `Bearer ${this.token}`;
    }
    return headers;
  }

  async refreshAccessToken() {
    if (!this.refreshToken) {
      throw new Error('No refresh token available');
    }

    if (this.refreshPromise) {
      return this.refreshPromise;
    }

    this.refreshPromise = (async () => {
      try {
        const response = await fetch(`${this.baseUrl}/auth/refresh-token`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ refreshToken: this.refreshToken })
        });
        const data = await response.json().catch(() => null);

        if (!response.ok || !data?.accessToken) {
          throw new Error(data?.message || 'Session expired');
        }

        const nextRefresh = data.refreshToken || this.refreshToken;
        this.setTokens(data.accessToken, nextRefresh);
        if (typeof window !== 'undefined') {
          window.dispatchEvent(new CustomEvent('chatpulse:tokenRefreshed', {
            detail: { accessToken: data.accessToken, refreshToken: nextRefresh }
          }));
        }
        return data.accessToken;
      } catch (err) {
        this.clearTokens();
        if (typeof window !== 'undefined') {
          window.dispatchEvent(new CustomEvent('chatpulse:sessionExpired'));
        }
        throw err;
      } finally {
        this.refreshPromise = null;
      }
    })();

    return this.refreshPromise;
  }

  async request(endpoint, options = {}, isRetry = false) {
    const isFormData = options.body instanceof FormData;
    const url = `${this.baseUrl}${endpoint}`;
    const config = {
      ...options,
      headers: {
        ...this.getHeaders(isFormData),
        ...(options.headers || {})
      }
    };

    try {
      const response = await fetch(url, config);

      if (response.status === 401 && !isRetry && this.refreshToken && !endpoint.startsWith('/auth/')) {
        await this.refreshAccessToken();
        return this.request(endpoint, options, true);
      }

      const data = await response.json().catch(() => null);

      if (!response.ok || (data && typeof data.status === 'number' && data.status >= 400)) {
        throw new Error(data?.message || `Lỗi máy chủ (${response.status})`);
      }
      return data;
    } catch (error) {
      console.warn(`[API] Failed request to ${endpoint}:`, error.message);
      throw error;
    }
  }

  /* ---------------- Auth ---------------- */
  async login(username, password) {
    try {
      const res = await this.request('/auth/access-token', {
        method: 'POST',
        body: JSON.stringify({ username, password })
      });
      if (res && res.accessToken) {
        this.setTokens(res.accessToken, res.refreshToken || null);
        return {
          success: true,
          token: res.accessToken,
          refreshToken: res.refreshToken || null,
          isDemo: false
        };
      }
      throw new Error('Không nhận được token đăng nhập');
    } catch (err) {
      // Check preset users for mock fallback
      const match = PRESET_USERS.find(u => u.username === username);
      if (match) {
        console.info('[API] Backend unreachable, falling back to Demo Mode for user:', username);
        const demoToken = 'mock_jwt_token_' + username + '_' + Date.now();
        this.setTokens(demoToken, null);
        return { success: true, token: demoToken, refreshToken: null, isDemo: true, user: match };
      }
      throw err;
    }
  }

  async signUp(userData) {
    return this.request('/auth/sign-up', {
      method: 'POST',
      body: JSON.stringify(userData)
    });
  }

  async verifyEmail(email, code) {
    return this.request('/auth/verify-email', {
      method: 'POST',
      body: JSON.stringify({ email, code })
    });
  }

  async resendVerification(email) {
    return this.request('/auth/resend-verification', {
      method: 'POST',
      body: JSON.stringify({ email })
    });
  }

  async getProfile() {
    try {
      const res = await this.request('/user/me');
      return res?.data;
    } catch {
      return null;
    }
  }

  /* ---------------- Conversations ---------------- */
  async getConversations(page = 0, size = 20) {
    try {
      const res = await this.request(`/conversation/list?page=${page}&size=${size}`);
      return res?.data?.conversations || [];
    } catch {
      return MOCK_CONVERSATIONS;
    }
  }

  async getConversationDetail(id) {
    try {
      const res = await this.request(`/conversation/${id}`);
      return res?.data;
    } catch {
      return MOCK_CONVERSATIONS.find(c => c.id === Number(id)) || null;
    }
  }

  async createConversation({ name, type, memberIds, avatarUrl = null, description = null }) {
    try {
      const res = await this.request('/conversation/add', {
        method: 'POST',
        body: JSON.stringify({ name, type, memberIds, avatarUrl, description })
      });
      return res?.data; // Returns generated id
    } catch {
      // Mock creation
      const newId = Date.now();
      const mockConv = {
        id: newId,
        name: name || (type === 'PRIVATE' ? 'Trò chuyện riêng' : 'Nhóm mới'),
        type: type || 'PRIVATE',
        status: 'ACTIVE',
        avatarUrl: avatarUrl || null,
        description: description || '',
        createdBy: 2,
        createdAt: new Date().toISOString(),
        members: [
          { id: 2, userId: 2, username: 'john_doe', firstName: 'John', lastName: 'Doe', role: 'OWNER' }
        ],
        lastMessage: 'Conversation created',
        lastMessageTime: 'Just now',
        unreadCount: 0
      };
      MOCK_CONVERSATIONS.unshift(mockConv);
      MOCK_MESSAGES[newId] = [];
      return newId;
    }
  }

  async updateConversation({ id, name, avatarUrl = null, description = null }) {
    try {
      return await this.request('/conversation/upd', {
        method: 'PUT',
        body: JSON.stringify({ id, name, avatarUrl, description })
      });
    } catch (err) {
      const match = MOCK_CONVERSATIONS.find(c => c.id === id);
      if (match) {
        if (name) match.name = name;
        if (avatarUrl !== undefined) match.avatarUrl = avatarUrl;
        if (description !== undefined) match.description = description;
      }
      return null;
    }
  }

  async deleteConversation(id) {
    return this.request(`/conversation/del/${id}`, {
      method: 'DELETE'
    });
  }

  async addMember(conversationId, targetUserId) {
    return this.request(`/conversation/${conversationId}/member/add?targetUserId=${targetUserId}`, {
      method: 'POST'
    });
  }

  async removeMember(conversationId, targetUserId) {
    return this.request(`/conversation/${conversationId}/member/del/${targetUserId}`, {
      method: 'DELETE'
    });
  }

  async leaveConversation(conversationId, newOwnerId = null) {
    const query = newOwnerId ? `?newOwnerId=${newOwnerId}` : '';
    return this.request(`/conversation/${conversationId}/leave${query}`, {
      method: 'POST'
    });
  }

  async changeMemberRole(conversationId, targetUserId, role) {
    return this.request(`/conversation/${conversationId}/member/${targetUserId}/role?role=${role}`, {
      method: 'PATCH'
    });
  }

  /* ---------------- Messages ---------------- */
  async getMessagesPage(conversationId, page = 1, size = 30) {
    try {
      const res = await this.request(`/message/list/${conversationId}?page=${page}&size=${size}`);
      const list = res?.data?.messages || [];
      // Backend returns DESC by createdAt, reverse for natural chat feed (oldest top, newest bottom)
      return {
        messages: list.slice().reverse(),
        pageNumber: page,
        totalPages: res?.data?.totalPages ?? 1,
        totalElements: res?.data?.totalElements ?? list.length
      };
    } catch {
      const mockList = MOCK_MESSAGES[conversationId] || [];
      return {
        messages: page === 1 ? mockList : [],
        pageNumber: page,
        totalPages: 1,
        totalElements: mockList.length
      };
    }
  }

  async getMessages(conversationId, page = 1, size = 30) {
    const pageData = await this.getMessagesPage(conversationId, page, size);
    return pageData.messages;
  }

  async sendMessage({ conversationId, content, type = 'TEXT', replyToMessageId = null }) {
    try {
      const res = await this.request('/message/add', {
        method: 'POST',
        body: JSON.stringify({ conversationId, content, type, replyToMessageId })
      });
      return res?.data;
    } catch {
      // Mock send message
      let replySummary = null;
      if (replyToMessageId) {
        const found = (MOCK_MESSAGES[conversationId] || []).find(m => m.id === replyToMessageId);
        if (found) {
          replySummary = {
            id: found.id,
            senderId: found.senderId,
            senderUsername: found.senderUsername,
            senderFullName: found.senderFullName,
            content: found.content,
            type: found.type
          };
        }
      }

      const mockMsg = {
        id: Date.now(),
        conversationId,
        senderId: 2,
        senderUsername: 'john_doe',
        senderFullName: 'John Doe',
        content,
        type,
        status: 'SENT',
        createdAt: new Date().toISOString(),
        replyTo: replySummary
      };
      if (!MOCK_MESSAGES[conversationId]) {
        MOCK_MESSAGES[conversationId] = [];
      }
      MOCK_MESSAGES[conversationId].push(mockMsg);
      return mockMsg;
    }
  }

  async editMessage(messageId, content) {
    try {
      const res = await this.request(`/message/${messageId}`, {
        method: 'PUT',
        body: JSON.stringify({ content })
      });
      return res?.data;
    } catch (err) {
      for (const convId in MOCK_MESSAGES) {
        const msg = MOCK_MESSAGES[convId].find(m => m.id === messageId);
        if (msg) {
          msg.content = content;
          msg.isEdited = true;
          msg.updatedAt = new Date().toISOString();
          return msg;
        }
      }
      throw err;
    }
  }

  async togglePinMessage(messageId) {
    try {
      const res = await this.request(`/message/${messageId}/pin`, {
        method: 'PATCH'
      });
      return res?.data;
    } catch (err) {
      for (const convId in MOCK_MESSAGES) {
        const msg = MOCK_MESSAGES[convId].find(m => m.id === messageId);
        if (msg) {
          msg.isPinned = !Boolean(msg.isPinned);
          msg.pinnedAt = msg.isPinned ? new Date().toISOString() : null;
          msg.pinnedBy = msg.isPinned ? 2 : null;
          return msg;
        }
      }
      throw err;
    }
  }

  async getPinnedMessages(conversationId) {
    try {
      const res = await this.request(`/message/pinned/${conversationId}`);
      return res?.data || [];
    } catch {
      const msgs = MOCK_MESSAGES[conversationId] || [];
      return msgs.filter(m => m.isPinned);
    }
  }

  async deleteMessage(messageId) {
    return this.request(`/message/del/${messageId}`, {
      method: 'DELETE'
    });
  }

  async markRead(conversationId) {
    try {
      return await this.request(`/message/read/${conversationId}`, {
        method: 'PATCH'
      });
    } catch (err) {
      console.warn('[API] markRead error:', err.message);
      return null;
    }
  }

  async searchMessages(conversationId, keyword = '', page = 0, size = 30) {
    try {
      const res = await this.request(`/message/search/${conversationId}?keyword=${encodeURIComponent(keyword)}&page=${page}&size=${size}`);
      const list = res?.data?.messages || [];
      return list.slice().reverse();
    } catch {
      const local = MOCK_MESSAGES[conversationId] || [];
      if (!keyword) return local;
      return local.filter(m => (m.content || '').toLowerCase().includes(keyword.toLowerCase()));
    }
  }

  async uploadFile(file) {
    const formData = new FormData();
    formData.append('file', file);
    const res = await this.request('/upload', {
      method: 'POST',
      body: formData
    });
    return res?.data;
  }

  async reactMessage(messageId, emoji) {
    try {
      const res = await this.request(`/message/${messageId}/reaction`, {
        method: 'POST',
        body: JSON.stringify({ emoji })
      });
      return res?.data;
    } catch {
      // Mock fallback reaction toggle
      for (const convId in MOCK_MESSAGES) {
        const msg = MOCK_MESSAGES[convId].find(m => m.id === messageId);
        if (msg) {
          if (!msg.reactions) msg.reactions = [];
          const existing = msg.reactions.find(r => r.emoji === emoji);
          if (existing) {
            if (existing.reactedByMe) {
              existing.count = Math.max(0, existing.count - 1);
              existing.reactedByMe = false;
              if (existing.count === 0) {
                msg.reactions = msg.reactions.filter(r => r.emoji !== emoji);
              }
            } else {
              existing.count += 1;
              existing.reactedByMe = true;
            }
          } else {
            msg.reactions.push({ emoji, count: 1, users: ['Bạn'], reactedByMe: true });
          }
          return msg.reactions;
        }
      }
      return [{ emoji, count: 1, users: ['Bạn'], reactedByMe: true }];
    }
  }

  /* ---------------- Users ---------------- */
  async getUsers(keyword = '') {
    try {
      const clean = (keyword || '').trim();
      const params = new URLSearchParams({ page: '1', size: '30' });
      if (clean) {
        params.set('keyword', clean);
      }
      const res = await this.request(`/user/search?${params.toString()}`);
      return res?.data?.users || [];
    } catch {
      const q = (keyword || '').trim().replace(/^@/, '').toLowerCase();
      return PRESET_USERS
        .filter(u => !q
          || u.username.toLowerCase().includes(q)
          || `${u.firstName} ${u.lastName}`.toLowerCase().includes(q)
          || (u.email || '').toLowerCase().includes(q))
        .map((u, i) => ({
          id: i + 1,
          username: u.username,
          firstName: u.firstName,
          lastName: u.lastName,
          email: u.email,
          avatarUrl: u.avatar
        }));
    }
  }
}

export const api = new ApiClient();
