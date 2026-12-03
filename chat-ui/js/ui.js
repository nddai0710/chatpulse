/* ==========================================================================
   ChatPulse UI Rendering & DOM Manipulation
   ========================================================================== */

import { state } from './state.js';
import { CONFIG, PRESET_USERS } from './config.js';

function resolveMediaUrl(url) {
  if (!url) return null;
  if (/^(https?:\/\/|blob:|data:)/i.test(url)) {
    return url;
  }
  const baseUrl = (CONFIG.API_BASE_URL || '').replace(/\/+$/, '');
  const path = url.startsWith('/') ? url : `/${url}`;
  return `${baseUrl}${path}`;
}

// Flat editorial youth palette for avatar fallbacks
const AVATAR_COLORS = [
  '#FF5A36',
  '#0D9488',
  '#D97706',
  '#7C3AED',
  '#16A34A',
  '#E11D48'
];

export function getAvatarHtml(name = 'User', avatarUrl = null, isOnline = false, size = 42) {
  const initials = (name || 'U')
    .split(' ')
    .map(p => p[0])
    .slice(0, 2)
    .join('')
    .toUpperCase();

  const colorIndex = Math.abs(name.split('').reduce((acc, c) => acc + c.charCodeAt(0), 0)) % AVATAR_COLORS.length;
  const gradient = AVATAR_COLORS[colorIndex];
  const resolvedAvatarUrl = resolveMediaUrl(avatarUrl);

  return `
    <div class="conv-avatar-wrap" style="width: ${size}px; height: ${size}px;">
      ${resolvedAvatarUrl ?
        `<img src="${resolvedAvatarUrl}" alt="${name}" onerror="this.style.display='none'; this.nextElementSibling.style.display='flex';" />
         <div class="avatar-initials" style="background: ${gradient}; display: none;">${initials}</div>` :
        `<div class="avatar-initials" style="background: ${gradient};">${initials}</div>`
      }
      <span class="presence-dot ${isOnline ? 'online' : 'offline'}" title="${isOnline ? 'Online' : 'Offline'}"></span>
    </div>
  `;
}

export function formatTime(dateString) {
  if (!dateString) return '';
  const date = new Date(dateString);
  if (isNaN(date.getTime())) return dateString;

  const now = new Date();
  const diffDays = Math.floor((now - date) / (1000 * 60 * 60 * 24));

  if (diffDays === 0) {
    return date.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
  } else if (diffDays === 1) {
    return 'Yesterday';
  } else if (diffDays < 7) {
    return date.toLocaleDateString([], { weekday: 'short' });
  } else {
    return date.toLocaleDateString([], { month: 'short', day: 'numeric' });
  }
}

export function showToast(message, type = 'info') {
  const container = document.getElementById('toast-container');
  if (!container) return;

  const toast = document.createElement('div');
  toast.className = `toast ${type}`;
  toast.innerHTML = `
    <span class="toast-icon">
      ${type === 'success' ? '✓' : type === 'error' ? '✕' : 'ℹ'}
    </span>
    <span class="toast-text">${message}</span>
  `;

  container.appendChild(toast);
  setTimeout(() => {
    toast.style.opacity = '0';
    toast.style.transform = 'translateY(8px)';
    toast.style.transition = 'all 200ms ease';
    setTimeout(() => toast.remove(), 250);
  }, 3500);
}

/* ==========================================================================
   Render Conversation List
   ========================================================================== */
export function renderConversationsList() {
  const container = document.getElementById('conversations-list-container');
  if (!container) return;

  const filter = state.activeFilter;
  const search = state.searchQuery;
  const activeId = state.activeConversationId;

  let list = state.conversations;

  // Filter by Type
  if (filter === 'PRIVATE') {
    list = list.filter(c => c.type === 'PRIVATE');
  } else if (filter === 'GROUP') {
    list = list.filter(c => c.type === 'GROUP');
  }

  // Filter by Search Query
  if (search) {
    list = list.filter(c =>
      (c.name && c.name.toLowerCase().includes(search)) ||
      (c.lastMessage && c.lastMessage.toLowerCase().includes(search))
    );
  }

  if (list.length === 0) {
    container.innerHTML = `
      <div class="chat-empty-state" style="padding: 32px 16px;">
        <p style="font-size: 13px; color: var(--color-text-muted);">No conversations found</p>
      </div>
    `;
    return;
  }

  container.innerHTML = list.map(c => {
    const isActive = c.id === activeId;
    // Check if other participant is online (for private chat)
    const isOnline = c.type === 'PRIVATE' ? state.isUserOnline(c.name?.toLowerCase().replace(' ', '_')) : false;

    return `
      <div class="conversation-item ${isActive ? 'active' : ''}" data-id="${c.id}" role="button" tabindex="0">
        ${getAvatarHtml(c.name, c.avatarUrl, isOnline, 44)}
        <div class="conv-details">
          <div class="conv-header-row">
            <span class="conv-title">${c.name || 'Conversation'}</span>
            <span class="conv-time">${c.lastMessageTime || formatTime(c.createdAt)}</span>
          </div>
          <div class="conv-preview-row">
            <span class="conv-snippet">${c.lastMessage || 'Click to start chatting...'}</span>
            ${c.unreadCount ? `<span class="unread-badge">${c.unreadCount}</span>` : ''}
          </div>
        </div>
      </div>
    `;
  }).join('');
}

