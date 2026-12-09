import net from 'node:net';
import http from 'node:http';

const SMTP_HOST = process.env.DEV_MAIL_HOST || '127.0.0.1';
const SMTP_PORT = Number(process.env.DEV_MAIL_SMTP_PORT || 1025);
const WEB_PORT = Number(process.env.DEV_MAIL_WEB_PORT || 8025);
const MAX_MESSAGES = 100;

const messages = [];
let nextId = 1;

function decodeQuotedPrintable(input) {
  if (!input) return '';
  const unfolded = input.replace(/=\r?\n/g, '');
  const bytes = [];
  for (let i = 0; i < unfolded.length; i++) {
    const ch = unfolded[i];
    if (ch === '=' && i + 2 < unfolded.length && /^[0-9a-fA-F]{2}$/.test(unfolded.slice(i + 1, i + 3))) {
      bytes.push(parseInt(unfolded.slice(i + 1, i + 3), 16));
      i += 2;
    } else {
      const buf = Buffer.from(ch, 'utf8');
      for (const b of buf) bytes.push(b);
    }
  }
  return Buffer.from(bytes).toString('utf8');
}

function decodeMimeWord(str) {
  if (!str) return '';
  return str.replace(/=\?([^?]+)\?([BQ])\?([^?]+)\?=/gi, (_, _charset, enc, payload) => {
    try {
      if (enc.toUpperCase() === 'B') {
        return Buffer.from(payload, 'base64').toString('utf8');
      }
      return decodeQuotedPrintable(payload.replace(/_/g, ' '));
    } catch {
      return payload;
    }
  });
}

function splitHeadersAndBody(raw) {
  const match = raw.match(/\r?\n\r?\n/);
  if (!match) return { headerText: raw, bodyText: '' };
  const idx = match.index;
  return {
    headerText: raw.slice(0, idx),
    bodyText: raw.slice(idx + match[0].length),
  };
}

function parseHeaders(headerText) {
  const unfolded = headerText.replace(/\r?\n[ \t]+/g, ' ');
  const headers = {};
  for (const line of unfolded.split(/\r?\n/)) {
    const colon = line.indexOf(':');
    if (colon <= 0) continue;
    const key = line.slice(0, colon).trim().toLowerCase();
    const val = line.slice(colon + 1).trim();
    headers[key] = decodeMimeWord(val);
  }
  return headers;
}

function extractBoundary(contentType) {
  if (!contentType) return null;
  const m = contentType.match(/boundary=(?:"([^"]+)"|([^;\s]+))/i);
  return m ? (m[1] || m[2]) : null;
}

function extractFilename(contentDisposition, contentType) {
  const source = `${contentDisposition || ''}; ${contentType || ''}`;
  const m = source.match(/(?:filename|name)=(?:"([^"]+)"|([^;\s]+))/i);
  return m ? (m[1] || m[2]) : 'attachment.bin';
}

function parseMimeEntity(rawEntity) {
  const { headerText, bodyText } = splitHeadersAndBody(rawEntity);
  const headers = parseHeaders(headerText);
  const contentType = headers['content-type'] || 'text/plain; charset=utf-8';
  const encoding = (headers['content-transfer-encoding'] || '').toLowerCase();
  const disposition = headers['content-disposition'] || '';

  const boundary = extractBoundary(contentType);
  if (boundary) {
    const delimiter = `--${boundary}`;
    const rawParts = bodyText.split(delimiter);
    let html = '';
    let text = '';
    const attachments = [];

    for (let i = 1; i < rawParts.length; i++) {
      let part = rawParts[i];
      if (part.startsWith('--')) break;
      part = part.replace(/^\r?\n/, '').replace(/\r?\n$/, '');
      if (!part) continue;
      const parsed = parseMimeEntity(part);
      if (parsed.html && !html) html = parsed.html;
      if (parsed.text && !text) text = parsed.text;
      attachments.push(...parsed.attachments);
    }
    return { headers, html, text, attachments };
  }

  let decodedStr = bodyText;
  let decodedBuf = Buffer.from(bodyText, 'utf8');
  if (encoding === 'base64') {
    const cleanB64 = bodyText.replace(/\s+/g, '');
    decodedBuf = Buffer.from(cleanB64, 'base64');
    decodedStr = decodedBuf.toString('utf8');
  } else if (encoding === 'quoted-printable') {
    decodedStr = decodeQuotedPrintable(bodyText);
    decodedBuf = Buffer.from(decodedStr, 'utf8');
  }

  const lowerType = contentType.toLowerCase();
  const isAttachment =
    disposition.toLowerCase().includes('attachment') ||
    lowerType.includes('application/pdf') ||
    lowerType.includes('application/octet-stream');

  if (isAttachment) {
    return {
      headers,
      html: '',
      text: '',
      attachments: [
        {
          filename: extractFilename(disposition, contentType),
          contentType: contentType.split(';')[0].trim(),
          size: decodedBuf.length,
          data: decodedBuf,
        },
      ],
    };
  }

  if (lowerType.includes('text/html')) {
    return { headers, html: decodedStr, text: '', attachments: [] };
  }
  return { headers, html: '', text: decodedStr, attachments: [] };
}

