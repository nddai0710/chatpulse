/* ==========================================================================
   ChatPulse Configuration & Mock Data
   ========================================================================== */

const PRODUCTION_BACKEND_URL = 'https://chatpulse-api-dddm.onrender.com';

function resolveBackendUrl() {
  if (typeof window === 'undefined') return 'http://localhost:8080';

  // 1. Check URL query param (e.g. ?backend=https://chatpulse-api.onrender.com)
  const urlParams = new URLSearchParams(window.location.search);
  const paramBackend = urlParams.get('backend') || urlParams.get('api');
  if (paramBackend) {
    const cleanUrl = paramBackend.replace(/\/+$/, '');
    localStorage.setItem('chatpulse_backend_url', cleanUrl);
    return cleanUrl;
  }

  // 2. Check localStorage saved custom backend URL
  const savedBackend = localStorage.getItem('chatpulse_backend_url');
  if (savedBackend) {
    return savedBackend.replace(/\/+$/, '');
  }

  // 3. Check window global override (e.g. injected in index.html)
  if (window.CHAT_BACKEND_URL) {
    return window.CHAT_BACKEND_URL.replace(/\/+$/, '');
  }

  // 4. Default: If running on same port as backend (8080), local dev, or Cloud production
  const hostname = window.location.hostname || 'localhost';
  if (window.location.port === '8080') {
    return window.location.origin;
  }
  const isLocalHost = hostname === 'localhost'
    || hostname === '127.0.0.1'
    || hostname.startsWith('192.168.')
    || hostname.startsWith('10.');
  if (isLocalHost) {
    return `http://${hostname}:8080`;
  }
  return PRODUCTION_BACKEND_URL;
}

function resolveWsUrl(backendUrl) {
  const cleanUrl = backendUrl.replace(/\/+$/, '');
  return `${cleanUrl}/ws`;
}

const BACKEND_URL = resolveBackendUrl();

export const CONFIG = {
  API_BASE_URL: BACKEND_URL,
  WS_BASE_URL: resolveWsUrl(BACKEND_URL),
  LOCAL_STORAGE_TOKEN_KEY: 'chatpulse_access_token',
  LOCAL_STORAGE_REFRESH_TOKEN_KEY: 'chatpulse_refresh_token',
  LOCAL_STORAGE_USER_KEY: 'chatpulse_current_user',
  LOCAL_STORAGE_THEME_KEY: 'chatpulse_theme',
  LOCAL_STORAGE_DEMO_KEY: 'chatpulse_demo_mode',
  LOCAL_STORAGE_BACKEND_KEY: 'chatpulse_backend_url'
};

export const PRESET_USERS = [
  {
    username: 'john_doe',
    password: 'user123',
    firstName: 'John',
    lastName: 'Doe',
    fullName: 'John Doe',
    role: 'User',
    avatar: 'https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?auto=format&fit=crop&w=120&q=80',
    color: '#FF5A36'
  },
  {
    username: 'jane_doe',
    password: 'user123',
    firstName: 'Jane',
    lastName: 'Doe',
    fullName: 'Jane Doe',
    role: 'User',
    avatar: 'https://images.unsplash.com/photo-1494790108377-be9c29b29330?auto=format&fit=crop&w=120&q=80',
    color: '#0D9488'
  },
  {
    username: 'admin',
    password: 'admin123',
    firstName: 'System',
    lastName: 'Admin',
    fullName: 'System Admin',
    role: 'Admin',
    avatar: 'https://images.unsplash.com/photo-1570295999919-56ceb5ecca61?auto=format&fit=crop&w=120&q=80',
    color: '#D97706'
  }
];

