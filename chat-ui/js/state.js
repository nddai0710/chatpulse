/* ==========================================================================
   ChatPulse Central Reactive State Manager
   ========================================================================== */

import { CONFIG, PRESET_USERS } from './config.js';

class StateManager {
  constructor() {
    this.currentUser = JSON.parse(localStorage.getItem(CONFIG.LOCAL_STORAGE_USER_KEY) || 'null');
    this.token = localStorage.getItem(CONFIG.LOCAL_STORAGE_TOKEN_KEY) || null;
    this.theme = localStorage.getItem(CONFIG.LOCAL_STORAGE_THEME_KEY) || 'light';
    this.isDemoMode = localStorage.getItem(CONFIG.LOCAL_STORAGE_DEMO_KEY) === 'true';

    this.conversations = [];
    this.activeConversationId = null;
    this.messages = [];
    this.messagePage = 1;
    this.messageTotalPages = 1;
    this.isLoadingOlderMessages = false;
    this.pinnedMessages = [];
    this.onlineUsers = new Set(['admin', 'john_doe', 'jane_doe']); // Initial online seed
    this.typingUsers = new Map(); // conversationId -> Set of usernames
    this.activeFilter = 'ALL';    // 'ALL' | 'PRIVATE' | 'GROUP'
    this.searchQuery = '';
    this.isDrawerOpen = true;

    this.listeners = new Map();
  }

  subscribe(key, callback) {
    if (!this.listeners.has(key)) {
      this.listeners.set(key, []);
    }
    this.listeners.get(key).push(callback);
    return () => {
      const arr = this.listeners.get(key) || [];
      this.listeners.set(key, arr.filter(fn => fn !== callback));
    };
  }

  notify(key, value) {
    const arr = this.listeners.get(key) || [];
    arr.forEach(fn => fn(value));
  }

  setCurrentUser(user, token = null) {
    this.currentUser = user;
    if (user) {
      localStorage.setItem(CONFIG.LOCAL_STORAGE_USER_KEY, JSON.stringify(user));
    } else {
      localStorage.removeItem(CONFIG.LOCAL_STORAGE_USER_KEY);
    }
    if (token !== null) {
      this.token = token;
      if (token) {
        localStorage.setItem(CONFIG.LOCAL_STORAGE_TOKEN_KEY, token);
      } else {
        localStorage.removeItem(CONFIG.LOCAL_STORAGE_TOKEN_KEY);
      }
    }
    if (!user) {
      localStorage.removeItem(CONFIG.LOCAL_STORAGE_REFRESH_TOKEN_KEY);
    }
    this.notify('currentUser', user);
  }

  setTheme(theme) {
    this.theme = theme;
    localStorage.setItem(CONFIG.LOCAL_STORAGE_THEME_KEY, theme);
    document.documentElement.setAttribute('data-theme', theme);
    this.notify('theme', theme);
  }

  setDemoMode(isDemo) {
    this.isDemoMode = isDemo;
    localStorage.setItem(CONFIG.LOCAL_STORAGE_DEMO_KEY, isDemo);
    this.notify('demoMode', isDemo);
  }

  setConversations(conversations) {
    this.conversations = conversations;
    this.notify('conversations', conversations);
  }

  setActiveConversation(id) {
    this.activeConversationId = id ? Number(id) : null;
    this.notify('activeConversation', this.getActiveConversation());
  }

  getActiveConversation() {
    if (!this.activeConversationId) return null;
    return this.conversations.find(c => c.id === this.activeConversationId) || null;
  }

  setMessages(messages) {
    this.messages = messages;
    const pinnedInBatch = messages.filter(m => m.isPinned);
    if (pinnedInBatch.length > 0 && (!this.pinnedMessages || this.pinnedMessages.length === 0)) {
      this.pinnedMessages = pinnedInBatch;
    }
    this.notify('messages', messages);
    this.notify('pinnedMessages', this.pinnedMessages);
  }

  setMessagePagination(page, totalPages) {
    this.messagePage = page || 1;
    this.messageTotalPages = totalPages || 1;
  }