function parseEmail(rawData, envelopeFrom, envelopeTo) {
  const parsed = parseMimeEntity(rawData);
  const subject = parsed.headers['subject'] || '(No Subject)';
  const from = parsed.headers['from'] || envelopeFrom || '';
  const to = parsed.headers['to'] || envelopeTo.join(', ') || '';
  const plainFallback = (parsed.html || parsed.text || '').replace(/<[^>]+>/g, ' ');
  const otpMatch = plainFallback.match(/\b(\d{6})\b/);
  return {
    id: nextId++,
    from,
    to,
    subject,
    html: parsed.html,
    text: parsed.text,
    otpCode: subject.toLowerCase().includes('verification') && otpMatch ? otpMatch[1] : null,
    attachments: parsed.attachments,
    receivedAt: new Date().toISOString(),
  };
}

const smtpServer = net.createServer((socket) => {
  socket.setEncoding('utf8');
  let buffer = '';
  let inData = false;
  let dataLines = [];
  let authLoginStep = 0; // 1 = expecting user, 2 = expecting pass
  let envelopeFrom = '';
  let envelopeTo = [];

  const sendLine = (line) => {
    if (!socket.destroyed) socket.write(line + '\r\n');
  };

  sendLine('220 localhost ESMTP ShopKart-DevMail');

  const processLine = (line) => {
    if (inData) {
      if (line === '.') {
        inData = false;
        const rawEmail = dataLines.join('\r\n');
        dataLines = [];
        try {
          const msg = parseEmail(rawEmail, envelopeFrom, envelopeTo);
          messages.unshift(msg);
          if (messages.length > MAX_MESSAGES) messages.length = MAX_MESSAGES;
        } catch (err) {
          console.error('[DevMail] Failed parsing MIME:', err.message);
        }
        sendLine('250 2.0.0 OK queued');
      } else {
        dataLines.push(line.startsWith('..') ? line.slice(1) : line);
      }
      return;
    }

    if (authLoginStep === 1) {
      authLoginStep = 2;
      sendLine('334 UGFzc3dvcmQ6'); // "Password:"
      return;
    }
    if (authLoginStep === 2) {
      authLoginStep = 0;
      sendLine('235 2.7.0 Authentication successful');
      return;
    }

    const upper = line.toUpperCase();
    if (upper.startsWith('EHLO')) {
      sendLine('250-localhost Hello');
      sendLine('250-AUTH PLAIN LOGIN');
      sendLine('250 8BITMIME');
    } else if (upper.startsWith('HELO')) {
      sendLine('250 localhost Hello');
    } else if (upper.startsWith('AUTH LOGIN')) {
      authLoginStep = 1;
      sendLine('334 VXNlcm5hbWU6'); // "Username:"
    } else if (upper.startsWith('AUTH PLAIN')) {
      sendLine('235 2.7.0 Authentication successful');
    } else if (upper.startsWith('MAIL FROM:')) {
      envelopeFrom = line.slice(10).trim().replace(/[<>]/g, '');
      envelopeTo = [];
      sendLine('250 2.1.0 OK');
    } else if (upper.startsWith('RCPT TO:')) {
      envelopeTo.push(line.slice(8).trim().replace(/[<>]/g, ''));
      sendLine('250 2.1.5 OK');
    } else if (upper === 'DATA') {
      inData = true;
      dataLines = [];
      sendLine('354 Start mail input; end with <CRLF>.<CRLF>');
    } else if (upper === 'RSET') {
      envelopeFrom = '';
      envelopeTo = [];
      sendLine('250 2.0.0 OK');
    } else if (upper === 'NOOP') {
      sendLine('250 2.0.0 OK');
    } else if (upper === 'QUIT') {
      sendLine('221 2.0.0 Bye');
      socket.end();
    } else {
      sendLine('250 OK');
    }
  };

  socket.on('data', (chunk) => {
    buffer += chunk;
    let nlIdx;
    while ((nlIdx = buffer.indexOf('\n')) !== -1) {
      const line = buffer.slice(0, nlIdx).replace(/\r$/, '');
      buffer = buffer.slice(nlIdx + 1);
      processLine(line);
    }
  });

  socket.on('error', () => {});
});

