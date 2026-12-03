/* ==========================================================================
   ChatPulse WebSocket STOMP Client (SockJS + STOMP)
   Matches Spring Boot WebSocketConfig & WebSocketChatController
   ========================================================================== */

import { CONFIG } from './config.js';

class WebSocketManager {
  constructor() {
    this.stompClient = null;
    this.isConnected = false;
    this.isConnecting = false;
    this.subscriptions = new Map(); // destination -> subscription
    this.listeners = new Map();     // event -> Array<callback>
  }

  on(event, callback) {
    if (!this.listeners.has(event)) {
      this.listeners.set(event, []);
    }
    this.listeners.get(event).push(callback);
  }

  emit(event, data) {
    const handlers = this.listeners.get(event) || [];
    handlers.forEach(fn => fn(data));
  }

  connect(token) {
    if (this.isConnected || this.isConnecting) return;
    this.isConnecting = true;
    this.emit('status', 'connecting');

    // Check if Stomp and SockJS are available in window
    if (typeof window.SockJS === 'undefined' || typeof window.Stomp === 'undefined') {
      console.warn('[WS] SockJS or Stomp library not loaded. Running in local simulated mode.');
      this.isConnecting = false;
      this.isConnected = false;
      this.emit('status', 'demo');
      return;
    }

    try {
      const socket = new window.SockJS(CONFIG.WS_BASE_URL);
      this.stompClient = window.Stomp.over(socket);

      // Disable excessive STOMP debug logs in console
      this.stompClient.debug = () => {};

      const headers = {};
      if (token) {
        headers['Authorization'] = `Bearer ${token}`;
      }

      this.stompClient.connect(
        headers,
        (frame) => {
          this.isConnected = true;
          this.isConnecting = false;
          console.info('[WS] Connected successfully to STOMP broker:', frame);
          this.emit('status', 'connected');

          // Subscribe to global user presence
          this.subscribe('/topic/user/status', (statusUpdate) => {
            this.emit('userStatus', statusUpdate);
          });
        },
        (error) => {
          this.isConnected = false;
          this.isConnecting = false;
          console.warn('[WS] STOMP connection error, falling back to simulated mode:', error);
          this.emit('status', 'offline');
        }
      );
    } catch (err) {
      this.isConnecting = false;
      this.isConnected = false;
      console.warn('[WS] Connection exception:', err);
      this.emit('status', 'offline');
    }
  }

  disconnect() {
    if (this.stompClient && this.isConnected) {
      try {
        this.stompClient.disconnect(() => {
          this.isConnected = false;
          this.emit('status', 'disconnected');
        });
      } catch (err) {
        console.warn('[WS] Disconnect error:', err);
      }
    }
    this.subscriptions.clear();
    this.isConnected = false;
  }

  subscribe(destination, callback) {
    if (!this.isConnected || !this.stompClient) return null;

    if (this.subscriptions.has(destination)) {
      this.unsubscribe(destination);
    }

    try {
      const sub = this.stompClient.subscribe(destination, (message) => {
        try {
          const body = JSON.parse(message.body);
          callback(body);
        } catch {
          callback(message.body);
        }
      });
      this.subscriptions.set(destination, sub);
      return sub;
    } catch (err) {
      console.warn(`[WS] Failed to subscribe to ${destination}:`, err);
      return null;
    }
  }

  unsubscribe(destination) {
    const sub = this.subscriptions.get(destination);
    if (sub) {
      try {
        sub.unsubscribe();
      } catch (err) {
        console.warn(`[WS] Unsubscribe error for ${destination}:`, err);
      }
      this.subscriptions.delete(destination);
    }
  }

  sendMessage(conversationId, content, type = 'TEXT', replyToMessageId = null) {
    if (!this.isConnected || !this.stompClient) {
      return false;
    }
    try {
      this.stompClient.send(
        '/app/chat.sendMessage',
        {},
        JSON.stringify({ conversationId, content, type, replyToMessageId })
      );
      return true;
    } catch (err) {
      console.warn('[WS] Send message failed:', err);
      return false;
    }
  }

  sendTyping(conversationId, isTyping = true) {
    if (!this.isConnected || !this.stompClient) return;
    try {
      this.stompClient.send(
        '/app/chat.typing',
        {},
        JSON.stringify({ conversationId, typing: isTyping })
      );
    } catch (err) {
      console.warn('[WS] Send typing failed:', err);
    }
  }

  sendMarkRead(conversationId) {
    if (!this.isConnected || !this.stompClient) return;
    try {
      this.stompClient.send(
        '/app/chat.markRead',
        {},
        JSON.stringify({ conversationId })
      );
    } catch (err) {
      console.warn('[WS] Send markRead failed:', err);
    }
  }

  sendReaction(conversationId, messageId, emoji) {
    if (!this.isConnected || !this.stompClient) return false;
    try {
      this.stompClient.send(
        '/app/chat.react',
        {},
        JSON.stringify({ conversationId, messageId, emoji })
      );
      return true;
    } catch (err) {
      console.warn('[WS] Send reaction failed:', err);
      return false;
    }
  }
}

export const wsManager = new WebSocketManager();
