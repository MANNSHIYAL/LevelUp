'use strict';
const { app, BrowserWindow, ipcMain, safeStorage, shell } = require('electron');
const path = require('path');
const fs = require('fs');
const os = require('os');
const crypto = require('crypto');
const link = require('./src/link');

const IDLE_LOCK_MS = 10 * 60 * 1000;
let win = null;
let unlocked = false;
let lastTouch = Date.now();

// ---------- storage ----------
const dataFile = () => path.join(app.getPath('userData'), 'architect.json');

function load() {
  try {
    return JSON.parse(fs.readFileSync(dataFile(), 'utf8'));
  } catch (e) {
    return {};
  }
}

function save(d) {
  fs.mkdirSync(path.dirname(dataFile()), { recursive: true });
  fs.writeFileSync(dataFile(), JSON.stringify(d, null, 2), { mode: 0o600 });
}

function sealSecret(buf) {
  const b64 = buf.toString('base64');
  if (safeStorage.isEncryptionAvailable()) {
    return { enc: true, v: safeStorage.encryptString(b64).toString('base64') };
  }
  return { enc: false, v: b64 };
}

function openSecret(o) {
  const b64 = o.enc ? safeStorage.decryptString(Buffer.from(o.v, 'base64')) : o.v;
  return Buffer.from(b64, 'base64');
}

function hashPassword(pw, saltHex) {
  const salt = saltHex ? Buffer.from(saltHex, 'hex') : crypto.randomBytes(16);
  const hash = crypto.scryptSync(pw, salt, 64);
  return { salt: salt.toString('hex'), hash: hash.toString('hex') };
}

function checkPassword(pw, rec) {
  if (!rec) return false;
  const h = crypto.scryptSync(pw, Buffer.from(rec.salt, 'hex'), 64);
  const want = Buffer.from(rec.hash, 'hex');
  return h.length === want.length && crypto.timingSafeEqual(h, want);
}

// ---------- ipc helpers ----------
const ok = (data) => ({ ok: true, data });
const bad = (e) => ({ ok: false, error: (e && e.message) || String(e), code: (e && e.status) || 0 });

function handle(name, fn, { open = false } = {}) {
  ipcMain.handle('arch:' + name, async (_evt, arg) => {
    try {
      if (!open && !unlocked) return bad(new Error('The sanctum is locked.'));
      lastTouch = Date.now();
      return ok(await fn(arg || {}));
    } catch (e) {
      return bad(e);
    }
  });
}

function conn() {
  const d = load();
  if (!d.phone) throw new Error('No phone is linked yet.');
  return { conn: { host: d.phone.host, port: d.phone.port }, secret: openSecret(d.phone.secret), data: d };
}

function cleanHost(h) {
  const s = String(h || '').trim();
  if (!/^[A-Za-z0-9.\-]{3,100}$/.test(s)) throw new Error('Enter the phone address like 192.168.1.23');
  return s;
}

function cleanPort(p) {
  const n = parseInt(p || link.DEFAULT_PORT, 10);
  if (!(n > 0 && n < 65536)) throw new Error('Port must be 1 to 65535');
  return n;
}

// ---------- ipc ----------
handle('getState', () => {
  const d = load();
  return {
    hasPassword: !!d.pw,
    unlocked,
    linked: !!d.phone,
    host: d.phone ? d.phone.host : '',
    port: d.phone ? d.phone.port : link.DEFAULT_PORT,
    pcName: os.hostname(),
  };
}, { open: true });

ipcMain.handle('arch:setPassword', async (_e, pw) => {
  try {
    const d = load();
    if (d.pw) throw new Error('A seal already exists.');
    if (typeof pw !== 'string' || pw.length < 6) throw new Error('The seal needs at least 6 characters.');
    d.pw = hashPassword(pw);
    save(d);
    unlocked = true;
    lastTouch = Date.now();
    return ok(true);
  } catch (e) {
    return bad(e);
  }
});