/* ==========================================================================
   Render Active Chat Stage
   ========================================================================== */
export function renderActiveChat() {
  const conv = state.getActiveConversation();
  const emptyState = document.getElementById('chat-stage-empty');
  const chatContent = document.getElementById('chat-stage-content');

  if (!conv) {
    emptyState.style.display = 'flex';
    chatContent.style.display = 'none';
    return;
  }

  emptyState.style.display = 'none';
  chatContent.style.display = 'flex';

  // Header Details
  document.getElementById('chat-header-title').textContent = conv.name || 'Chat';
  document.getElementById('chat-header-type-badge').textContent = conv.type || 'DIRECT';

  const memberCount = conv.members ? conv.members.length : 1;
  const isOnline = conv.type === 'PRIVATE' ? state.isUserOnline(conv.name?.toLowerCase().replace(' ', '_')) : false;

  const subtitleEl = document.getElementById('chat-header-subtitle');
  if (conv.type === 'GROUP') {
    subtitleEl.textContent = `${memberCount} members`;
  } else {
    subtitleEl.innerHTML = `<span class="presence-dot ${isOnline ? 'online' : 'offline'}" style="position:static; display:inline-block; margin-right:4px;"></span> ${isOnline ? 'Active now' : 'Offline'}`;
  }

  // Header Avatar
  const avatarSlot = document.getElementById('chat-header-avatar-slot');
  avatarSlot.innerHTML = getAvatarHtml(conv.name, conv.avatarUrl, isOnline, 40);

  // Render Messages
  renderMessages();

  // Render Pinned Bar
  renderPinnedBar(0);

  // Render Drawer Info
  renderDrawer(conv);
}

