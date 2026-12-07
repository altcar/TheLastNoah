/**
 * The Last Noah — Cloudflare Worker relay
 * Routes (work at / and /noah/relay): status, poll, push, fetch proxy, web UI
 */
const CORS = {
  'Access-Control-Allow-Origin': '*',
  'Access-Control-Allow-Methods': 'GET, POST, OPTIONS',
  'Access-Control-Allow-Headers': 'Content-Type',
};

const UI = `<!DOCTYPE html>
<html lang="en"><head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,user-scalable=no">
<title>The Last Noah - Remote</title>
<style>
*{box-sizing:border-box;margin:0;padding:0}
body{background:#0a0a0a;color:#fff;font-family:system-ui,-apple-system,sans-serif;padding:14px;max-width:520px;margin:auto}
h1{font-size:18px;color:#ff6b00;margin-bottom:3px}
.sub{color:#777;font-size:11px;margin-bottom:14px}
.card{background:#171717;border:1px solid #2a2a2a;border-radius:14px;padding:14px;margin-bottom:12px}
.card h2{font-size:12px;color:#ff6b00;text-transform:uppercase;letter-spacing:.12em;margin-bottom:10px}
input,textarea,button{font-family:inherit;font-size:15px;border-radius:10px}
input,textarea{width:100%;background:#0f0f0f;color:#fff;border:1px solid #333;padding:11px;margin-bottom:9px}
textarea{min-height:74px;resize:vertical}
button{background:#232323;color:#fff;border:1px solid #333;padding:11px;cursor:pointer;transition:.12s}
button:active,button:hover{background:#ff6b00;border-color:#ff6b00;color:#000}
.grid{display:grid;grid-template-columns:repeat(3,1fr);gap:7px}
.grid.two{grid-template-columns:repeat(2,1fr)}
.grid.four{grid-template-columns:repeat(4,1fr)}
.wide{grid-column:span 3}
#status{font-size:12px;color:#44ff44;min-height:18px;text-align:center}
</style></head><body>
<h1>THE LAST NOAH</h1>
<div class="sub">Cloud relay remote - pairing-code controlled</div>
<div class="card"><h2>Pairing</h2>
<input id="token" inputmode="numeric" maxlength="4" placeholder="4-digit code from TV box" autocomplete="off">
<button class="wide" onclick="pair()">PAIR / TEST</button></div>
<div class="card"><h2>Navigate</h2><div class="grid">
<button></button><button onclick="k('UP')">UP</button><button></button>
<button onclick="k('LEFT')">LEFT</button><button onclick="k('ENTER')">OK</button><button onclick="k('RIGHT')">RIGHT</button>
<button></button><button onclick="k('DOWN')">DOWN</button><button onclick="k('BACK')">BACK</button></div></div>
<div class="card"><h2>Playback</h2><div class="grid four">
<button onclick="k('REW')">REW</button><button onclick="k('PLAY_PAUSE')">PLAY</button>
<button onclick="k('FF')">FF</button><button onclick="k('STOP')">STOP</button>
<button onclick="k('PREV')">PREV</button><button onclick="k('NEXT')">NEXT</button>
<button onclick="k('VOL_DOWN')">VOL-</button><button onclick="k('VOL_UP')">VOL+</button></div></div>
<div class="card"><h2>Modes</h2><div class="grid">
<button onclick="go('youtube')">YouTube</button><button onclick="go('iptv')">IPTV</button>
<button class="wide" onclick="go('mirror')">Screen Mirror</button></div></div>
<div class="card"><h2>Clipboard / Stream URL</h2>
<textarea id="text" placeholder="Paste a .m3u playlist or .m3u8 stream URL..."></textarea>
<div class="grid two"><button onclick="paste()">SEND URL</button><button onclick="loadIptv()">LOAD IPTV</button></div></div>
<div id="status">Ready</div>
<script>
const B = location.pathname.replace(/\\/noah\\/relay.*$/,'') + '/';
const t = () => document.getElementById('token').value.trim();
const say = (s,bad) => { const e=document.getElementById('status'); e.textContent=s; e.className=bad?'bad':'ok'; };
async function post(action, value) {
  if(!t()){say('Enter the 4-digit pairing code',true);return;}
  try {
    const r=await fetch(B+'push',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},
      body:'token='+encodeURIComponent(t())+'&action='+encodeURIComponent(action)+'&value='+encodeURIComponent(value||'')});
    say(r.ok?('Sent '+action):('Failed '+r.status),!r.ok);
  } catch(e){say('Network error: '+e.message,true);}
}
const k=a=>post('key',a);
const go=m=>post('mode',m);
const paste=()=>post('clipboard',document.getElementById('text').value.trim());
const loadIptv=()=>post('goto',document.getElementById('text').value.trim());
async function pair(){const r=await fetch(B+'status');say(r.ok?'Relay online':'Relay error',!r.ok);}
</script></body></html>`;

export default {
  async fetch(request, env, ctx) {
    const url = new URL(request.url);
    let path = url.pathname.replace(/^\/noah\/relay/, '') || '/';
    if (path === '') path = '/';
    if (request.method === 'OPTIONS') return new Response(null, { headers: CORS });
    const json = (o, s=200) => new Response(JSON.stringify(o), {status:s, headers:{...CORS,'Content-Type':'application/json'}});
    const text = (v, s=200, t='text/plain; charset=utf-8') => new Response(v, {status:s, headers:{...CORS,'Content-Type':t}});
    try {
      if (path === '/status') return json({status:'ok',service:'the-last-noah-relay',version:'2.0.0'});
      if (path === '/' || path === '/index.html') return text(UI,200,'text/html; charset=utf-8');
      if (path === '/push' && request.method === 'POST') {
        const ct = request.headers.get('content-type') || '';
        let token, action, value;
        if (ct.includes('application/json')) { const b=await request.json(); token=b.token; action=b.action; value=b.value; }
        else { const f=await request.formData(); token=f.get('token'); action=f.get('action'); value=f.get('value'); }
        token=String(token||'').trim(); action=String(action||'').trim();
        if (!/^\d{4}$/.test(token) || !action) return json({error:'token (4 digits) and action required'},400);
        const cmd = action+':'+String(value||'').replace(/[\r\n]+/g,' ')+'\n';
        await env.RELAY.put('cmd:'+token, cmd, {expirationTtl:60});
        return json({ok:true,queued:true});
      }
      if (path === '/poll') {
        const token=(url.searchParams.get('token')||'').trim();
        if (!/^\d{4}$/.test(token)) return json({error:'token required'},400);
        const key='cmd:'+token;
        const cmd=await env.RELAY.get(key);
        if (cmd) { await env.RELAY.delete(key); return text(cmd); }
        return new Response(null,{status:204,headers:CORS});
      }
      if (path === '/fetch') {
        const target=(url.searchParams.get('url')||'').trim();
        if (!/^https?:\/\//i.test(target)) return text('invalid url',400);
        const up=await fetch(target,{redirect:'follow',headers:{'User-Agent':'TheLastNoah/2.0'},signal:AbortSignal.timeout(45000)});
        if (!up.ok) return text('upstream HTTP '+up.status,502);
        return new Response(up.body,{headers:{...CORS,'Content-Type':up.headers.get('content-type')||'text/plain; charset=utf-8'}});
      }
      return text('404 Not Found',404);
    } catch(e) { return json({error:String(e&&e.message||e)},500); }
  },
};