export const MOCK_CONVERSATIONS = [
  {
    id: 1,
    name: 'Weekend Hangout',
    type: 'GROUP',
    status: 'ACTIVE',
    avatarUrl: 'https://images.unsplash.com/photo-1522071820081-009f0129c71c?auto=format&fit=crop&w=120&q=80',
    description: 'Plans, coffee spots, and weekend photos.',
    createdBy: 1,
    createdAt: new Date(Date.now() - 86400000 * 3).toISOString(),
    members: [
      { id: 1, userId: 1, username: 'admin', firstName: 'System', lastName: 'Admin', role: 'OWNER' },
      { id: 2, userId: 2, username: 'john_doe', firstName: 'John', lastName: 'Doe', role: 'ADMIN' },
      { id: 3, userId: 3, username: 'jane_doe', firstName: 'Jane', lastName: 'Doe', role: 'MEMBER' }
    ],
    lastMessage: 'Count me in for Saturday morning coffee.',
    lastMessageTime: '10:45 AM',
    unreadCount: 2
  },
  {
    id: 2,
    name: 'Jane Doe',
    type: 'PRIVATE',
    status: 'ACTIVE',
    avatarUrl: 'https://images.unsplash.com/photo-1494790108377-be9c29b29330?auto=format&fit=crop&w=120&q=80',
    description: '',
    createdBy: 2,
    createdAt: new Date(Date.now() - 86400000).toISOString(),
    members: [
      { id: 2, userId: 2, username: 'john_doe', firstName: 'John', lastName: 'Doe', role: 'OWNER' },
      { id: 3, userId: 3, username: 'jane_doe', firstName: 'Jane', lastName: 'Doe', role: 'MEMBER' }
    ],
    lastMessage: 'Sent over the playlist link!',
    lastMessageTime: 'Yesterday',
    unreadCount: 0
  },
  {
    id: 3,
    name: 'Studio Crew',
    type: 'GROUP',
    status: 'ACTIVE',
    avatarUrl: 'https://images.unsplash.com/photo-1531403009284-440f080d1e12?auto=format&fit=crop&w=120&q=80',
    description: 'Quick feedback, links, and launch prep.',
    createdBy: 2,
    createdAt: new Date(Date.now() - 86400000 * 5).toISOString(),
    members: [
      { id: 2, userId: 2, username: 'john_doe', firstName: 'John', lastName: 'Doe', role: 'OWNER' },
      { id: 1, userId: 1, username: 'admin', firstName: 'System', lastName: 'Admin', role: 'MEMBER' }
    ],
    lastMessage: 'New icons are up and ready to test.',
    lastMessageTime: 'Oct 19',
    unreadCount: 0
  }
];

export const MOCK_MESSAGES = {
  1: [
    {
      id: 101,
      conversationId: 1,
      senderId: 1,
      senderUsername: 'admin',
      senderFullName: 'System Admin',
      content: 'Meet at The Workshop around 9:30 AM this Saturday.',
      type: 'TEXT',
      status: 'SENT',
      createdAt: new Date(Date.now() - 3600000 * 2).toISOString(),
      isPinned: true,
      pinnedAt: new Date(Date.now() - 3600000 * 2).toISOString(),
      pinnedBy: 1,
      pinnedByUsername: 'admin'
    },
    {
      id: 102,
      conversationId: 1,
      senderId: 3,
      senderUsername: 'jane_doe',
      senderFullName: 'Jane Doe',
      content: 'Love that spot. Should I bring film for the camera?',
      type: 'TEXT',
      status: 'SENT',
      createdAt: new Date(Date.now() - 3600000).toISOString(),
      reactions: [
        { emoji: '🔥', count: 2, users: ['admin', 'john_doe'], reactedByMe: true },
        { emoji: '👍', count: 1, users: ['admin'], reactedByMe: false }
      ]
    },
    {
      id: 103,
      conversationId: 1,
      senderId: 2,
      senderUsername: 'john_doe',
      senderFullName: 'John Doe',
      content: 'Count me in for Saturday morning coffee.',
      type: 'TEXT',
      status: 'SENT',
      createdAt: new Date(Date.now() - 1800000).toISOString(),
      replyTo: {
        id: 102,
        senderId: 3,
        senderUsername: 'jane_doe',
        senderFullName: 'Jane Doe',
        content: 'Love that spot. Should I bring film for the camera?',
        type: 'TEXT'
      }
    }
  ],
  2: [
    {
      id: 201,
      conversationId: 2,
      senderId: 3,
      senderUsername: 'jane_doe',
      senderFullName: 'Jane Doe',
      content: 'Hey John, do you still have that road trip playlist?',
      type: 'TEXT',
      status: 'SENT',
      createdAt: new Date(Date.now() - 7200000).toISOString()
    },
    {
      id: 202,
      conversationId: 2,
      senderId: 2,
      senderUsername: 'john_doe',
      senderFullName: 'John Doe',
      content: 'Sent over the playlist link!',
      type: 'TEXT',
      status: 'SENT',
      createdAt: new Date(Date.now() - 3600000).toISOString()
    }
  ],
  3: [
    {
      id: 301,
      conversationId: 3,
      senderId: 1,
      senderUsername: 'admin',
      senderFullName: 'System Admin',
      content: 'New icons are up and ready to test.',
      type: 'TEXT',
      status: 'SENT',
      createdAt: new Date(Date.now() - 86400000).toISOString()
    }
  ]
};