export function renderMessages(options = {}) {
  const container = document.getElementById('chat-messages-container');
  if (!container) return;

  const preserveScroll = Boolean(options && typeof options === 'object' && !Array.isArray(options) && options.preserveScroll);
  const prevScrollHeight = container.scrollHeight;
  const prevScrollTop = container.scrollTop;

  const messages = state.messages;
  const currentUser = state.currentUser;
  const conv = state.getActiveConversation();
  const isGroup = conv?.type === 'GROUP';
  const members = conv?.members || [];
  const myMembership = members.find(m => 
    (currentUser && (m.username === currentUser.username || m.userId === currentUser.id))
  );
  const myRole = myMembership ? myMembership.role : null;
  const canPin = !isGroup || myRole === 'OWNER' || myRole === 'ADMIN';

  if (messages.length === 0) {
    container.innerHTML = `
      <div class="chat-empty-state">
        <div class="empty-state-icon">
          <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"></path>
          </svg>
        </div>
        <h3>No messages yet</h3>
        <p>Say hi to get the chat going.</p>
      </div>
    `;
    return;
  }

  let html = '';
  if (state.messagePage < state.messageTotalPages) {
    html += `
      <div class="load-older-wrap" style="display:flex; justify-content:center; padding:8px 0 12px;">
        <button type="button" id="load-older-messages-btn" class="btn btn-secondary btn-sm" style="font-size:12px; padding:4px 12px; border-radius:999px;" ${state.isLoadingOlderMessages ? 'disabled' : ''}>
          ${state.isLoadingOlderMessages ? 'Loading...' : 'Load older messages'}
        </button>
      </div>
    `;
  }
  let lastDate = '';

  messages.forEach(msg => {
    const isOutgoing = (currentUser && (msg.senderUsername === currentUser.username || msg.senderId === currentUser.id));
    const timeFormatted = formatTime(msg.createdAt);
    const isRead = msg.isRead || msg.status === 'READ';
    const content = msg.content || '';

    let messageBodyHtml = '';
    if (msg.type === 'IMAGE') {
      const fullUrl = resolveMediaUrl(content);
      messageBodyHtml = `
        <div class="message-media-wrap" style="max-width:280px; border-radius:8px; overflow:hidden; margin-bottom:4px; cursor:pointer;" onclick="window.open('${fullUrl}', '_blank')">
          <img src="${fullUrl}" alt="Attached Image" style="width:100%; height:auto; display:block; border-radius:8px;" onerror="this.parentElement.innerHTML='<span style=\\'font-size:12px; font-style:italic;\\'>[Image unavailable]</span>'" />
        </div>
      `;
    } else if (msg.type === 'FILE') {
      const fullUrl = resolveMediaUrl(content);
      const fileName = content.split('/').pop() || 'Attachment';
      messageBodyHtml = `
        <a href="${fullUrl}" target="_blank" download class="file-attachment-card" style="display:flex; align-items:center; gap:8px; padding:8px 12px; background:rgba(0,0,0,0.15); border-radius:8px; text-decoration:none; color:inherit; margin-bottom:4px;">
          <svg width="24" height="24" viewBox="0 0 256 256" fill="currentColor"><path d="M213.66,82.34l-56-56A8,8,0,0,0,152,24H56A16,16,0,0,0,40,40V216a16,16,0,0,0,16,16H200a16,16,0,0,0,16-16V88A8,8,0,0,0,213.66,82.34ZM160,51.31,188.69,80H160ZM200,216H56V40h88V88a8,8,0,0,0,8,8h48V216Z"></path></svg>
          <div style="overflow:hidden; text-overflow:ellipsis; white-space:nowrap; max-width:180px;">
            <div style="font-weight:600; font-size:13px;">${escapeHtml(fileName)}</div>
            <div style="font-size:11px; opacity:0.8;">Click to download</div>
          </div>
        </a>
      `;
    } else {
      messageBodyHtml = `<div class="message-text">${escapeHtml(content)}</div>`;
    }

    html += `
      <div class="message-row ${isOutgoing ? 'outgoing' : 'incoming'}" data-message-id="${msg.id}">
        ${!isOutgoing ? `
          <div class="message-avatar">
            ${getAvatarHtml(msg.senderFullName || msg.senderUsername, msg.senderAvatarUrl, false, 32)}
          </div>
        ` : ''}
        <div class="message-content-group">
          ${!isOutgoing ? `<span class="message-sender-name">${msg.senderFullName || msg.senderUsername}</span>` : ''}
          <div class="message-bubble ${msg.isPinned ? 'is-pinned' : ''}">
            ${msg.isPinned ? `
              <div class="pinned-badge-chip">
                <svg width="11" height="11" viewBox="0 0 256 256" fill="currentColor">
                  <path d="M235.31,164.69,179.31,108.7,208,80A16,16,0,0,0,208,57.37L198.63,48A16,16,0,0,0,176,48L147.31,76.69,91.31,20.69A16,16,0,0,0,68.69,20.69L40,49.37A16,16,0,0,0,40,72L68.69,100.69,20.69,148.69A16,16,0,0,0,20.69,171.31L76.69,227.31A16,16,0,0,0,88,232a15.86,15.86,0,0,0,11.31-4.69L147.31,179.31,176,208a16,16,0,0,0,22.63,0l28.68-28.69a16,16,0,0,0,8-14.62Zm-144,40-40-40L80,136l40,40Zm128-40-40,40L144,169.37l40-40L198.63,144Zm-16-16-40-40L174.63,97.37l40,40ZM91.31,43.31l40,40L116,98.63,76,58.63Z"></path>
                </svg>
                Pinned${msg.pinnedByUsername ? ` by ${escapeHtml(msg.pinnedByUsername)}` : ''}
              </div>
            ` : ''}
            ${msg.replyTo ? `
              <div class="message-reply-quote" data-target-msg-id="${msg.replyTo.id}" title="Click to view quoted message">
                <div class="reply-quote-sender">${escapeHtml(msg.replyTo.senderFullName || msg.replyTo.senderUsername)}</div>
                <div class="reply-quote-content">${escapeHtml(msg.replyTo.content)}</div>
              </div>
            ` : ''}
            ${messageBodyHtml}
            <div class="message-meta">
              <span>${timeFormatted}</span>
              ${msg.isEdited ? `<span class="message-edited-tag" title="Edited">Edited</span>` : ''}
              ${isOutgoing ? `
                <span class="check-icon ${isRead ? 'double-check read' : 'double-check'}" title="${isRead ? 'Read' : 'Delivered'}" style="${isRead ? 'color: rgba(255, 255, 255, 0.96);' : 'opacity: 0.72;'}">
                  <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5">
                    <polyline points="20 6 9 17 4 12"></polyline>
                  </svg>
                </span>
              ` : ''}
            </div>
          </div>
          ${msg.reactions && msg.reactions.length > 0 ? `
            <div class="message-reactions-list">
              ${msg.reactions.map(r => `
                <button class="reaction-badge ${r.reactedByMe ? 'active' : ''}" data-msg-id="${msg.id}" data-emoji="${r.emoji}" title="${r.users ? r.users.join(', ') : ''}">
                  <span class="reaction-emoji">${r.emoji}</span>
                  <span class="reaction-count">${r.count}</span>
                </button>
              `).join('')}
            </div>
          ` : ''}
        </div>

        <div class="message-actions-menu">
          <div class="quick-reactions">
            <button class="reaction-choice-btn" data-msg-id="${msg.id}" data-emoji="👍" title="Like">👍</button>
            <button class="reaction-choice-btn" data-msg-id="${msg.id}" data-emoji="❤️" title="Love">❤️</button>
            <button class="reaction-choice-btn" data-msg-id="${msg.id}" data-emoji="😂" title="Laugh">😂</button>
            <button class="reaction-choice-btn" data-msg-id="${msg.id}" data-emoji="😮" title="Wow">😮</button>
            <button class="reaction-choice-btn" data-msg-id="${msg.id}" data-emoji="😢" title="Sad">😢</button>
            <button class="reaction-choice-btn" data-msg-id="${msg.id}" data-emoji="😡" title="Angry">😡</button>
          </div>
          <div class="actions-divider"></div>
          <button class="msg-action-btn reply" title="Reply" data-reply-id="${msg.id}" data-reply-sender="${escapeHtml(msg.senderFullName || msg.senderUsername)}" data-reply-content="${escapeHtml(msg.content)}">
            <svg width="13" height="13" viewBox="0 0 256 256" fill="currentColor">
              <path d="M224,128a8,8,0,0,1-8,8H59.31l58.35,58.34a8,8,0,0,1-11.32,11.32l-72-72a8,8,0,0,1,0-11.32l72-72a8,8,0,0,1,11.32,11.32L59.31,120H216A8,8,0,0,1,224,128Z"></path>
            </svg>
          </button>
          <button class="msg-action-btn copy" title="Copy text" onclick="navigator.clipboard.writeText('${escapeHtml(msg.content)}')">
            <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
              <rect x="9" y="9" width="13" height="13" rx="2" ry="2"></rect>
              <path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"></path>
            </svg>
          </button>
          ${canPin ? `
            <button class="msg-action-btn pin ${msg.isPinned ? 'active' : ''}" title="${msg.isPinned ? 'Unpin message' : 'Pin message'}" data-pin-id="${msg.id}" data-is-pinned="${msg.isPinned ? 'true' : 'false'}">
              <svg width="13" height="13" viewBox="0 0 256 256" fill="currentColor">
                <path d="M235.31,164.69,179.31,108.7,208,80A16,16,0,0,0,208,57.37L198.63,48A16,16,0,0,0,176,48L147.31,76.69,91.31,20.69A16,16,0,0,0,68.69,20.69L40,49.37A16,16,0,0,0,40,72L68.69,100.69,20.69,148.69A16,16,0,0,0,20.69,171.31L76.69,227.31A16,16,0,0,0,88,232a15.86,15.86,0,0,0,11.31-4.69L147.31,179.31,176,208a16,16,0,0,0,22.63,0l28.68-28.69a16,16,0,0,0,8-14.62Zm-144,40-40-40L80,136l40,40Zm128-40-40,40L144,169.37l40-40L198.63,144Zm-16-16-40-40L174.63,97.37l40,40ZM91.31,43.31l40,40L116,98.63,76,58.63Z"></path>
              </svg>
            </button>
          ` : ''}
          ${isOutgoing && msg.type === 'TEXT' ? `
            <button class="msg-action-btn edit" title="Edit message" data-edit-id="${msg.id}" data-edit-content="${escapeHtml(msg.content)}">
              <svg width="13" height="13" viewBox="0 0 256 256" fill="currentColor">
                <path d="M227.31,73.37,182.63,28.68a16,16,0,0,0-22.63,0L36.69,152A15.86,15.86,0,0,0,32,163.31V208a16,16,0,0,0,16,16H92.69A15.86,15.86,0,0,0,104,219.31L227.31,96a16,16,0,0,0,0-22.63ZM92.69,208H48V163.31l88-88L180.69,120ZM192,108.68,147.31,64l24-24L216,84.68Z"></path>
              </svg>
            </button>
          ` : ''}
          ${isOutgoing ? `
            <button class="msg-action-btn delete" title="Delete message" data-del-id="${msg.id}">
              <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <polyline points="3 6 5 6 21 6"></polyline>
                <path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"></path>
              </svg>
            </button>
          ` : ''}
        </div>
      </div>
    `;
  });

  container.innerHTML = html;
  if (preserveScroll) {
    container.scrollTop = container.scrollHeight - prevScrollHeight + prevScrollTop;
  } else {
    // Auto scroll to bottom
    container.scrollTop = container.scrollHeight;
  }
}

