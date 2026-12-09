import React, { useState, useEffect, useRef } from 'react';
import { apiRequest } from '../services/api';
import { handleImageError, resolveProductImageUrl } from '../utils/productImage';

const QUICK_BUTTONS = [
  'Track Order',
  'Size Help',
  'Return',
  'Payment',
  'Support',
];

function getOrCreateSessionKey() {
  try {
    let existing = localStorage.getItem('shopkart_chat_session');
    if (!existing) {
      existing = 'sk_' + Math.random().toString(36).slice(2, 12) + Date.now().toString(36);
      localStorage.setItem('shopkart_chat_session', existing);
    }
    return existing;
  } catch {
    return 'sk_' + Date.now().toString(36);
  }
}

export default function ChatbotWidget({ navigateTo, onViewProduct }) {
  const [isOpen, setIsOpen] = useState(false);
  const [sessionKey, setSessionKey] = useState(getOrCreateSessionKey);
  const [inputText, setInputText] = useState('');
  const [sending, setSending] = useState(false);
  const [messages, setMessages] = useState([
    {
      id: 'welcome',
      sender: 'bot',
      text: "Hi! Welcome to ShopKart 👋 Ask me to search outfits (e.g. 'Show shirts under 1500'), track your order, or tap a quick button below.",
      products: [],
      supportOptions: [],
      requiresLogin: false,
    },
  ]);
  const [historyLoaded, setHistoryLoaded] = useState(false);
  const messagesEndRef = useRef(null);

  useEffect(() => {
    if (!isOpen || historyLoaded) return;
    setHistoryLoaded(true);

    apiRequest(`/api/chat/history?sessionKey=${encodeURIComponent(sessionKey)}`).then((res) => {
      if (res.ok && Array.isArray(res.data) && res.data.length > 0) {
        const restored = [];
        res.data.forEach((entry) => {
          restored.push({
            id: `u-${entry.id}`,
            sender: 'user',
            text: entry.userMessage,
          });
          restored.push({
            id: `b-${entry.id}`,
            sender: 'bot',
            text: entry.botReply,
            products: [],
            supportOptions: [],
            requiresLogin: false,
          });
        });
        setMessages((prev) => [prev[0], ...restored]);
      }
    });
  }, [isOpen, historyLoaded, sessionKey]);

  useEffect(() => {
    if (isOpen) {
      messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' });
    }
  }, [messages, isOpen, sending]);

  const sendMessage = async (textOverride) => {
    const cleanMsg = (textOverride ?? inputText).trim();
    if (!cleanMsg || sending) return;

    const userBubble = {
      id: `u-${Date.now()}`,
      sender: 'user',
      text: cleanMsg,
    };
    setMessages((prev) => [...prev, userBubble]);
    if (!textOverride) {
      setInputText('');
    }
    setSending(true);

    const res = await apiRequest('/api/chat', {
      method: 'POST',
      body: JSON.stringify({
        message: cleanMsg,
        sessionKey,
        channel: typeof window !== 'undefined' && window.innerWidth <= 640 ? 'MOBILE_WEB' : 'WEB',
      }),
    });

    setSending(false);

    if (res.ok && res.data) {
      if (res.data.sessionKey && res.data.sessionKey !== sessionKey) {
        setSessionKey(res.data.sessionKey);
        try {
          localStorage.setItem('shopkart_chat_session', res.data.sessionKey);
        } catch {}
      }
      setMessages((prev) => [
        ...prev,
        {
          id: `b-${Date.now()}`,
          sender: 'bot',
          text: res.data.reply,
          products: Array.isArray(res.data.products) ? res.data.products : [],
          supportOptions: Array.isArray(res.data.supportOptions) ? res.data.supportOptions : [],
          requiresLogin: !!res.data.requiresLogin,
        },
      ]);
    } else {
      setMessages((prev) => [
        ...prev,
        {
          id: `err-${Date.now()}`,
          sender: 'bot',
          text: res.error || 'Sorry, I could not reach ShopKart assistant right now.',
          products: [],
          supportOptions: ['Email: support@shopkart.com'],
          requiresLogin: false,
        },
      ]);
    }
  };

  return (
    <div className="chatbot-root" aria-live="polite">
      {isOpen && (
        <section className="chatbot-window" aria-label="ShopKart Help Assistant">
          <header className="chatbot-header">
            <div className="chatbot-header-info">
              <span className="chatbot-avatar">🛍️</span>
              <div>
                <div className="chatbot-title">ShopKart Assistant</div>
                <div className="chatbot-subtitle">Instant Store Helper</div>
              </div>
            </div>
            <button
              type="button"
              className="chatbot-close-btn"
              onClick={() => setIsOpen(false)}
              aria-label="Close chat"
            >
              ✕
            </button>
          </header>

          <div className="chatbot-messages">
            {messages.map((msg) => (
              <div key={msg.id} className={`chat-msg-row ${msg.sender}`}>
                <div className={`chat-bubble ${msg.sender}`}>
                  <div>{msg.text}</div>

                  {msg.requiresLogin && (
                    <button
                      type="button"
                      className="btn btn-primary chat-inline-action"
                      onClick={() => {
                        setIsOpen(false);
                        navigateTo('login');
                      }}
                    >
                      Go to Sign In
                    </button>
                  )}

                  {msg.products && msg.products.length > 0 && (
                    <div className="chat-products-list">
                      {msg.products.map((prod) => {
                        const thumb = prod.imageUrls && prod.imageUrls.length > 0
                          ? resolveProductImageUrl(prod.imageUrls[0])
                          : resolveProductImageUrl('');
                        return (
                          <div key={prod.id} className="chat-product-card">
                            <img
                              src={thumb}
                              alt={prod.name}
                              className="chat-product-thumb"
                              onError={handleImageError}
                            />
                            <div className="chat-product-meta">
                              <div className="chat-product-name">{prod.name}</div>
                              <div className="chat-product-price">₹{Number(prod.price).toFixed(0)}</div>
                            </div>
                            <button
                              type="button"
                              className="btn btn-accent chat-product-view-btn"
                              onClick={() => {
                                setIsOpen(false);
                                if (onViewProduct) onViewProduct(prod);
                              }}
                            >
                              View
                            </button>
                          </div>
                        );
                      })}
                    </div>
                  )}

                  {msg.supportOptions && msg.supportOptions.length > 0 && (
                    <div className="chat-support-options">
                      {msg.supportOptions.map((opt, idx) => (
                        <div key={idx} className="chat-support-item">• {opt}</div>
                      ))}
                    </div>
                  )}
                </div>
              </div>
            ))}

            {sending && (
              <div className="chat-msg-row bot">
                <div className="chat-bubble bot chat-typing">Thinking...</div>
              </div>
            )}
            <div ref={messagesEndRef} />
          </div>

          <div className="chatbot-quick-bar">
            {QUICK_BUTTONS.map((label) => (
              <button
                key={label}
                type="button"
                className="chatbot-quick-chip"
                disabled={sending}
                onClick={() => sendMessage(label)}
              >
                {label}
              </button>
            ))}
          </div>

          <form
            className="chatbot-input-form"
            onSubmit={(e) => {
              e.preventDefault();
              sendMessage();
            }}
          >
            <input
              type="text"
              className="chatbot-input"
              placeholder="Ask about shirts under 1500, orders..."
              value={inputText}
              onChange={(e) => setInputText(e.target.value)}
            />
            <button
              type="submit"
              className="btn btn-primary chatbot-send-btn"
              disabled={sending || !inputText.trim()}
            >
              Send
            </button>
          </form>
        </section>
      )}

      <button
        type="button"
        className="chatbot-fab"
        onClick={() => setIsOpen((prev) => !prev)}
        aria-label={isOpen ? 'Close ShopKart Chat' : 'Open ShopKart Chat'}
      >
        <span>{isOpen ? '✕' : '💬'}</span>
        <span className="chatbot-fab-label">{isOpen ? 'Close' : 'Help Chat'}</span>
      </button>
    </div>
  );
}
