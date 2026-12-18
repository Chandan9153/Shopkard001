import React, { useState, useEffect, useRef } from 'react';
import { apiRequest } from '../services/api';
import { useAuth } from '../context/AuthContext';
import { handleImageError, resolveProductImageUrl } from '../utils/productImage';

const QUICK_BUTTONS = [
  'Track Order',
  'Size Help',
  'Return',
  'Payment',
  'Support',
];

function createFreshSessionKey(username) {
  const prefix = username ? `sk_${username.replace(/[^a-zA-Z0-9]/g, '').slice(0, 8)}_` : 'sk_guest_';
  return prefix + Math.random().toString(36).slice(2, 10) + Date.now().toString(36);
}

function createWelcomeMessage(username) {
  return {
    id: `welcome-${Date.now()}`,
    sender: 'bot',
    text: username
      ? `Hi ${username}! Welcome to ShopKart 👋 Ask me anything, search outfits (e.g. 'Show shirts under 1500'), or track your order.`
      : "Hi! Welcome to ShopKart 👋 Ask me to search outfits (e.g. 'Show shirts under 1500'), check size/return rules, or tap a quick button below.",
    products: [],
    supportOptions: [],
    requiresLogin: false,
  };
}

export default function ChatbotWidget({ navigateTo, onViewProduct }) {
  const { currentUser } = useAuth();
  const userIdentity = currentUser?.username || 'guest';

  const [isOpen, setIsOpen] = useState(false);
  const [sessionKey, setSessionKey] = useState(() => createFreshSessionKey(currentUser?.username));
  const [inputText, setInputText] = useState('');
  const [sending, setSending] = useState(false);
  const [engineLabel, setEngineLabel] = useState('ShopKart AI Assistant');
  const [messages, setMessages] = useState(() => [createWelcomeMessage(currentUser?.username)]);
  const messagesEndRef = useRef(null);

  // Fresh isolated chat whenever the user logs in, logs out, or switches accounts
  useEffect(() => {
    setSessionKey(createFreshSessionKey(currentUser?.username));
    setMessages([createWelcomeMessage(currentUser?.username)]);
    setInputText('');
  }, [userIdentity]);

  const handleRefreshChat = () => {
    setSessionKey(createFreshSessionKey(currentUser?.username));
    setMessages([createWelcomeMessage(currentUser?.username)]);
    setInputText('');
  };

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
      }
      if (res.data.engine === 'GEMINI_FREE') {
        setEngineLabel('Gemini Free AI');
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
                <div className="chatbot-subtitle">{engineLabel}</div>
              </div>
            </div>
            <div style={{ display: 'flex', alignItems: 'center', gap: '0.35rem' }}>
              <button
                type="button"
                className="chatbot-refresh-btn"
                onClick={handleRefreshChat}
                title="Start fresh chat"
                aria-label="Refresh chat"
              >
                ↻ New Chat
              </button>
              <button
                type="button"
                className="chatbot-close-btn"
                onClick={() => setIsOpen(false)}
                aria-label="Close chat"
              >
                ✕
              </button>
            </div>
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