export function renderTyping(typingUsers = []) {
  const container = document.getElementById('typing-indicator-container');
  if (!container) return;

  if (typingUsers.length === 0) {
    container.innerHTML = '';
    return;
  }

  const names = typingUsers.join(', ');
  container.innerHTML = `
    <div class="typing-indicator-row">
      <div class="typing-bubble">
        <span class="typing-dot"></span>
        <span class="typing-dot"></span>
        <span class="typing-dot"></span>
      </div>
      <span class="typing-label">${names} is typing...</span>
    </div>
  `;
}

/* ==========================================================================
   Render Pinned Message Bar
   ========================================================================== */
export function renderPinnedBar(currentIndex = 0) {
  const bar = document.getElementById('pinned-message-bar');
  if (!bar) return;

  const conv = state.getActiveConversation();
  if (!conv) {
    bar.style.display = 'none';
    return;
  }

  const pinned = state.getPinnedMessages() || [];
  if (pinned.length === 0) {
    bar.style.display = 'none';
    return;
  }

  bar.style.display = 'flex';
  const validIdx = Math.max(0, Math.min(currentIndex, pinned.length - 1));
  bar.dataset.currentIndex = String(validIdx);

  const item = pinned[validIdx];
  const authorEl = document.getElementById('pinned-bar-author');
  const countBadge = document.getElementById('pinned-bar-count-badge');
  const textEl = document.getElementById('pinned-bar-text');
  const nextBtn = document.getElementById('pinned-bar-next-btn');
  const unpinBtn = document.getElementById('pinned-bar-unpin-btn');
  const contentWrap = document.getElementById('pinned-bar-content');

  const senderName = item.senderFullName || item.senderUsername || 'Member';
  if (authorEl) {
    authorEl.textContent = `Pinned: ${senderName}`;
  }

  if (countBadge) {
    if (pinned.length > 1) {
      countBadge.textContent = `${validIdx + 1} of ${pinned.length}`;
      countBadge.style.display = 'inline-block';
    } else {
      countBadge.style.display = 'none';
    }
  }

  if (textEl) {
    let snippet = item.content || '';
    if (item.type === 'IMAGE') snippet = 'Photo';
    else if (item.type === 'FILE') snippet = 'File attachment';
    textEl.textContent = snippet;
  }

  if (contentWrap) {
    contentWrap.dataset.targetMsgId = String(item.id);
  }

  if (nextBtn) {
    nextBtn.style.display = (pinned.length > 1) ? 'inline-flex' : 'none';
  }

  const currentUser = state.currentUser;
  const isGroup = conv.type === 'GROUP';
  const members = conv.members || [];
  const myMembership = members.find(m => 
    (currentUser && (m.username === currentUser.username || m.userId === currentUser.id))
  );
  const myRole = myMembership ? myMembership.role : null;
  const canPin = !isGroup || myRole === 'OWNER' || myRole === 'ADMIN';

  if (unpinBtn) {
    unpinBtn.style.display = canPin ? 'inline-flex' : 'none';
    unpinBtn.dataset.pinId = String(item.id);
  }
}