const INBOX_HTML = `<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width,initial-scale=1" />
  <title>ShopKart Dev Test Inbox</title>
  <style>
    * { box-sizing: border-box; }
    body { margin: 0; font-family: system-ui, -apple-system, sans-serif; background: #f1f5f9; color: #0f172a; }
    header { background: #111827; color: #fff; padding: 14px 20px; display: flex; justify-content: space-between; align-items: center; gap: 12px; flex-wrap: wrap; }
    header h1 { margin: 0; font-size: 1.05rem; }
    header small { color: #9ca3af; font-size: 0.78rem; }
    .hdr-actions { display: flex; gap: 8px; }
    button { cursor: pointer; border-radius: 6px; padding: 7px 12px; font-weight: 600; font-size: 0.82rem; border: 1px solid #374151; background: #1f2937; color: #fff; }
    button:hover { background: #374151; }
    .layout { display: grid; grid-template-columns: 360px 1fr; height: calc(100vh - 60px); }
    .list { background: #fff; border-right: 1px solid #e2e8f0; overflow-y: auto; }
    .item { padding: 14px 16px; border-bottom: 1px solid #f1f5f9; cursor: pointer; }
    .item:hover { background: #f8fafc; }
    .item.active { background: #eff6ff; border-left: 4px solid #2563eb; }
    .item-sub { font-weight: 700; font-size: 0.9rem; margin-bottom: 4px; }
    .item-meta { font-size: 0.78rem; color: #64748b; display: flex; justify-content: space-between; gap: 8px; }
    .otp-chip { display: inline-block; margin-top: 6px; background: #fef3c7; color: #b45309; font-weight: 800; font-family: monospace; font-size: 0.85rem; padding: 2px 8px; border-radius: 999px; border: 1px solid #fcd34d; }
    .viewer { padding: 20px; overflow-y: auto; }
    .card { background: #fff; border: 1px solid #e2e8f0; border-radius: 12px; padding: 18px; }
    .att-bar { display: flex; gap: 8px; flex-wrap: wrap; margin: 12px 0; }
    .att-link { display: inline-flex; align-items: center; gap: 6px; background: #ecfdf5; border: 1px solid #6ee7b7; color: #065f46; padding: 6px 12px; border-radius: 8px; text-decoration: none; font-weight: 600; font-size: 0.82rem; }
    iframe { width: 100%; min-height: 460px; border: 1px solid #e2e8f0; border-radius: 8px; background: #fff; }
    .empty { padding: 40px 20px; text-align: center; color: #64748b; }
    @media (max-width: 820px) { .layout { grid-template-columns: 1fr; height: auto; } .list { max-height: 42vh; } }
  </style>
</head>
<body>
  <header>
    <div>
      <h1>📬 ShopKart Local Test Mail Inbox</h1>
      <small>Capturing SMTP on 127.0.0.1:${SMTP_PORT} (No real email password required)</small>
    </div>
    <div class="hdr-actions">
      <button onclick="loadMessages()">↻ Refresh</button>
      <button onclick="clearInbox()">🗑 Clear</button>
    </div>
  </header>
  <div class="layout">
    <div class="list" id="msgList"></div>
    <div class="viewer" id="msgViewer"><div class="empty">Select an email to inspect the OTP or Payment Slip PDF.</div></div>
  </div>
  <script>
    let allMsgs = [];
    let selectedId = null;

    function esc(s) {
      return String(s || '').replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;');
    }

    async function loadMessages() {
      const res = await fetch('/api/messages');
      allMsgs = await res.json();
      if (!selectedId && allMsgs.length > 0) selectedId = allMsgs[0].id;
      renderList();
      renderViewer();
    }

    async function clearInbox() {
      await fetch('/api/clear', { method: 'POST' });
      selectedId = null;
      loadMessages();
    }

    function renderList() {
      const el = document.getElementById('msgList');
      if (allMsgs.length === 0) {
        el.innerHTML = '<div class="empty">No emails captured yet.<br/><br/>Click <b>Send OTP</b> at ShopKart Checkout and your email will appear here automatically.</div>';
        return;
      }
      el.innerHTML = allMsgs.map(m => \`
        <div class="item \${m.id === selectedId ? 'active' : ''}" onclick="selectedId=\${m.id};renderList();renderViewer();">
          <div class="item-sub">\${esc(m.subject)}</div>
          <div class="item-meta">
            <span>To: \${esc(m.to)}</span>
            <span>\${new Date(m.receivedAt).toLocaleTimeString()}</span>
          </div>
          \${m.otpCode ? \`<span class="otp-chip">OTP: \${esc(m.otpCode)}</span>\` : ''}
        </div>\`).join('');
    }

    function renderViewer() {
      const el = document.getElementById('msgViewer');
      const m = allMsgs.find(x => x.id === selectedId);
      if (!m) {
        el.innerHTML = '<div class="empty">Select an email from the list to view its OTP code or PDF attachment.</div>';
        return;
      }
      const atts = (m.attachments || []).map((a, idx) =>
        \`<a class="att-link" href="/api/messages/\${m.id}/attachments/\${idx}" target="_blank">📎 \${esc(a.filename)} (\${Math.round(a.size/1024)} KB)</a>\`
      ).join('');
      el.innerHTML = \`
        <div class="card">
          <h2 style="margin:0 0 8px 0;font-size:1.15rem;">\${esc(m.subject)}</h2>
          <div style="font-size:0.84rem;color:#475569;margin-bottom:8px;">
            <b>From:</b> \${esc(m.from)} &nbsp;|&nbsp; <b>To:</b> \${esc(m.to)} &nbsp;|&nbsp; <b>Time:</b> \${new Date(m.receivedAt).toLocaleString()}
          </div>
          \${m.otpCode ? \`<div style="margin:10px 0;"><span class="otp-chip" style="font-size:1.1rem;padding:4px 12px;">6-Digit OTP: \${esc(m.otpCode)}</span></div>\` : ''}
          \${atts ? \`<div class="att-bar">\${atts}</div>\` : ''}
          <iframe srcdoc="\${esc(m.html || '<pre>' + esc(m.text) + '</pre>')}"></iframe>
        </div>\`;
    }

    loadMessages();
    setInterval(loadMessages, 3000);
  </script>
</body>
</html>`;