  prependMessages(olderMessages = []) {
    if (!olderMessages || olderMessages.length === 0) return;
    const existingIds = new Set(this.messages.map(m => m.id));
    const uniqueOlder = olderMessages.filter(m => !existingIds.has(m.id));
    if (uniqueOlder.length === 0) return;
    this.messages = [...uniqueOlder, ...this.messages];
    this.notify('messagesPrepend', this.messages);
  }

  setPinnedMessages(pinnedList = []) {
    this.pinnedMessages = pinnedList || [];
    this.notify('pinnedMessages', this.pinnedMessages);
  }

  addMessage(message) {
    // Avoid duplicate message by ID
    if (this.messages.some(m => m.id === message.id)) {
      return;
    }
    this.messages.push(message);
    this.notify('messages', this.messages);

    // Also update last message in conversation list
    const conv = this.conversations.find(c => c.id === message.conversationId);
    if (conv) {
      conv.lastMessage = message.content;
      conv.lastMessageTime = 'Vừa xong';
      if (this.activeConversationId !== message.conversationId) {
        conv.unreadCount = (conv.unreadCount || 0) + 1;
      }
      this.notify('conversations', this.conversations);
    }
  }

  upsertConversation(conversation) {
    if (!conversation || !conversation.id) return;
    const convId = Number(conversation.id);
    const idx = this.conversations.findIndex(c => Number(c.id) === convId);
    if (idx >= 0) {
      const merged = { ...this.conversations[idx], ...conversation };
      this.conversations = [merged, ...this.conversations.filter((_, i) => i !== idx)];
    } else {
      this.conversations = [conversation, ...this.conversations];
    }
    this.notify('conversations', this.conversations);
  }

  applyConversationPreview(event) {
    if (!event || !event.conversationId) return false;
    const convId = Number(event.conversationId);
    const idx = this.conversations.findIndex(c => Number(c.id) === convId);
    if (idx < 0) return false;

    const existing = this.conversations[idx];
    const isFromMe = event.senderUsername && this.currentUser?.username === event.senderUsername;
    const isActive = Number(this.activeConversationId) === convId;
    const updated = {
      ...existing,
      lastMessage: event.lastMessage ?? existing.lastMessage,
      lastMessageTime: event.lastMessageTime || new Date().toISOString(),
      unreadCount: (!isFromMe && !isActive)
        ? (existing.unreadCount || 0) + 1
        : (existing.unreadCount || 0)
    };
    this.conversations = [updated, ...this.conversations.filter((_, i) => i !== idx)];
    this.notify('conversations', this.conversations);
    return true;
  }

  clearUnread(conversationId) {
    const conv = this.conversations.find(c => c.id === conversationId);
    if (conv && conv.unreadCount > 0) {
      conv.unreadCount = 0;
      this.notify('conversations', this.conversations);
    }
  }

  markMessagesAsRead(conversationId) {
    let changed = false;
    this.messages = this.messages.map(m => {
      if (m.conversationId === conversationId && !m.isRead) {
        changed = true;
        return { ...m, isRead: true };
      }
      return m;
    });
    if (changed) {
      this.notify('messages', this.messages);
    }
  }

  updateMessageReactions(messageId, reactions) {
    let changed = false;
    this.messages = this.messages.map(m => {
      if (m.id === Number(messageId)) {
        changed = true;
        return { ...m, reactions };
      }
      return m;
    });
    if (changed) {
      this.notify('messages', this.messages);
    }
  }

  editMessage(messageId, newContent, isEdited = true, updatedAt = null) {
    let changed = false;
    let convId = null;
    this.messages = this.messages.map(m => {
      if (m.id === Number(messageId)) {
        changed = true;
        convId = m.conversationId;
        return {
          ...m,
          content: newContent,
          isEdited,
          updatedAt: updatedAt || new Date().toISOString()
        };
      }
      return m;
    });
    if (changed) {
      this.notify('messages', this.messages);
      const conv = this.conversations.find(c => c.id === convId);
      if (conv && this.messages.length > 0 && this.messages[this.messages.length - 1].id === Number(messageId)) {
        conv.lastMessage = newContent;
        this.notify('conversations', this.conversations);
      }
    }
  }

