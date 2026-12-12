'use strict';
/* The Architect: renderer. No remote code, no inline handlers (CSP: script-src 'self'). */
(() => {
  const A = window.architect;
  const $ = (s, r = document) => r.querySelector(s);
  const app = $('#app');
  const esc = (s) => String(s == null ? '' : s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

  const SPIRITS = ['🐉', '🐺', '🦉', '🐯', '🐻', '🦊'];
  const TABS = [
    { id: 'sanctum', sp: '🐉', name: 'Sanctum', sub: 'The state of the gate and of the Hunter' },
    { id: 'apps', sp: '🐺', name: 'Sealed Apps', sub: 'Choose which apps the gate keeps shut' },
    { id: 'sites', sp: '🦉', name: 'Sealed Sites', sub: 'Choose which websites the gate keeps shut' },
    { id: 'decree', sp: '🐯', name: 'Decree', sub: 'The daily budget and the lock on the phone' },
    { id: 'occasions', sp: '🦅', name: 'Occasions', sub: 'Special days the quests must bend around' },
    { id: 'hunter', sp: '🐻', name: 'The Hunter', sub: 'Level, spirits and today\'s quests' },
    { id: 'link', sp: '🦊', name: 'Link', sub: 'The bond between this machine and the phone' },
  ];
  const PRESETS = ['instagram.com', 'facebook.com', 'x.com', 'twitter.com', 'tiktok.com', 'reddit.com', 'youtube.com', 'snapchat.com', 'discord.com', 'twitch.tv', 'pinterest.com', 'netflix.com'];

  const S = {
    view: 'boot', tab: 'sanctum', st: null, offline: null, host: '', port: 8765, pcName: '',
    draft: null, base: null, q: '', showAll: false, busy: false, pairErr: '',
  };

  // ---------- backdrop ----------
  function stars() {
    const c = $('#stars'); const g = c.getContext('2d'); let w, h, pts = [];
    const fit = () => {
      w = c.width = innerWidth; h = c.height = innerHeight;
      pts = Array.from({ length: Math.round(w * h / 9000) }, () => ({ x: Math.random() * w, y: Math.random() * h, r: Math.random() * 1.3 + .2, p: Math.random() * 6.28, s: Math.random() * .02 + .005, v: Math.random() * .08 + .01 }));
    };
    fit(); addEventListener('resize', fit);
    (function tick() {
      g.clearRect(0, 0, w, h);
      for (const s of pts) {
        s.p += s.s; s.y -= s.v; if (s.y < -2) { s.y = h + 2; s.x = Math.random() * w; }
        g.globalAlpha = .25 + .6 * Math.abs(Math.sin(s.p));
        g.fillStyle = s.r > 1.1 ? '#fff0b8' : '#cfc6a6';
        g.beginPath(); g.arc(s.x, s.y, s.r, 0, 6.283); g.fill();
      }
      requestAnimationFrame(tick);
    })();
  }

  function sigil(cls) {
    const pol = (n, r, rot) => Array.from({ length: n }, (_, i) => { const a = (rot + i * 360 / n) * Math.PI / 180; return (100 + r * Math.cos(a)).toFixed(1) + ',' + (100 + r * Math.sin(a)).toFixed(1); }).join(' ');
    const ticks = Array.from({ length: 48 }, (_, i) => { const a = i * 7.5 * Math.PI / 180; const l = i % 4 ? 3 : 7; return `<line x1="${100 + 94 * Math.cos(a)}" y1="${100 + 94 * Math.sin(a)}" x2="${100 + (94 - l) * Math.cos(a)}" y2="${100 + (94 - l) * Math.sin(a)}"/>`; }).join('');
    return `<svg class="sigil ${cls}" viewBox="0 0 200 200" width="${cls === 'big' ? 190 : 38}" height="${cls === 'big' ? 190 : 38}">
      <g class="s-ring"><circle cx="100" cy="100" r="96"/><circle class="dash" cx="100" cy="100" r="88"/>${ticks}</g>
      <polygon class="s-tri" points="${pol(3, 78, -90)}"/><polygon class="s-tri b" points="${pol(3, 78, 90)}"/>
      <circle class="s-in" cx="100" cy="100" r="40"/>
      <path class="s-eye" d="M62 100 Q100 66 138 100 Q100 134 62 100Z"/><circle class="s-eye" cx="100" cy="100" r="11"/><circle class="s-core" cx="100" cy="100" r="4.5"/></svg>`;
  }
  function astrolabe() {
    const rings = [480, 400, 300, 210].map((r, i) => `<circle cx="500" cy="500" r="${r}" fill="none" stroke="#e8c46c" stroke-width="${i ? 1 : 2}" ${i === 2 ? 'stroke-dasharray="3 9"' : ''}/>`).join('');
    const spokes = Array.from({ length: 12 }, (_, i) => { const a = i * 30 * Math.PI / 180; return `<line x1="${500 + 210 * Math.cos(a)}" y1="${500 + 210 * Math.sin(a)}" x2="${500 + 480 * Math.cos(a)}" y2="${500 + 480 * Math.sin(a)}" stroke="#e8c46c" stroke-width="1"/>`; }).join('');
    $('#astrolabe').innerHTML = `<svg viewBox="0 0 1000 1000" width="1000" height="1000">${rings}${spokes}</svg>`;
  }

  // ---------- helpers ----------
  function toast(msg, kind = '') {
    const t = document.createElement('div'); t.className = 'toast ' + kind; t.textContent = msg;
    $('#toasts').appendChild(t); setTimeout(() => t.remove(), 4200);
  }
  function modal(html, wire) {
    const m = $('#modal'); m.innerHTML = `<div class="panel dialog">${html}</div>`;
    const close = () => { m.innerHTML = ''; };
    m.onclick = (e) => { if (e.target === m) close(); };
    wire && wire(m, close);
  }
  function confirmBox(title, text, yes, onYes, danger) {
    modal(`<h3 class="h">${esc(title)}</h3><p>${esc(text)}</p><div class="btns"><button class="btn ghost" data-x>Cancel</button><button class="btn ${danger ? 'danger' : ''}" data-y>${esc(yes)}</button></div>`, (m, close) => {
      $('[data-x]', m).onclick = close; $('[data-y]', m).onclick = () => { close(); onYes(); };
    });
  }
  const call = async (fn, ...a) => { const r = await fn(...a); if (!r.ok) { const e = new Error(r.error); e.code = r.code; throw e; } return r.data; };
  const mm = (m) => { const h = Math.floor(m / 60) % 24, mi = m % 60, ap = h >= 12 ? 'PM' : 'AM'; return `${h % 12 || 12}:${String(mi).padStart(2, '0')} ${ap}`; };
  const cfgOf = (st) => ({ apps: [...st.config.apps], sites: [...st.config.sites], budgetMin: st.config.budgetMin, tamperLock: !!st.config.tamperLock, occasions: (st.occasions || []).map((o) => ({ ...o })) });
  const occKey = (a) => JSON.stringify([...(a.occasions || [])].sort((x, y) => x.id.localeCompare(y.id)));
  const same = (a, b) => JSON.stringify([[...a.apps].sort(), [...a.sites].sort(), a.budgetMin, a.tamperLock]) === JSON.stringify([[...b.apps].sort(), [...b.sites].sort(), b.budgetMin, b.tamperLock]) && occKey(a) === occKey(b);
  const dirty = () => S.draft && S.base && !same(S.draft, S.base);
  function normSite(v) {
    let s = String(v || '').trim().toLowerCase();
    s = s.replace(/^[a-z]+:\/\//, '').replace(/^www\./, '').split(/[/?#]/)[0].replace(/:\d+$/, '');
    return /^([a-z0-9-]+\.)+[a-z]{2,}$/.test(s) ? s : null;
  }
  function ago(ts) { const s = Math.max(0, Math.round((Date.now() - ts) / 1000)); return s < 5 ? 'just now' : s < 60 ? s + 's ago' : Math.round(s / 60) + ' min ago'; }

  // ---------- boot ----------
  async function boot() {
    const r = await A.getState();
    const g = r.data;
    S.host = g.host; S.port = g.port; S.pcName = g.pcName;
    if (!g.hasPassword) return go('setpw');
    if (!g.unlocked) return go('login');
    return afterLogin(g);
  }
  function go(v) { S.view = v; render(); }
  async function afterLogin(g) {
    if (!g.linked) return go('bind');
    S.animate = true; go('main');
    refresh(true);
  }

  // ---------- screens: seal & login & bind ----------
  function altar(inner, narrow) {
    return `<div class="gate-screen"><div class="altar">
      <div class="orbit">${SPIRITS.map((e, i) => `<span class="orb" style="--i:${i}">${e}</span>`).join('')}</div>
      ${sigil('big')}<h1 class="title">THE ARCHITECT</h1>${inner}</div></div>`;
  }
  function viewSetPw() {
    app.innerHTML = altar(`<p class="tag">Forge the seal. Only this seal opens the gate controls.</p>
      <form id="f"><input class="in" type="password" id="p1" placeholder="Choose a seal (6+ characters)" autofocus>
      <input class="in" type="password" id="p2" placeholder="Repeat the seal"><button class="btn">Forge the seal</button><div class="err" id="e"></div></form>
      <p class="note">Keep it away from your phone and from yourself on a weak day. Choose something you will not type on impulse.</p>`);
    $('#f').onsubmit = async (ev) => {
      ev.preventDefault();
      if ($('#p1').value !== $('#p2').value) return ($('#e').textContent = 'The two seals differ.');
      const r = await A.setPassword($('#p1').value);
      if (!r.ok) return ($('#e').textContent = r.error);
      boot();
    };
  }
  function viewLogin() {
    app.innerHTML = altar(`<p class="tag">The gate answers only to its Architect.</p>
      <form id="f"><input class="in" type="password" id="p" placeholder="The seal" autofocus><button class="btn">Enter</button><div class="err" id="e"></div></form>`);
    $('#f').onsubmit = async (ev) => {
      ev.preventDefault();
      const b = $('#f .btn'); b.disabled = true;
      const r = await A.login($('#p').value);
      b.disabled = false;
      if (!r.ok) { $('#e').textContent = r.error; $('#p').select(); return; }
      boot();
    };
  }
  function viewBind() {
    app.innerHTML = altar(`<p class="tag">Bind this machine to the Hunter's phone.</p>
      <form id="f" class="wide"><div class="row2"><input class="in" id="h" placeholder="Phone address, e.g. 192.168.1.23" value="${esc(S.host)}" autofocus><input class="in" id="po" value="${esc(S.port)}"></div>
      <input class="in" id="c" placeholder="6-digit code shown on the phone" inputmode="numeric" maxlength="8"><button class="btn">Bind</button><div class="err" id="e">${esc(S.pairErr)}</div></form>
      <p class="note">On the phone open the Hunter System, tap the setup card, go to step 5 (Link desktop). It shows the address and a code that lasts 5 minutes. Both devices must be on the same Wi-Fi. The code is never sent over the network; it only proves you saw it.</p>`);
    $('#f').onsubmit = async (ev) => {
      ev.preventDefault();
      const b = $('#f .btn'); b.disabled = true; b.textContent = 'Binding…'; $('#e').textContent = '';
      try {
        const st = await call(A.pair, $('#h').value, $('#po').value, $('#c').value);
        S.pairErr = ''; toast('The bond is sealed. The phone obeys.', 'good');
        S.st = st; S.offline = null; resetDraft(); S.host = $('#h').value;
        S.animate = true; go('main'); poll();
      } catch (e) {
        b.disabled = false; b.textContent = 'Bind'; $('#e').textContent = e.message;
      }
    };
  }

  // ---------- data ----------
  function resetDraft() { S.base = cfgOf(S.st); S.draft = cfgOf(S.st); }
  let timer = null;
  function poll() { clearInterval(timer); timer = setInterval(() => { if (S.view === 'main') refresh(false); }, 5000); }
  async function refresh(first) {
    try {
      const st = await call(A.status);
      S.st = st; S.offline = null; S.stale = false;
      if (!S.draft || !dirty()) resetDraft();
      S.lastOk = Date.now();
    } catch (e) {
      S.offline = e.message;
      S.stale = /not paired/i.test(e.message);
    }
    const a = document.activeElement;
    const typing = a && /INPUT|TEXTAREA/.test(a.tagName) && a.closest('#content');
    if (S.view === 'main' && (first || !typing)) { S.animate = !!first; renderMain(); }
    if (first) poll();
  }

  // ---------- main shell ----------
  function viewMain() {
    const t = TABS.find((x) => x.id === S.tab);
    const gOpen = S.st && S.st.gate.open;
    const guardian = S.st ? (S.st.spirits.filter((s) => s.awake).sort((a, b) => b.level - a.level)[0]) : null;
    app.innerHTML = `<div class="shell">
      <aside class="rail">
        <div class="brand">${sigil('small')}<div><b>ARCHITECT</b><span>Gate controller</span></div></div>
        ${TABS.map((x) => `<button class="nav ${x.id === S.tab ? 'on' : ''}" data-tab="${x.id}"><span class="sp">${x.sp}</span>${x.name}${x.id === 'sanctum' && dirty() ? '<i class="dot"></i>' : ''}</button>`).join('')}
        <div class="grow"></div>
        <div class="pill ${S.offline ? '' : 'on'}"><i></i>${S.stale ? 'Bond forgotten by phone' : S.offline ? 'Phone unreachable' : 'Phone linked · ' + esc(S.host)}</div>
        <button class="btn ghost sm" id="lock">Lock sanctum</button>
      </aside>
      <section class="main">
        <header class="top"><div class="ttl"><h1>${t.name}</h1><p>${t.sub}</p></div>
          ${guardian ? `<div class="guardian"><span class="e">${guardian.emoji}</span><div><b>${esc(guardian.name)}</b>guards the gate · ${gOpen ? 'open' : 'sealed'}</div></div>` : ''}
        </header>
        ${S.offline && !S.stale ? `<div class="offline"><b>UNREACHABLE</b><span>${esc(S.offline)}. The phone must be awake, on the same Wi-Fi, with the Hunter System running. Your draft is kept.</span><button class="btn sm ghost" id="retry">Retry</button></div>` : ''}
        <div class="content" id="content"></div>
        <div class="decree-bar" id="dbar"></div>
      </section></div>`;
    document.querySelectorAll('.nav').forEach((b) => (b.onclick = () => { S.tab = b.dataset.tab; S.q = ''; S.animate = true; viewMain(); renderMain(); }));
    $('#lock').onclick = async () => { await A.lock(); clearInterval(timer); S.st = null; S.draft = null; go('login'); };
    const r = $('#retry'); if (r) r.onclick = () => refresh(false);
  }
  function renderMain() {
    if (S.view !== 'main') return;
    document.body.classList.toggle('still', !S.animate); S.animate = false;
    if (!$('.shell')) viewMain();
    else {
      // keep the rail and header in sync without rebuilding the page scroll
      const keep = $('#content').scrollTop;
      viewMain();
      var restore = keep;
    }
    const c = $('#content');
    if (S.stale) {
      c.innerHTML = `<div class="panel bad rise"><h3 class="h" style="color:var(--bad)">The phone has forgotten this bond</h3>
        <p>The phone is reachable but says it is <b>not paired</b>. This happens when the Hunter System was reinstalled or its data was cleared. The old bond on this machine is useless now.</p>
        <p class="small dim">On the phone open the setup card, step 5 (Link desktop) to show a fresh code. Then press the button and bind again.</p>
        <button class="btn" id="fg">Forget this phone and bind again</button></div>`;
      $('#fg').onclick = async () => { await A.forget(); clearInterval(timer); S.st = null; S.draft = null; S.stale = false; S.offline = null; go('bind'); };
      bar(); return;
    }
    if (!S.st) { c.innerHTML = `<div class="empty">${S.offline ? 'Waiting for the phone…' : 'Summoning the gate…'}</div>`; bar(); return; }
    ({ sanctum, apps, sites, decree, occasions, hunter, link }[S.tab])(c);
    if (typeof restore === 'number') c.scrollTop = restore;
    bar();
  }

  function bar() {
    const b = $('#dbar'); if (!b) return;
    b.classList.toggle('show', !!dirty());
    if (!dirty()) return;
    const n = diffCount();
    b.innerHTML = `<div class="msg">UNPROCLAIMED CHANGES<small>${n} change${n === 1 ? '' : 's'} waiting. The phone does not know yet.</small></div>
      <button class="btn ghost" id="rev">Revert</button><button class="btn" id="proc">Proclaim to phone</button>`;
    $('#rev').onclick = () => { S.draft = JSON.parse(JSON.stringify(S.base)); renderMain(); };
    $('#proc').onclick = proclaim;
  }
  function diffCount() {
    const d = S.draft, b = S.base; let n = 0;
    n += d.apps.filter((x) => !b.apps.includes(x)).length + b.apps.filter((x) => !d.apps.includes(x)).length;
    n += d.sites.filter((x) => !b.sites.includes(x)).length + b.sites.filter((x) => !d.sites.includes(x)).length;
    if (d.budgetMin !== b.budgetMin) n++;
    if (d.tamperLock !== b.tamperLock) n++;
    const bo = new Map((b.occasions || []).map((o) => [o.id, JSON.stringify(o)]));
    const dd = new Map((d.occasions || []).map((o) => [o.id, JSON.stringify(o)]));
    for (const [k, v] of dd) if (bo.get(k) !== v) n++;
    for (const k of bo.keys()) if (!dd.has(k)) n++;
    return n;
  }
  async function proclaim() {
    const btn = $('#proc'); btn.disabled = true; btn.textContent = 'Proclaiming…';
    try {
      await call(A.apply, S.draft);
      const st = await call(A.status);
      S.st = st; resetDraft(); S.offline = null;
      toast('The decree is carved. The phone obeys.', 'good');
    } catch (e) { toast(e.message, 'bad'); }
    renderMain();
  }

  // ---------- Sanctum (gate details) ----------
  function portal(open) {
    const e = open ? '🔓' : '🔒';
    return `<div class="portal ${open ? '' : 'sealed'}"><svg class="portal-svg" viewBox="0 0 260 260">
      <defs><radialGradient id="pg"><stop offset="0" stop-color="var(--gate)" stop-opacity=".35"/><stop offset="1" stop-color="var(--gate)" stop-opacity="0"/></radialGradient></defs>
      <circle class="glow" cx="130" cy="130" r="125" style="fill:url(#pg)"/>
      <g class="p1"><circle cx="130" cy="130" r="118" stroke-dasharray="40 14 4 14"/></g>
      <g class="p2"><circle cx="130" cy="130" r="98" stroke-dasharray="2 8"/></g>
      <g class="p3"><circle cx="130" cy="130" r="78" stroke-dasharray="120 90"/></g>
      <circle class="core" cx="130" cy="130" r="56"/>
      <text x="130" y="147">${e}</text></svg></div>`;
  }
  function sanctum(c) {
    const st = S.st, g = st.gate, d = st.defenses, cfg = st.config;
    const pct = cfg.budgetMin ? Math.min(100, g.usedMin / (g.budgetMin || 1) * 100) : 100;
    const em = st.emergencyUnlockAt ? st.emergencyUnlockAt : 0;
    c.innerHTML = `
    <div class="grid2">
      <div class="panel portal-wrap rise" style="--d:0">
        ${portal(g.open)}
        <div class="big-h gate-title ${g.open ? '' : 'sealed'}" style="color:var(--${g.open ? 'good' : 'bad'})">${esc(g.title)}</div>
        <p class="dim small" style="max-width:420px;margin:0 auto 16px">${esc(g.reason)}</p>
        <div class="meter ${pct > 85 ? 'red' : ''}"><i style="width:${pct}%"></i></div>
        <p class="small dim" style="margin:8px 0 0">${g.usedMin} of ${g.budgetMin} min used today · ${g.leftMin} left${g.bonusMin > 0 ? ` · +${g.bonusMin} earned` : ''}</p>
      </div>
      <div class="stack">
        <div class="panel rise" style="--d:1"><h3 class="h">Defenses on the phone</h3>
          <div class="cols3">
            ${medal('🐺', 'Guard', d.guard, 'blocks apps')}${medal('🦉', 'Web Shield', d.shield, 'blocks sites')}${medal('🐻', 'Uninstall shield', d.admin, 'resists removal')}
          </div>
          ${(!d.guard || !d.shield || !d.admin) ? '<p class="small" style="color:var(--bad);margin:14px 0 0">A defense is down. The Hunter must open the phone\'s setup card and raise it again; this controller cannot grant Android permissions.</p>' : '<p class="small dim" style="margin:14px 0 0">All three defenses stand.</p>'}
        </div>
        <div class="panel rise" style="--d:2"><h3 class="h">The gate at a glance</h3>
          <div class="kv"><span>Sealed apps</span><b>${cfg.apps.length}</b></div>
          <div class="kv"><span>Sealed sites</span><b>${cfg.sites.length}</b></div>
          <div class="kv"><span>Daily budget</span><b>${cfg.budgetMin} min</b></div>
          <div class="kv"><span>Phone settings lock</span><b>${cfg.tamperLock ? '<span class="chip good">Sealed</span>' : '<span class="chip bad">Open</span>'}</b></div>
          <div class="kv"><span>Decree version</span><b>#${cfg.version}</b></div>
          <div class="kv"><span>Last heard</span><b>${S.lastOk ? ago(S.lastOk) : 'never'}</b></div>
        </div>
      </div>
    </div>
    ${em ? `<div class="panel bad rise"><h3 class="h">Emergency unlock requested on the phone</h3><p>The Hunter asked to break the bond from the phone. Unless you cancel, the seal will fall on <b>${new Date(em).toLocaleString()}</b>.</p><button class="btn danger" id="cancelEm">Cancel the emergency unlock</button></div>` : ''}
    <div class="panel rise" style="--d:3"><h3 class="h">Today's gate windows</h3>
      <p class="small dim" style="margin:-4px 0 12px">Social apps open only in the free windows and only while the budget lasts.</p>
      ${st.today.map((q) => `<div class="quest ${q.status === 'ACTIVE' || q.status === 'active' ? 'active' : ''} ${q.free ? '' : 'locked'}"><span class="t">${mm(q.startMin)} – ${mm(q.endMin)}</span><span class="n">${esc(q.title)}</span>${q.free ? '<span class="chip good">gate may open</span>' : '<span class="chip dim">sealed</span>'}</div>`).join('') || '<div class="empty">No quests today.</div>'}
    </div>`;
    const ce = $('#cancelEm'); if (ce) ce.onclick = async () => { try { S.st = await call(A.cancelEmergency); toast('The emergency unlock is cancelled.', 'good'); } catch (e) { toast(e.message, 'bad'); } renderMain(); };
  }
  function medal(e, n, on, s) { return `<div class="medal ${on ? 'on' : 'off'}"><span class="e">${e}</span><b>${n}</b><small>${on ? 'standing' : 'DOWN'} · ${s}</small></div>`; }

  // ---------- Apps ----------
  function apps(c) {
    const draft = S.draft, st = S.st;
    const catalog = st.catalog || [];
    const byPkg = new Map(catalog.map((a) => [a.pkg, a]));
    const q = S.q.toLowerCase();
    let list = catalog.filter((a) => (S.showAll || a.known || draft.apps.includes(a.pkg)) && (!q || a.name.toLowerCase().includes(q) || a.pkg.includes(q)));
    for (const p of draft.apps) if (!byPkg.has(p) && (!q || p.includes(q))) list.push({ pkg: p, name: p, installed: false, known: false });
    list.sort((a, b) => (draft.apps.includes(b.pkg) - draft.apps.includes(a.pkg)) || a.name.localeCompare(b.name));
    c.innerHTML = `<div class="toolbar"><input class="in" id="q" placeholder="Search the phone's apps…" value="${esc(S.q)}">
      <button class="chip ${S.showAll ? 'on' : ''}" id="all">${S.showAll ? 'Showing every app' : 'Showing known distractions'}</button>
      <span class="chip">${draft.apps.length} sealed</span></div>
      <div class="list rise">${list.map((a) => { const on = draft.apps.includes(a.pkg); return `<label class="row ${on ? 'sealed' : ''}"><span class="nm"><b>${esc(a.name)}</b><small>${esc(a.pkg)}${a.installed ? '' : ' · not installed'}</small></span><span class="sw"><input type="checkbox" data-p="${esc(a.pkg)}" ${on ? 'checked' : ''}><i></i></span></label>`; }).join('') || '<div class="empty">Nothing matches.</div>'}</div>
      <div class="panel" style="margin-top:22px"><h3 class="h">Seal by package name</h3><p class="small dim" style="margin-top:-4px">For an app that is not on the phone yet, or one the list hides.</p>
      <div class="add"><input class="in" id="pk" placeholder="com.example.app"><button class="btn" id="addp">Seal</button></div></div>`;
    const qi = $('#q'); qi.oninput = () => { S.q = qi.value; const pos = qi.selectionStart; renderMain(); const n = $('#q'); n.focus(); n.setSelectionRange(pos, pos); };
    $('#all').onclick = () => { S.showAll = !S.showAll; renderMain(); };
    c.querySelectorAll('input[data-p]').forEach((i) => (i.onchange = () => {
      const p = i.dataset.p; draft.apps = i.checked ? [...new Set([...draft.apps, p])] : draft.apps.filter((x) => x !== p); renderMain();
    }));
    $('#addp').onclick = () => {
      const v = $('#pk').value.trim();
      if (!/^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z0-9_]+)+$/.test(v)) return toast('That is not a package name.', 'bad');
      if (!draft.apps.includes(v)) draft.apps.push(v); renderMain();
    };
  }

  // ---------- Sites ----------
  function sites(c) {
    const draft = S.draft;
    const q = S.q.toLowerCase();
    const list = draft.sites.filter((s) => !q || s.includes(q)).sort();
    const quick = PRESETS.filter((p) => !draft.sites.includes(p));
    c.innerHTML = `<div class="panel rise"><h3 class="h">Seal a website</h3>
      <div class="add"><input class="in" id="s" placeholder="instagram.com  (a full link is fine too)"><button class="btn" id="adds">Seal</button></div>
      ${quick.length ? `<p class="small dim" style="margin:16px 0 8px">Common distractions, one click:</p><div style="display:flex;flex-wrap:wrap;gap:8px">${quick.map((p) => `<button class="chip" data-add="${p}">+ ${p}</button>`).join('')}</div>` : ''}</div>
      <div class="toolbar" style="margin-top:22px"><input class="in" id="q" placeholder="Filter sealed sites…" value="${esc(S.q)}"><span class="chip">${draft.sites.length} sealed</span></div>
      <div class="list rise">${list.map((s) => `<div class="row sealed"><span class="nm"><b>${esc(s)}</b><small>and every subdomain of it</small></span><button class="x" data-rm="${esc(s)}" title="Lift the seal">✕</button></div>`).join('') || '<div class="empty">No sites are sealed.</div>'}</div>`;
    const add = (v) => {
      const n = normSite(v); if (!n) return toast('That is not a website address.', 'bad');
      if (!draft.sites.includes(n)) draft.sites.push(n); $('#s') && ($('#s').value = ''); renderMain();
    };
    $('#adds').onclick = () => add($('#s').value);
    $('#s').onkeydown = (e) => { if (e.key === 'Enter') add($('#s').value); };
    c.querySelectorAll('[data-add]').forEach((b) => (b.onclick = () => add(b.dataset.add)));
    c.querySelectorAll('[data-rm]').forEach((b) => (b.onclick = () => { draft.sites = draft.sites.filter((x) => x !== b.dataset.rm); renderMain(); }));
    const qi = $('#q'); qi.oninput = () => { S.q = qi.value; const pos = qi.selectionStart; renderMain(); const n = $('#q'); n.focus(); n.setSelectionRange(pos, pos); };
  }

  // ---------- Decree ----------
  function decree(c) {
    const d = S.draft, st = S.st;
    c.innerHTML = `<div class="panel rise"><h3 class="h">Daily gate budget</h3>
      <div class="budget"><button class="round" id="m">−</button><div class="num">${d.budgetMin}<small>MINUTES A DAY</small></div><button class="round" id="p">+</button></div>
      <input type="range" id="r" min="0" max="240" step="5" value="${d.budgetMin}">
      <p class="small dim" style="margin:12px 0 0">Zero seals the gate completely. Minutes can also be earned on the phone through perfect days; those add on top of this number.</p></div>
    <div class="panel rise" style="margin-top:22px;--d:1"><h3 class="h">Lock the phone's settings</h3>
      <div class="lockrow"><span class="e">🐯</span><div style="flex:1"><b>Tamper lock</b><p class="small dim" style="margin:4px 0 0">While sealed, the phone refuses to open the Hunter System's accessibility, VPN and device-admin settings, so the defenses cannot be switched off from the phone. Linking the phone turns this on automatically.</p></div>
      <span class="sw"><input type="checkbox" id="t" ${d.tamperLock ? 'checked' : ''}><i></i></span></div>
      ${d.tamperLock ? '' : '<p class="small" style="color:var(--bad);margin:14px 0 0">With the lock open the Hunter can disable the Guard from phone settings. Close it again after you finish.</p>'}</div>`;
    const set = (v) => { d.budgetMin = Math.max(0, Math.min(240, v)); renderMain(); };
    $('#m').onclick = () => set(d.budgetMin - 5); $('#p').onclick = () => set(d.budgetMin + 5);
    $('#r').oninput = (e) => { d.budgetMin = +e.target.value; $('.num').firstChild.nodeValue = d.budgetMin; bar(); };
    $('#r').onchange = () => renderMain();
    $('#t').onchange = (e) => { d.tamperLock = e.target.checked; renderMain(); };
  }

  // ---------- Occasions ----------
  const toMin = (hhmm) => { const m = /^(\d{1,2}):(\d{2})$/.exec(hhmm || ''); return m ? (+m[1]) * 60 + (+m[2]) : null; };
  const pad2 = (n) => String(n).padStart(2, '0');
  const fromMin = (m) => `${pad2(Math.floor(m / 60) % 24)}:${pad2(m % 60)}`;
  const todayStr = () => { const d = new Date(); return `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}`; };
  function occasions(c) {
    const d = S.draft, t = todayStr();
    const list = [...(d.occasions || [])].sort((a, b) => (a.date + fromMin(a.startMin)).localeCompare(b.date + fromMin(b.startMin)));
    const upcoming = list.filter((o) => o.date >= t), past = list.filter((o) => o.date < t);
    const plans = (S.st && S.st.plans) || {};
    const known = new Set(((S.base && S.base.occasions) || []).map((o) => o.id));
    const card = (o, dim) => {
      const p = plans[o.date];
      const preview = !dim && p && known.has(o.id) ? `<div class="plan"><div class="small dim" style="margin-bottom:6px">How that day looks now</div>${p.blocks.filter((b) => !(b.locked && !b.occasion && /sleep/i.test(b.title))).map((b) => `<div class="pl ${b.occasion ? 'oc' : b.locked ? 'lk' : ''}"><span>${mm(b.startMin)} – ${mm(b.endMin)}</span><b>${esc(b.title)}</b></div>`).join('')}
        ${p.dropped.length ? `<p class="small" style="color:var(--bad);margin:8px 0 0">Skipped, no room left (no penalty): ${p.dropped.map(esc).join(', ')}</p>` : ''}</div>`
        : (!dim && !known.has(o.id) ? '<p class="small dim" style="margin:10px 0 0">Press Proclaim to see how the phone rearranges this day.</p>' : '');
      return `<div class="panel occ ${dim ? 'past' : ''}"><div style="display:flex;gap:14px;align-items:flex-start"><span class="e" style="font-size:30px">🦅</span>
        <div style="flex:1;min-width:0"><b style="font-family:var(--display);letter-spacing:.1em;color:var(--gold-hi)">${esc(o.title)}</b>
        <div class="small dim">${esc(o.date)} · ${mm(o.startMin)} – ${mm(o.endMin)}</div>${o.detail ? `<p class="small" style="margin:6px 0 0">${esc(o.detail)}</p>` : ''}</div>
        <button class="btn danger sm" data-cancel="${esc(o.id)}">${dim ? 'Remove' : 'Cancel'}</button></div>${preview}</div>`;
    };
    c.innerHTML = `<div class="panel rise"><h3 class="h">Declare a special occasion</h3>
      <p class="small dim" style="margin-top:-4px">The phone moves that day's quests into the remaining free time. If it cannot fit them all it shrinks them, and as a last resort skips the least important without penalty. Cancel the occasion and the day returns to normal.</p>
      <div class="formgrid" style="max-width:none">
        <input class="in" id="ot" maxlength="60" placeholder="Name, e.g. Sister's wedding">
        <input class="in" id="od" maxlength="300" placeholder="Details (optional)">
        <div style="display:grid;grid-template-columns:1.2fr 1fr 1fr auto;gap:10px;align-items:end">
          <label class="small dim">Date<input class="in" type="date" id="odate" min="${t}" value="${t}"></label>
          <label class="small dim">From<input class="in" type="time" id="os" value="12:00"></label>
          <label class="small dim">Until<input class="in" type="time" id="oe" value="15:00"></label>
          <button class="btn" id="oadd">Add</button></div></div></div>
      <div class="h" style="margin:26px 0 12px">Upcoming (${upcoming.length})</div>
      <div class="stack">${upcoming.map((o) => card(o, false)).join('') || '<div class="empty">No special occasions are declared.</div>'}</div>
      ${past.length ? `<div class="h" style="margin:26px 0 12px">Past</div><div class="stack">${past.map((o) => card(o, true)).join('')}</div>` : ''}`;
    $('#oadd').onclick = () => {
      const title = $('#ot').value.trim(), date = $('#odate').value, s = toMin($('#os').value), e = toMin($('#oe').value);
      if (!title) return toast('Give the occasion a name.', 'bad');
      if (!date || date < t) return toast('Pick today or a later date.', 'bad');
      if (s == null || e == null || e - s < 5) return toast('The end must be at least 5 minutes after the start.', 'bad');
      if (d.occasions.some((o) => o.date === date && o.startMin < e && o.endMin > s)) return toast('That overlaps another occasion on the same day.', 'bad');
      d.occasions.push({ id: 'o' + Date.now().toString(36) + Math.random().toString(36).slice(2, 6), title, detail: $('#od').value.trim(), date, startMin: s, endMin: e });
      renderMain();
    };
    c.querySelectorAll('[data-cancel]').forEach((b) => (b.onclick = () => {
      const o = d.occasions.find((x) => x.id === b.dataset.cancel); if (!o) return;
      confirmBox('Cancel this occasion?', `"${o.title}" on ${o.date}. After you proclaim, that day's quests return to their normal times.`, 'Cancel it', () => { d.occasions = d.occasions.filter((x) => x.id !== o.id); renderMain(); }, true);
    }));
  }

  // ---------- Hunter ----------
  function reportPanel(r) {
    if (!r) return '';
    const days = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];
    const cls = (p) => (p < 0 ? 'na' : p >= 80 ? 'g' : p >= 50 ? 'y' : 'r');
    const t = (sec) => `${Math.floor(sec / 60)}:${String(sec % 60).padStart(2, '0')}`;
    return `<div class="panel rise" style="margin-bottom:22px"><h3 class="h">Progress report · last ${r.days} days</h3>
      <div class="cols3" style="margin-bottom:16px">
        <div class="medal on"><b style="font-size:26px">${r.percent}%</b><small>completion</small></div>
        <div class="medal"><b style="font-size:26px">${r.done} / ${r.missed}</b><small>cleared / missed</small></div>
        <div class="medal"><b style="font-size:26px">${r.timed ? r.avgTimePercent + '%' : '—'}</b><small>of planned time (${r.timed} timed)</small></div></div>
      <div class="weekbars" style="height:90px">${r.byWeekday.map((p, i) => `<div class="wb"><i class="${cls(p)}" style="height:${p < 0 ? 4 : Math.max(4, p)}%"></i><span>${days[i]}</span></div>`).join('')}</div>
      ${r.categories.length ? `<div style="margin-top:18px">${r.categories.map((c) => `<div class="kv"><span>${esc(c.name)}${c.avgSeconds ? ` <small class="dim">· avg ${t(c.avgSeconds)} of ${c.avgPlannedMin} min</small>` : ''}</span><b>${c.percent}% <small class="dim">(${c.done}/${c.done + c.missed})</small></b></div>`).join('')}</div>` : ''}
      <div style="margin-top:16px">${r.insights.map((x) => `<p class="small" style="margin:6px 0">• ${esc(x)}</p>`).join('')}</div></div>`;
  }

  function weekPanel(w) {
    if (!w) return '';
    const col = { S: 'good', A: 'good', B: '', C: '', D: 'bad', F: 'bad' }[w.grade] || '';
    const names = ['M', 'T', 'W', 'T', 'F', 'S', 'S'];
    return `<div class="panel rise" style="margin-bottom:22px"><h3 class="h">Weekly review</h3>
      <div class="lockrow"><span class="big-h" style="margin:0;min-width:70px;text-align:center;color:var(--${col === 'bad' ? 'bad' : col === 'good' ? 'good' : 'gold-hi'})">${esc(w.grade)}</span>
      <div style="flex:1"><b>${esc(w.verdict)}</b><p class="small dim" style="margin:4px 0 0">${w.done} of ${w.total} quests cleared · ${w.average}% average</p></div></div>
      <div class="weekbars">${w.days.map((d, i) => `<div class="wb"><i class="${!d.counted ? 'na' : d.percent >= 80 ? 'g' : d.percent >= 50 ? 'y' : 'r'}" style="height:${d.counted ? Math.max(4, d.percent) : 4}%"></i><span>${names[i]}</span></div>`).join('')}</div></div>`;
  }

  function hunter(c) {
    const st = S.st, p = st.player, CIRC = 2 * Math.PI * 80;
    const frac = p.xpNext ? Math.min(1, p.xp / p.xpNext) : 1;
    c.innerHTML = `<div class="grid2">
      <div class="panel center rise"><div class="ring"><svg viewBox="0 0 190 190"><circle class="bg" cx="95" cy="95" r="80"/><circle class="fg" cx="95" cy="95" r="80" stroke-dasharray="${CIRC}" stroke-dashoffset="${CIRC * (1 - frac)}"/></svg>
        <div class="mid"><small>LEVEL</small><b>${p.level}</b></div></div>
        <div class="big-h" style="margin-top:14px;color:var(--gold-hi)">${esc(p.rank)}-RANK</div><p class="dim small">${p.xp} / ${p.xpNext} XP to next level</p></div>
      <div class="panel rise" style="--d:1"><h3 class="h">Record</h3>
        <div class="kv"><span>Total XP</span><b>${p.totalXp}</b></div><div class="kv"><span>Gold</span><b>${p.gold}</b></div>
        <div class="kv"><span>Streak</span><b>${p.streak} days</b></div><div class="kv"><span>Best streak</span><b>${p.bestStreak} days</b></div>
        <div class="kv"><span>Penalties pending</span><b>${p.penalties ? `<span class="chip bad">${p.penalties}</span>` : '<span class="chip good">none</span>'}</b></div></div></div>
    ${weekPanel(st.week)}
    ${reportPanel(st.report)}
    <div class="panel rise"><h3 class="h">Spirit companions</h3><div class="cols6">${st.spirits.map((s) => `<div class="panel spirit ${s.awake ? '' : 'asleep'}"><span class="emo">${s.emoji}</span><b>${esc(s.name)}</b><span class="ti">${esc(s.title)}</span>${s.awake ? `<span class="chip">Bond ${s.level}</span><p class="small dim" style="margin:8px 0 0">+${s.buff}% XP buff</p>` : `<span class="chip dim">Sleeps until level ${s.unlockLevel}</span>`}</div>`).join('')}</div></div>
    <div class="panel rise" style="margin-top:22px"><h3 class="h">Today's quests</h3>${st.today.map((q) => `<div class="quest ${q.status === 'ACTIVE' || q.status === 'active' ? 'active' : ''}"><span class="t">${mm(q.startMin)} – ${mm(q.endMin)}</span><span class="n">${esc(q.title)}</span><span class="chip ${/done|complete/i.test(q.status) ? 'good' : /fail|miss/i.test(q.status) ? 'bad' : 'dim'}">${esc(String(q.status).toLowerCase())}</span></div>`).join('') || '<div class="empty">No quests today.</div>'}</div>`;
  }

  // ---------- Link ----------
  function link(c) {
    const st = S.st;
    c.innerHTML = `<div class="grid2"><div class="panel rise"><h3 class="h">The bond</h3>
        <div class="kv"><span>Phone address</span><b>${esc(S.host)}:${esc(S.port)}</b></div>
        <div class="kv"><span>This machine</span><b>${esc(S.pcName)}</b></div>
        <div class="kv"><span>App version</span><b>${esc(st.version)}</b></div>
        <div class="kv"><span>Status</span><b>${S.offline ? '<span class="chip bad">unreachable</span>' : '<span class="chip good">connected</span>'}</b></div>
        <p class="small dim" style="margin-top:14px">If the phone's address changed (new Wi-Fi, new router lease), enter the new one. The phone must answer with the same bond, so this cannot be used to reach a different phone.</p>
        <div class="add" style="margin-top:12px"><input class="in" id="h" value="${esc(S.host)}"><input class="in" id="po" value="${esc(S.port)}" style="width:96px"><button class="btn ghost" id="sa">Update</button></div></div>
      <div class="stack"><div class="panel rise" style="--d:1"><h3 class="h">The Architect's seal</h3>
        <div class="formgrid"><input class="in" type="password" id="o" placeholder="Current seal"><input class="in" type="password" id="n" placeholder="New seal (6+ characters)"><button class="btn ghost" id="cp">Change seal</button></div></div>
      <div class="panel bad rise" style="--d:2"><h3 class="h" style="color:var(--bad)">Break the bond</h3>
        <p class="small dim" style="margin-top:-4px">Releases the phone: the settings lock turns off and this machine forgets it. Do this only when you truly mean to.</p>
        <button class="btn danger" id="up">Unlink the phone</button></div></div></div>`;
    $('#sa').onclick = async () => {
      try { S.st = await call(A.setAddress, $('#h').value, $('#po').value); S.host = $('#h').value.trim(); S.port = +$('#po').value || 8765; S.offline = null; toast('Address updated.', 'good'); } catch (e) { toast(e.message, 'bad'); }
      renderMain();
    };
    $('#cp').onclick = async () => {
      try { await call(A.changePassword, $('#o').value, $('#n').value); toast('The seal is changed.', 'good'); $('#o').value = $('#n').value = ''; } catch (e) { toast(e.message, 'bad'); }
    };
    $('#up').onclick = () => confirmBox('Break the bond?', 'The phone will be released and the controls on this machine will be gone until you pair again. The pairing window on the phone is only open once, so you may need the emergency unlock to bind again.', 'Unlink', async () => {
      try { await call(A.unpair); clearInterval(timer); S.st = null; S.draft = null; toast('The bond is broken.'); go('bind'); } catch (e) { toast(e.message, 'bad'); }
    }, true);
  }

  // ---------- router ----------
  function render() {
    ({ setpw: viewSetPw, login: viewLogin, bind: viewBind, main: () => { viewMain(); renderMain(); }, boot: () => {} }[S.view])();
  }
  A.onLocked(() => { clearInterval(timer); S.st = null; S.draft = null; go('login'); toast('Locked after a quiet while.'); });
  // keep the idle timer honest while the user is working
  ['pointerdown', 'keydown'].forEach((ev) => addEventListener(ev, () => { if (S.view === 'main') A.touch(); }, { passive: true }));

  stars(); astrolabe(); boot();
})();