const webServer = http.createServer((req, res) => {
  const url = new URL(req.url || '/', `http://localhost:${WEB_PORT}`);

  if (req.method === 'GET' && url.pathname === '/') {
    res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' });
    res.end(INBOX_HTML);
    return;
  }

  if (req.method === 'GET' && url.pathname === '/api/messages') {
    const publicList = messages.map((m) => ({
      id: m.id,
      from: m.from,
      to: m.to,
      subject: m.subject,
      html: m.html,
      text: m.text,
      otpCode: m.otpCode,
      receivedAt: m.receivedAt,
      attachments: (m.attachments || []).map((a) => ({
        filename: a.filename,
        contentType: a.contentType,
        size: a.size,
      })),
    }));
    res.writeHead(200, { 'Content-Type': 'application/json' });
    res.end(JSON.stringify(publicList));
    return;
  }

  const attMatch = url.pathname.match(/^\/api\/messages\/(\d+)\/attachments\/(\d+)$/);
  if (req.method === 'GET' && attMatch) {
    const msg = messages.find((m) => m.id === Number(attMatch[1]));
    const att = msg?.attachments?.[Number(attMatch[2])];
    if (!att) {
      res.writeHead(404, { 'Content-Type': 'text/plain' });
      res.end('Attachment not found');
      return;
    }
    res.writeHead(200, {
      'Content-Type': att.contentType || 'application/octet-stream',
      'Content-Disposition': `inline; filename="${att.filename}"`,
    });
    res.end(att.data);
    return;
  }

  if (req.method === 'POST' && url.pathname === '/api/clear') {
    messages.length = 0;
    res.writeHead(200, { 'Content-Type': 'application/json' });
    res.end('{"cleared":true}');
    return;
  }

  res.writeHead(404, { 'Content-Type': 'text/plain' });
  res.end('Not found');
});

smtpServer.listen(SMTP_PORT, SMTP_HOST, () => {
  console.log(`[DevMail] SMTP capture listening on ${SMTP_HOST}:${SMTP_PORT}`);
});

webServer.listen(WEB_PORT, '0.0.0.0', () => {
  console.log(`[DevMail] Web test inbox listening on http://localhost:${WEB_PORT}`);
});