  togglePinMessage(messageId, isPinned, pinnedAt = null, pinnedBy = null, pinnedByUsername = null) {
    let changed = false;
    let targetMsg = null;
    this.messages = this.messages.map(m => {
      if (m.id === Number(messageId)) {
        changed = true;
        const willPin = isPinned !== undefined ? isPinned : !Boolean(m.isPinned);
        targetMsg = {
          ...m,
          isPinned: willPin,
          pinnedAt: willPin ? (pinnedAt || new Date().toISOString()) : null,
          pinnedBy: willPin ? pinnedBy : null,
          pinnedByUsername: willPin ? pinnedByUsername : null
        };
        return targetMsg;
      }
      return m;
    });

    const willPin = isPinned !== undefined ? isPinned : (targetMsg ? targetMsg.isPinned : true);
    if (!willPin) {
      this.pinnedMessages = this.pinnedMessages.filter(m => m.id !== Number(messageId));
    } else {
      const idx = this.pinnedMessages.findIndex(m => m.id === Number(messageId));
      if (idx >= 0) {
        this.pinnedMessages[idx] = {
          ...this.pinnedMessages[idx],
          isPinned: true,
          pinnedAt: pinnedAt || this.pinnedMessages[idx].pinnedAt || new Date().toISOString(),
          pinnedBy: pinnedBy || this.pinnedMessages[idx].pinnedBy,
          pinnedByUsername: pinnedByUsername || this.pinnedMessages[idx].pinnedByUsername
        };
      } else if (targetMsg) {
        this.pinnedMessages.unshift(targetMsg);
      }
    }

    if (changed) {
      this.notify('messages', this.messages);
    }
    this.notify('pinnedMessages', this.pinnedMessages);
  }

  getPinnedMessages() {
    if (this.pinnedMessages && this.pinnedMessages.length > 0) {
      return this.pinnedMessages;
    }
    return this.messages.filter(m => m.isPinned);
  }

  setTyping(conversationId, username, isTyping) {
    if (!this.typingUsers.has(conversationId)) {
      this.typingUsers.set(conversationId, new Set());
    }
    const set = this.typingUsers.get(conversationId);
    if (isTyping) {
      set.add(username);
    } else {
      set.delete(username);
    }
    this.notify('typing', { conversationId, typingUsers: Array.from(set) });
  }

  setUserStatus(username, status) {
    if (status === 'ONLINE') {
      this.onlineUsers.add(username);
    } else {
      this.onlineUsers.delete(username);
    }
    this.notify('onlineUsers', this.onlineUsers);
  }

  isUserOnline(username) {
    return this.onlineUsers.has(username);
  }

  setFilter(filter) {
    this.activeFilter = filter;
    this.notify('filter', filter);
  }

  setSearchQuery(query) {
    this.searchQuery = query.toLowerCase().trim();
    this.notify('search', this.searchQuery);
  }

  toggleDrawer() {
    this.isDrawerOpen = !this.isDrawerOpen;
    this.notify('drawer', this.isDrawerOpen);
  }

  updateConversation(conversationId, updates) {
    let changed = false;
    this.conversations = this.conversations.map(c => {
      if (c.id === Number(conversationId)) {
        changed = true;
        return { ...c, ...updates };
      }
      return c;
    });
    if (changed) {
      this.notify('conversations', this.conversations);
      if (this.activeConversationId === Number(conversationId)) {
        this.notify('activeConversation', this.getActiveConversation());
      }
    }
  }

  removeConversation(conversationId) {
    this.conversations = this.conversations.filter(c => c.id !== Number(conversationId));
    this.notify('conversations', this.conversations);
    if (this.activeConversationId === Number(conversationId)) {
      this.setActiveConversation(this.conversations.length > 0 ? this.conversations[0].id : null);
    }
  }
}

export const state = new StateManager();
