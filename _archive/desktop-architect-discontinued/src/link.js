'use strict';
/*
 * Desktop side of the phone link. No Electron imports here, so it can be tested with plain Node.
 *
 * Protocol (must match app/src/main/java/com/hunter/system/link/LinkCore.kt):
 *   pair:   POST /pair  { cn, proof = HMAC(code, "pair|"+cn), name }
 *           phone -> { sn, ok = HMAC(code, "ok|"+cn+"|"+sn) }
 *           secret = HMAC(code, "secret|"+cn+"|"+sn)     (the code is never sent)
 *   signed: headers X-Hunter-Ts, X-Hunter-Nonce, X-Hunter-Sig
 *           sig = HMAC(secret, METHOD \n PATH \n TS \n NONCE \n SHA256hex(body))
 */
const http = require('http');
const crypto = require('crypto');

const DEFAULT_PORT = 8765;

class LinkError extends Error {
  constructor(message, status) {
    super(message);
    this.name = 'LinkError';
    this.status = status || 0;
  }
}

function hmacHex(key, text) {
  return crypto.createHmac('sha256', key).update(text, 'utf8').digest('hex');
}

function sha256Hex(buf) {
  return crypto.createHash('sha256').update(buf).digest('hex');
}

function safeEqual(a, b) {
  const x = Buffer.from(String(a), 'utf8');
  const y = Buffer.from(String(b), 'utf8');
  return x.length === y.length && crypto.timingSafeEqual(x, y);
}

function rawRequest({ host, port, method, path, headers, body, timeout }) {
  return new Promise((resolve, reject) => {
    const data = body ? Buffer.from(body, 'utf8') : Buffer.alloc(0);
    const req = http.request(
      {
        host,
        port: port || DEFAULT_PORT,
        method,
        path,
        agent: false,
        timeout: timeout || 6000,
        headers: Object.assign({}, headers || {}, {
          'Content-Length': data.length,
          'Content-Type': 'application/json',
        }),
      },
      (res) => {
        const chunks = [];
        res.on('data', (c) => chunks.push(c));
        res.on('end', () => {
          const text = Buffer.concat(chunks).toString('utf8');
          let json = null;
          try {
            json = JSON.parse(text);
          } catch (e) {
            json = null;
          }
          resolve({ status: res.statusCode, json, text });
        });
      }
    );
    req.on('timeout', () => req.destroy(new Error('The phone did not answer. Check the IP and that both are on the same Wi-Fi.')));
    req.on('error', (e) => reject(new LinkError(e.message || 'Connection failed', 0)));
    req.end(data);
  });
}

function fail(r) {
  const msg = (r.json && r.json.error) || ('HTTP ' + r.status);
  return new LinkError(msg, r.status);
}

/** Is there a Hunter System phone at this address? */
async function ping(conn) {
  const r = await rawRequest({ host: conn.host, port: conn.port, method: 'GET', path: '/ping' });
  if (r.status !== 200 || !r.json || r.json.app !== 'hunter-system') {
    throw new LinkError('That address is not a Hunter System phone.', r.status);
  }
  return r.json;
}

/** Pairs with the phone using the 6 digit code. Returns the 32-byte secret (Buffer). */
async function pair(conn, code, pcName) {
  const codeBuf = Buffer.from(String(code), 'utf8');
  const cn = crypto.randomBytes(16).toString('base64');
  const proof = hmacHex(codeBuf, 'pair|' + cn);
  const r = await rawRequest({
    host: conn.host,
    port: conn.port,
    method: 'POST',
    path: '/pair',
    body: JSON.stringify({ cn, proof, name: pcName }),
  });
  if (r.status !== 200 || !r.json) throw fail(r);
  const { sn, ok } = r.json;
  if (typeof sn !== 'string' || typeof ok !== 'string' || !safeEqual(hmacHex(codeBuf, 'ok|' + cn + '|' + sn), ok)) {
    throw new LinkError('The device did not prove it knows the code. Not a genuine phone.', 0);
  }
  return crypto.createHmac('sha256', codeBuf).update('secret|' + cn + '|' + sn, 'utf8').digest();
}

/** Builds the three signing headers. ts and nonce can be overridden for tests. */
function signHeaders(secret, method, path, body, opts) {
  const o = opts || {};
  const ts = o.ts !== undefined ? String(o.ts) : String(Date.now());
  const nonce = o.nonce || crypto.randomBytes(16).toString('hex');
  const canonical = [method, path, ts, nonce, sha256Hex(Buffer.from(body || '', 'utf8'))].join('\n');
  return {
    'X-Hunter-Ts': ts,
    'X-Hunter-Nonce': nonce,
    'X-Hunter-Sig': hmacHex(secret, canonical),
  };
}

async function signed(conn, secret, method, path, bodyObj) {
  const body = bodyObj === undefined ? '' : JSON.stringify(bodyObj);
  const r = await rawRequest({
    host: conn.host,
    port: conn.port,
    method,
    path,
    body,
    headers: signHeaders(secret, method, path, body),
  });
  if (r.status !== 200 || !r.json) throw fail(r);
  return r.json;
}

const status = (conn, secret) => signed(conn, secret, 'GET', '/status');
const applyConfig = (conn, secret, cfg) => signed(conn, secret, 'POST', '/config', cfg);
const unpair = (conn, secret) => signed(conn, secret, 'POST', '/unpair', {});
const cancelEmergency = (conn, secret) => signed(conn, secret, 'POST', '/emergency/cancel', {});

module.exports = {
  DEFAULT_PORT,
  LinkError,
  ping,
  pair,
  status,
  applyConfig,
  unpair,
  cancelEmergency,
  // exported for tests
  rawRequest,
  signHeaders,
  hmacHex,
};