ipcMain.handle('arch:login', async (_e, pw) => {
  try {
    const d = load();
    if (!d.pw) throw new Error('No seal has been set yet.');
    if (!checkPassword(String(pw || ''), d.pw)) {
      await new Promise((r) => setTimeout(r, 700)); // slow down guessing
      throw new Error('That is not the Architect\'s seal.');
    }
    unlocked = true;
    lastTouch = Date.now();
    return ok(true);
  } catch (e) {
    return bad(e);
  }
});

handle('lock', () => {
  unlocked = false;
  return true;
}, { open: true });

handle('touch', () => true);

ipcMain.handle('arch:changePassword', async (_e, { oldPw, newPw }) => {
  try {
    if (!unlocked) throw new Error('The sanctum is locked.');
    const d = load();
    if (!checkPassword(String(oldPw || ''), d.pw)) throw new Error('The current seal is wrong.');
    if (typeof newPw !== 'string' || newPw.length < 6) throw new Error('The new seal needs at least 6 characters.');
    d.pw = hashPassword(newPw);
    save(d);
    return ok(true);
  } catch (e) {
    return bad(e);
  }
});

handle('pair', async ({ host, port, code }) => {
  const h = cleanHost(host);
  const p = cleanPort(port);
  const c = String(code || '').replace(/\s+/g, '');
  if (!/^\d{6}$/.test(c)) throw new Error('The code is 6 digits.');
  const connection = { host: h, port: p };
  await link.ping(connection);
  const secret = await link.pair(connection, c, os.hostname());
  const d = load();
  d.phone = { host: h, port: p, secret: sealSecret(secret) };
  save(d);
  return await link.status(connection, secret);
});

handle('setAddress', async ({ host, port }) => {
  const { secret, data } = conn();
  const connection = { host: cleanHost(host), port: cleanPort(port) };
  const st = await link.status(connection, secret); // proves the new address is the same phone
  data.phone.host = connection.host;
  data.phone.port = connection.port;
  save(data);
  return st;
});

handle('status', async () => {
  const { conn: c, secret } = conn();
  return await link.status(c, secret);
});

handle('apply', async (cfg) => {
  const { conn: c, secret } = conn();
  const body = {
    apps: Array.isArray(cfg.apps) ? cfg.apps : [],
    sites: Array.isArray(cfg.sites) ? cfg.sites : [],
    budgetMin: cfg.budgetMin,
    tamperLock: !!cfg.tamperLock,
  };
  return await link.applyConfig(c, secret, body);
});

handle('cancelEmergency', async () => {
  const { conn: c, secret } = conn();
  await link.cancelEmergency(c, secret);
  return await link.status(c, secret);
});

handle('unpair', async () => {
  const { conn: c, secret, data } = conn();
  await link.unpair(c, secret);
  delete data.phone;
  save(data);
  return true;
});

// The phone says it is not paired (app reinstalled or data cleared): drop our side too.
handle('forget', async () => {
  const { data } = conn();
  delete data.phone;
  save(data);
  return true;
});

// ---------- window ----------
function createWindow() {
  win = new BrowserWindow({
    width: 1240,
    height: 820,
    minWidth: 1020,
    minHeight: 660,
    backgroundColor: '#06050c',
    title: 'The Architect',
    autoHideMenuBar: true,
    show: false,
    icon: path.join(__dirname, 'build', 'icon.png'),
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
      spellcheck: false,
    },
  });
  win.removeMenu();
  win.once('ready-to-show', () => win.show());
  win.webContents.setWindowOpenHandler(() => ({ action: 'deny' }));
  win.webContents.on('will-navigate', (e) => e.preventDefault());
  win.loadFile(path.join(__dirname, 'renderer', 'index.html'));
}

if (!app.requestSingleInstanceLock()) {
  app.quit();
} else {
  app.on('second-instance', () => {
    if (win) {
      if (win.isMinimized()) win.restore();
      win.focus();
    }
  });
  app.whenReady().then(() => {
    createWindow();
    setInterval(() => {
      if (unlocked && Date.now() - lastTouch > IDLE_LOCK_MS) {
        unlocked = false;
        if (win) win.webContents.send('arch:locked');
      }
    }, 15000);
  });
  app.on('window-all-closed', () => app.quit());
}