/* ==========================================================================
   Render Conversation Details Drawer
   ========================================================================== */
export function renderDrawer(conv) {
  const drawer = document.getElementById('chat-drawer');
  if (!drawer || !conv) return;

  if (!state.isDrawerOpen) {
    drawer.classList.add('collapsed');
  } else {
    drawer.classList.remove('collapsed');
  }

  const currentUser = state.currentUser;
  const isGroup = conv.type === 'GROUP';
  const members = conv.members || [];
  const myMembership = members.find(m => 
    (currentUser && (m.username === currentUser.username || m.userId === currentUser.id))
  );
  const myRole = myMembership ? myMembership.role : null;
  const isOwner = myRole === 'OWNER';
  const isAdmin = myRole === 'ADMIN' || isOwner;

  document.getElementById('drawer-title').textContent = conv.name || 'Chat';
  document.getElementById('drawer-type-badge').textContent = conv.type || 'DIRECT';
  document.getElementById('drawer-created').textContent = 'Created ' + formatTime(conv.createdAt);

  const descEl = document.getElementById('drawer-description');
  if (descEl) {
    if (conv.description && conv.description.trim()) {
      descEl.textContent = conv.description;
      descEl.style.display = 'block';
    } else if (isGroup) {
      descEl.innerHTML = '<span style="font-style:italic; opacity:0.7;">No group description</span>';
      descEl.style.display = 'block';
    } else {
      descEl.style.display = 'none';
    }
  }

  const groupActions = document.getElementById('drawer-group-actions');
  if (groupActions) {
    groupActions.style.display = (isGroup && isAdmin) ? 'flex' : 'none';
  }

  const addMemberBtn = document.getElementById('drawer-add-member-btn');
  if (addMemberBtn) {
    addMemberBtn.style.display = (isGroup && isAdmin) ? 'flex' : 'none';
  }

  const countEl = document.getElementById('drawer-member-count');
  if (countEl) {
    countEl.textContent = members.length;
  }

  const leaveBtn = document.getElementById('drawer-leave-group-btn');
  if (leaveBtn) {
    leaveBtn.style.display = isGroup ? 'inline-flex' : 'none';
  }

  const avatarSlot = document.getElementById('drawer-avatar-slot');
  avatarSlot.innerHTML = getAvatarHtml(conv.name, conv.avatarUrl, false, 64);

  const membersContainer = document.getElementById('drawer-members-list');

  membersContainer.innerHTML = members.map(m => {
    const isSelf = currentUser && (m.username === currentUser.username || m.userId === currentUser.id);
    const mRole = m.role || 'MEMBER';
    let actionButtonsHtml = '';

    if (isGroup && !isSelf) {
      if (isOwner) {
        if (mRole === 'MEMBER') {
          actionButtonsHtml += `
            <button class="member-action-btn promote-admin" data-user-id="${m.userId}" data-username="${m.username}" title="Promote to Admin">
              <svg width="13" height="13" viewBox="0 0 256 256" fill="currentColor" aria-hidden="true">
                <path d="M208,40H48A16,16,0,0,0,32,56v58.77c0,89.62,75.82,119.34,91,124.38a15.44,15.44,0,0,0,10,0c15.2-5,91-34.76,91-124.38V56A16,16,0,0,0,208,40Zm0,74.77c0,78.42-66.35,104.62-80,109.18-13.65-4.56-80-30.76-80-109.18V56H208ZM165.66,130.34a8,8,0,0,1-11.32,11.32L136,123.31V176a8,8,0,0,1-16,0V123.31l-18.34,18.35a8,8,0,0,1-11.32-11.32l32-32a8,8,0,0,1,11.32,0Z"></path>
              </svg>
            </button>
          `;
        } else if (mRole === 'ADMIN') {
          actionButtonsHtml += `
            <button class="member-action-btn demote-member" data-user-id="${m.userId}" data-username="${m.username}" title="Demote to Member">
              <svg width="13" height="13" viewBox="0 0 256 256" fill="currentColor" aria-hidden="true">
                <path d="M205.66,149.66l-72,72a8,8,0,0,1-11.32,0l-72-72a8,8,0,0,1,11.32-11.32L120,196.69V40a8,8,0,0,1,16,0V196.69l58.34-58.35a8,8,0,0,1,11.32,11.32Z"></path>
              </svg>
            </button>
          `;
        }
        actionButtonsHtml += `
          <button class="member-action-btn transfer-owner" data-user-id="${m.userId}" data-username="${m.username}" title="Transfer Ownership">
            <svg width="13" height="13" viewBox="0 0 256 256" fill="currentColor" aria-hidden="true">
              <path d="M248,80a28,28,0,1,0-51.12,15.77l-26.79,33L146,73.4a28,28,0,1,0-36.06,0L85.91,128.74l-26.79-33a28,28,0,1,0-26.6,12L47,194.63A16,16,0,0,0,62.78,208H193.22A16,16,0,0,0,209,194.63l14.47-86.85A28,28,0,0,0,248,80ZM193.22,192H62.78L48.72,107.61l29.46,36.26a12,12,0,0,0,20.23-2.6L128,74l29.59,67.27a12,12,0,0,0,20.23,2.6l29.46-36.26Z"></path>
            </svg>
          </button>
          <button class="member-action-btn danger kick-member" data-user-id="${m.userId}" data-username="${m.username}" title="Remove from Group">
            ✕
          </button>
        `;
      } else if (isAdmin && mRole === 'MEMBER') {
        actionButtonsHtml += `
          <button class="member-action-btn danger kick-member" data-user-id="${m.userId}" data-username="${m.username}" title="Remove from Group">
            ✕
          </button>
        `;
      }
    }

    return `
      <div class="member-item">
        <div class="member-info">
          ${getAvatarHtml(m.firstName ? `${m.firstName} ${m.lastName}` : m.username, m.avatarUrl, state.isUserOnline(m.username), 32)}
          <div>
            <div class="member-name">${escapeHtml(m.firstName ? `${m.firstName} ${m.lastName}` : m.username)} ${isSelf ? '<span style="font-size:10px; opacity:0.6;">(You)</span>' : ''}</div>
            <div style="font-size:11px; color:var(--color-text-muted);">@${escapeHtml(m.username)}</div>
          </div>
        </div>
        <div style="display:flex; align-items:center; gap:6px;">
          <span class="role-tag ${mRole.toLowerCase()}">${mRole}</span>
          ${actionButtonsHtml ? `<div class="member-row-actions">${actionButtonsHtml}</div>` : ''}
        </div>
      </div>
    `;
  }).join('');

  // Render Pinned Messages in Drawer
  const pinnedSection = document.getElementById('drawer-pinned-section');
  const pinnedCountEl = document.getElementById('drawer-pinned-count');
  const pinnedListEl = document.getElementById('drawer-pinned-list');
  const pinnedMessages = state.getPinnedMessages() || [];

  if (pinnedSection && pinnedCountEl && pinnedListEl) {
    if (pinnedMessages.length === 0) {
      pinnedSection.style.display = 'none';
    } else {
      pinnedSection.style.display = 'block';
      pinnedCountEl.textContent = pinnedMessages.length;
      pinnedListEl.innerHTML = pinnedMessages.map(pm => {
        const sender = escapeHtml(pm.senderFullName || pm.senderUsername || 'User');
        const time = formatTime(pm.pinnedAt || pm.createdAt);
        let snippet = pm.content || '';
        if (pm.type === 'IMAGE') snippet = 'Photo';
        else if (pm.type === 'FILE') snippet = 'File';

        return `
          <div class="drawer-pinned-item" data-target-msg-id="${pm.id}" title="Jump to message">
            <div style="display: flex; justify-content: space-between; align-items: center; font-size: 11px;">
              <span style="font-weight: 600; color: var(--color-primary);">${sender}</span>
              <span style="color: var(--color-text-muted);">${time}</span>
            </div>
            <div style="font-size: 12px; color: var(--color-text-primary); overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">
              ${escapeHtml(snippet)}
            </div>
            ${isAdmin || !isGroup ? `
              <div style="display: flex; justify-content: flex-end; margin-top: 2px;">
                <button type="button" class="btn-icon-subtle drawer-unpin-btn" data-unpin-id="${pm.id}" title="Unpin" style="font-size: 11px; padding: 2px 6px; height: auto;">
                  ✕ Unpin
                </button>
              </div>
            ` : ''}
          </div>
        `;
      }).join('');
    }
  }
}

function escapeHtml(string) {
  const entityMap = {
    '&': '&amp;',
    '<': '&lt;',
    '>': '&gt;',
    '"': '&quot;',
    "'": '&#39;'
  };
  return String(string).replace(/[&<>"']/g, s => entityMap[s]);
}
