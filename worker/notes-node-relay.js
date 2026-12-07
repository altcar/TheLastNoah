/**
 * The Last Noah — WAN Relay Server
 *
 * Runs on shalev.eu.org (or any Node.js host).
 *
 * Protocol:
 *  - TV box polls GET /poll?token=XXXX every 5s
 *  - Phone pushes POST /push with token, action, value
 *  - Relay stores pending command for that token
 *  - Box picks it up on next poll
 *
 * Also supports WebSocket for real-time remote control.
 *
 * Start: node server.js
 * Port: 8080 (or PORT env var)
 */

const express = require('express');
const WebSocket = require('ws');
const http = require('http');

const app = express();
const PORT = process.env.PORT || 8080;
const server = http.createServer(app);

// ── In-memory command store ──────────────────────────────────────────────
// Map: token → { action, value, timestamp }
// TTL: 60 seconds (command expires if not polled in time)
const commands = new Map();
const CLEANUP_INTERVAL_MS = 30000;
const COMMAND_TTL_MS = 60000;

// WebSocket clients subscribed to each token
const wsClients = new Map(); // token → Set<ws>

// ── Cleanup expired commands ───────────────────────────────────────────────
setInterval(() => {
    const now = Date.now();
    let cleaned = 0;
    for (const [token, cmd] of commands.entries()) {
        if (now - cmd.timestamp > COMMAND_TTL_MS) {
            commands.delete(token);
            cleaned++;
        }
    }
    if (cleaned > 0) console.log(`[relay] cleaned ${cleaned} expired commands`);
}, CLEANUP_INTERVAL_MS);

// ── Middleware ────────────────────────────────────────────────────────────
app.use(express.urlencoded({ extended: true }));
app.use(express.json());

// CORS — allow requests from any origin (it's a relay)
app.use((req, res, next) => {
    res.header('Access-Control-Allow-Origin', '*');
    res.header('Access-Control-Allow-Methods', 'GET, POST, OPTIONS');
    res.header('Access-Control-Allow-Headers', 'Content-Type');
    if (req.method === 'OPTIONS') return res.sendStatus(200);
    next();
});

// ── Routes ────────────────────────────────────────────────────────────────

// ── HTTP fetch proxy for legacy Android (API 10-13 has no TLS 1.2) ──────
// The TV box cannot do HTTPS to iptv.org / GitHub. It calls this endpoint
// over plain HTTP; Node.js fetches the HTTPS URL and streams it back.
app.get('/fetch', async (req, res) => {
    const target = (req.query.url || '').trim();
    if (!target || !/^https?:\/\//i.test(target)) {
        return res.status(400).type('text/plain').send('invalid url');
    }
    try {
        const upstream = await fetch(target, {
            redirect: 'follow',
            headers: { 'User-Agent': 'TheLastNoah/1.0 proxy' },
            signal: AbortSignal.timeout(30000)
        });
        if (!upstream.ok) {
            return res.status(502).type('text/plain').send('upstream HTTP ' + upstream.status);
        }
        console.log(`[relay] fetch ${target.slice(0, 100)} -> ${upstream.status}`);
        res.type('text/plain; charset=utf-8');
        // Stream the body straight through
        const reader = upstream.body.getReader();
        for (;;) {
            const { done, value } = await reader.read();
            if (done) break;
            res.write(Buffer.from(value));
        }
        res.end();
    } catch (e) {
        console.error('[relay] fetch error:', e.message);
        res.status(502).type('text/plain').send('fetch failed: ' + e.message);
    }
});

// Status check
app.get('/status', (req, res) => {
    res.json({
        status: 'ok',
        uptime: process.uptime(),
        activeTokens: commands.size,
        version: '1.0.0'
    });
});

// GET /poll?token=XXXX — TV box long-polls for pending commands
// Returns: "action:value\n" or empty 204
app.get('/poll', (req, res) => {
    const token = (req.query.token || '').trim();
    if (!token || token.length < 4) {
        return res.status(400).json({ error: 'token required' });
    }

    const cmd = commands.get(token);
    if (cmd) {
        // Command found — clear it and return
        commands.delete(token);
        const response = cmd.action + ':' + (cmd.value || '') + '\n';
        console.log(`[relay] poll ${token} → ${cmd.action}`);
        return res.type('text/plain').send(response);
    }

    // No command — return 204 No Content
    res.sendStatus(204);
});

// POST /push — Phone pushes a command
// Body: token, action, value
app.post('/push', (req, res) => {
    const { token, action, value } = req.body;
    if (!token || !action) {
        return res.status(400).json({ error: 'token and action required' });
    }

    // Store command
    commands.set(token, {
        action: String(action),
        value: value ? String(value) : '',
        timestamp: Date.now()
    });

    console.log(`[relay] push ${token} → ${action}:${value || ''}`);

    // Also broadcast to WebSocket clients if connected
    broadcastWs(token, { action, value });

    res.json({ ok: true, queued: true });
});

// GET /ws — WebSocket upgrade (optional real-time mode)
app.get('/ws', (req, res) => {
    res.send('WebSocket endpoint. Connect via ws://host/ws?token=XXXX');
});

const wss = new WebSocket.Server({ server });

wss.on('connection', (ws, req) => {
    const url = new URL(req.url, `http://${req.headers.host}`);
    const token = (url.searchParams.get('token') || '').trim();

    if (!token || token.length < 4) {
        ws.close(4001, 'token required');
        return;
    }

    console.log(`[ws] client connected: token=${token}`);

    // Subscribe to token
    if (!wsClients.has(token)) wsClients.set(token, new Set());
    wsClients.get(token).add(ws);

    ws.on('message', (data) => {
        try {
            const msg = JSON.parse(data.toString());
            if (msg.action && msg.value !== undefined) {
                commands.set(token, {
                    action: String(msg.action),
                    value: String(msg.value || ''),
                    timestamp: Date.now()
                });
                console.log(`[ws] relay ${token}:${msg.action}=${msg.value}`);
            }
        } catch (e) {
            console.log('[ws] invalid message:', data.toString().substring(0, 80));
        }
    });

    ws.on('close', () => {
        const clients = wsClients.get(token);
        if (clients) {
            clients.delete(ws);
            if (clients.size === 0) wsClients.delete(token);
        }
        console.log(`[ws] client disconnected: token=${token}`);
    });

    // Send welcome
    ws.send(JSON.stringify({ type: 'connected', token }));
});

function broadcastWs(token, data) {
    const clients = wsClients.get(token);
    if (!clients) return;
    const msg = JSON.stringify({ ...data, ts: Date.now() });
    for (const ws of clients) {
        try { ws.send(msg); } catch (e) { /* client disconnected */ }
    }
}

// ── Root ─────────────────────────────────────────────────────────────────
app.get('/', (req, res) => {
    res.send(`The Last Noah Relay Server v1.0.0<br>
<br>
Endpoints:<br>
GET  /poll?token=XXXX  — TV box polls for commands<br>
POST /push             — Phone pushes command (token, action, value)<br>
GET  /status           — Server status<br>
WS   /ws?token=XXXX    — WebSocket real-time mode<br>
<br>
Tokens are 4-digit numeric codes displayed on the TV box.`);
});

// ── Start ────────────────────────────────────────────────────────────────
server.listen(PORT, () => {
    console.log(`The Last Noah Relay running on port ${PORT}`);
    console.log(`Token TTL: ${COMMAND_TTL_MS / 1000}s`);
});
