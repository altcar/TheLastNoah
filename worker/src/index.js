/**
 * The Last Noah — Cloudflare Worker relay v2.1
 * Routes (work at / and /noah/relay):
 *   /status  /poll  /push  /fetch  /youtube  /iptv/lists  /health  /
 */
const CORS = {
  'Access-Control-Allow-Origin': '*',
  'Access-Control-Allow-Methods': 'GET, POST, OPTIONS',
  'Access-Control-Allow-Headers': 'Content-Type',
};

// Decentralized Piped instances for YouTube search (no Google API)
const PIPED = [
  'https://pipedapi.kavin.rocks',
  'https://pipedapi.adminforge.de',
  'https://pipedapi.reallyaweso.me',
  'https://pipedapi.leptons.xyz',
  'https://pipedapi.drgns.space',
];
// Working Invidious instances (verified 2026-12)
const INVIDIOUS = [
  'https://yt.chocolatemoo53.com',
  'https://inv.nadeko.net',
  'https://invidious.tiekoetter.com',
  'https://invidious.nerdvpn.de',
];

// iptv.org GitHub playlists (playlist groups)
const IPTV_LISTS = [
  ['All channels', 'https://iptv-org.github.io/iptv/index.m3u8'],
  ['All (m3u)', 'https://iptv-org.github.io/iptv/index.m3u'],
  ['Arabic', 'https://iptv-org.github.io/iptv/languages/ara.m3u'],
  ['Chinese', 'https://iptv-org.github.io/iptv/languages/zho.m3u'],
  ['English', 'https://iptv-org.github.io/iptv/languages/eng.m3u'],
  ['French', 'https://iptv-org.github.io/iptv/languages/fra.m3u'],
  ['German', 'https://iptv-org.github.io/iptv/languages/deu.m3u'],
  ['Hebrew', 'https://iptv-org.github.io/iptv/languages/heb.m3u'],
  ['Hindi', 'https://iptv-org.github.io/iptv/languages/hin.m3u'],
  ['Italian', 'https://iptv-org.github.io/iptv/languages/ita.m3u'],
  ['Japanese', 'https://iptv-org.github.io/iptv/languages/jpn.m3u'],
  ['Korean', 'https://iptv-org.github.io/iptv/languages/kor.m3u'],
  ['Portuguese', 'https://iptv-org.github.io/iptv/languages/por.m3u'],
  ['Russian', 'https://iptv-org.github.io/iptv/languages/rus.m3u'],
  ['Spanish', 'https://iptv-org.github.io/iptv/languages/spa.m3u'],
  ['Turkish', 'https://iptv-org.github.io/iptv/languages/tur.m3u'],
  ['News', 'https://iptv-org.github.io/iptv/categories/news.m3u'],
  ['Sports', 'https://iptv-org.github.io/iptv/categories/sports.m3u'],
  ['Movies', 'https://iptv-org.github.io/iptv/categories/movies.m3u'],
  ['Kids', 'https://iptv-org.github.io/iptv/categories/kids.m3u'],
  ['Music', 'https://iptv-org.github.io/iptv/categories/music.m3u'],
  ['Documentary', 'https://iptv-org.github.io/iptv/categories/documentary.m3u'],
];

const UI = `<!DOCTYPE html><html lang="en"><head>
<meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1,user-scalable=no">
<title>The Last Noah - Remote</title>
<style>
*{box-sizing:border-box;margin:0;padding:0}
body{background:#0a0a0a;color:#fff;font-family:system-ui,-apple-system,sans-serif;padding:12px;max-width:540px;margin:auto}
h1{font-size:17px;color:#ff6b00;margin-bottom:2px}.sub{color:#777;font-size:10px;margin-bottom:12px}
.card{background:#171717;border:1px solid #2a2a2a;border-radius:14px;padding:12px;margin-bottom:10px}
.card h2{font-size:11px;color:#ff6b00;text-transform:uppercase;letter-spacing:.12em;margin-bottom:9px}
input,textarea,button{font-family:inherit;font-size:15px;border-radius:10px}
input,textarea{width:100%;background:#0f0f0f;color:#fff;border:1px solid #333;padding:10px;margin-bottom:8px}
textarea{min-height:64px;resize:vertical}
button{background:#232323;color:#fff;border:1px solid #333;padding:10px;cursor:pointer;transition:.12s}
button:active,button:hover{background:#ff6b00;border-color:#ff6b00;color:#000}
.grid{display:grid;grid-template-columns:repeat(3,1fr);gap:6px}
.grid.two{grid-template-columns:repeat(2,1fr)}.grid.four{grid-template-columns:repeat(4,1fr)}
.wide{grid-column:span 3}
.row{display:flex;align-items:center;gap:8px;padding:8px;border-bottom:1px solid #222}
.row img{width:78px;height:44px;object-fit:cover;border-radius:6px;background:#111}
.row div{flex:1;min-width:0}.row b{font-size:12px;display:block;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.row small{color:#777;font-size:10px}.row button{padding:6px 10px;font-size:12px}
#status{font-size:11px;color:#44ff44;min-height:16px;text-align:center}
.ok{color:#44ff44}.bad{color:#ff5555}
</style></head><body>
<h1>THE LAST NOAH</h1><div class="sub">Cloud remote - pairing-code controlled</div>
<div class="card"><h2>Pairing</h2><input id="token" inputmode="numeric" maxlength="4" placeholder="4-digit code from TV box" autocomplete="off"><button class="wide" onclick="pair()">PAIR / TEST</button></div>
<div class="card"><h2>Navigate</h2><div class="grid">
<button></button><button onclick="k('UP')">UP</button><button></button>
<button onclick="k('LEFT')">LEFT</button><button onclick="k('ENTER')">OK</button><button onclick="k('RIGHT')">RIGHT</button>
<button onclick="k('MENU')">MENU</button><button onclick="k('DOWN')">DOWN</button><button onclick="k('BACK')">BACK</button></div></div>
<div class="card"><h2>Playback</h2><div class="grid four">
<button onclick="k('REW')">REW</button><button onclick="k('PLAY_PAUSE')">PLAY</button><button onclick="k('FF')">FF</button><button onclick="k('STOP')">STOP</button>
<button onclick="k('PREV')">PREV</button><button onclick="k('NEXT')">NEXT</button><button onclick="k('VOL_DOWN')">VOL-</button><button onclick="k('VOL_UP')">VOL+</button></div></div>
<div class="card"><h2>Modes</h2><div class="grid">
<button onclick="go('youtube')">YouTube</button><button onclick="go('iptv')">IPTV</button><button onclick="go('mirror')">Mirror</button></div></div>
<div class="card"><h2>YouTube search (select to play on TV)</h2>
<div class="row"><input id="q" placeholder="Search YouTube..." style="margin:0"><button onclick="ytSearch()" style="padding:10px 12px">GO</button></div>
<div id="ytresults" style="margin-top:8px"></div></div>
<div class="card"><h2>IPTV / URL / MP4</h2>
<textarea id="text" placeholder="Paste .m3u playlist, .m3u8 stream, or .mp4 video URL..."></textarea>
<div class="grid two"><button onclick="paste()">SEND URL</button><button onclick="loadIptv()">LOAD IPTV</button>
<button onclick="post('mode','mirror')">MIRROR MODE</button><button onclick="post('key','ENTER')">PLAY / OK</button></div></div>
<div id="status">Ready</div>
<script>
const B = location.pathname.replace(/\/noah\/relay.*$/,'') + '/';
const t = () => document.getElementById('token').value.trim();
const say = (s,bad) => { const e=document.getElementById('status'); e.textContent=s; e.className=bad?'bad':'ok'; };
async function post(action, value) {
  if(!t()){say('Enter the 4-digit pairing code',true);return;}
  try { const r=await fetch(B+'push',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},
      body:'token='+encodeURIComponent(t())+'&action='+encodeURIComponent(action)+'&value='+encodeURIComponent(value||'')});
    say(r.ok?('Sent '+action):('Failed '+r.status),!r.ok); }
  catch(e){say('Network error: '+e.message,true);}
}
const k=a=>post('key',a), go=m=>post('mode',m);
const paste=()=>post('clipboard',document.getElementById('text').value.trim());
const loadIptv=()=>post('goto',document.getElementById('text').value.trim());
async function pair(){const r=await fetch(B+'status');say(r.ok?'Relay online':'Relay error',!r.ok);}
async function ytSearch(){
  const q=document.getElementById('q').value.trim(); if(!q){say('Enter a search term',true);return;}
  say('Searching...');
  try{const r=await fetch(B+'youtube?q='+encodeURIComponent(q)); const d=await r.json();
    const box=document.getElementById('ytresults'); box.innerHTML='';
    (d.results||[]).slice(0,12).forEach(v=>{const row=document.createElement('div');row.className='row';
      row.innerHTML='<img src="'+(v.thumbnail||'')+'"><div><b>'+v.title+'</b><small>'+(v.channel||'')+' '+(v.duration||'')+'</small></div><button>PLAY</button>';
      row.querySelector('button').onclick=()=>post('youtubeplay',v.id);box.appendChild(row);});
    say('Found '+(d.results||[]).length+' videos'); }
  catch(e){say('Search failed: '+e.message,true);}
}
</script></body></html>`;

export default {
  async fetch(request, env, ctx) {
    const url = new URL(request.url);
    let path = url.pathname.replace(/^\/noah\/relay/, '') || '/';
    if (path === '') path = '/';
    if (request.method === 'OPTIONS') return new Response(null, { headers: CORS });
    const json = (o,s=200) => new Response(JSON.stringify(o), {status:s,headers:{...CORS,'Content-Type':'application/json'}});
    const text = (v,s=200,t='text/plain; charset=utf-8') => new Response(v,{status:s,headers:{...CORS,'Content-Type':t}});
    try {
      if (path === '/status') return json({status:'ok',service:'the-last-noah-relay',version:'2.1.0'});
      if (path === '/' || path === '/index.html') return text(UI,200,'text/html; charset=utf-8');

      // YouTube search via Piped (server-side HTTPS, no cleartext issue)
      if (path === '/youtube') {
        const q = (url.searchParams.get('q')||'').trim();
        if (!q) return json({error:'q required'},400);
        for (const base of INVIDIOUS) {
          try {
            const r = await fetch(base+'/api/v1/search?q='+encodeURIComponent(q)+'&type=video',
              {signal:AbortSignal.timeout(12000),headers:{'User-Agent':'TheLastNoah/2.1'}});
            if (!r.ok) continue;
            const data = await r.json();
            const results = (data||[]).filter(v=>v.type==='video'&&v.videoId).map(v=>({
              id:v.videoId, title:v.title||'', thumbnail:(v.videoThumbnails&&v.videoThumbnails[0]&&v.videoThumbnails[0].url)||'',
              duration:v.lengthSeconds?String(v.lengthSeconds)+'s':'', channel:v.author||''
            }));
            if (results.length) return json({results});
          } catch(e) { /* try next */ }
        }
        for (const base of PIPED) {
          try {
            const r = await fetch(base+'/search?q='+encodeURIComponent(q)+'&filter=videos',
              {signal:AbortSignal.timeout(12000),headers:{'User-Agent':'TheLastNoah/2.1'}});
            if (!r.ok) continue;
            const data = await r.json();
            const results = (data||[]).filter(v=>v.url||v.videoId).map(v=>({
              id:(v.url||v.videoId).replace(/^.*(?:watch\?v=|youtu\.be\/)/,'').split('&')[0],
              title:v.title||'', thumbnail:v.thumbnail||'', duration:v.duration||'', channel:v.uploaderName||''
            })).filter(v=>/^[A-Za-z0-9_-]{11}$/.test(v.id));
            if (results.length) return json({results});
          } catch(e) { /* try next */ }
        }
        return json({results:[]});
      }

      // iptv.org playlist catalog
      if (path === '/iptv/lists') return json({lists:IPTV_LISTS.map(([name,url])=>({name,url}))});

      // HEAD/GET health check of a stream URL (returns status + content-type)
      if (path === '/health') {
        const target = (url.searchParams.get('url')||'').trim();
        if (!/^https?:\/\//i.test(target)) return json({healthy:false,error:'invalid url'},400);
        try {
          const r = await fetch(target,{method:'GET',redirect:'follow',signal:AbortSignal.timeout(12000),
            headers:{'Range':'bytes=0-4096','User-Agent':'TheLastNoah/2.1'}});
          return json({healthy:r.ok,status:r.status,contentType:r.headers.get('content-type')||''});
        } catch(e) { return json({healthy:false,error:String(e.message||e)}); }
      }

      if (path === '/push' && request.method === 'POST') {
        const ct = request.headers.get('content-type')||'';
        let token,action,value;
        if (ct.includes('application/json')) { const b=await request.json(); token=b.token;action=b.action;value=b.value; }
        else { const f=await request.formData(); token=f.get('token');action=f.get('action');value=f.get('value'); }
        token=String(token||'').trim(); action=String(action||'').trim();
        if (!/^\\d{4}$/.test(token)||!action) return json({error:'token (4 digits) and action required'},400);
        await env.RELAY.put('cmd:'+token,action+':'+String(value||'').replace(/[\r\n]+/g,' ')+'\n',{expirationTtl:60});
        return json({ok:true,queued:true});
      }
      if (path === '/poll') {
        const token=(url.searchParams.get('token')||'').trim();
        if (!/^\\d{4}$/.test(token)) return json({error:'token required'},400);
        const key='cmd:'+token, cmd=await env.RELAY.get(key);
        if (cmd) { await env.RELAY.delete(key); return text(cmd); }
        return new Response(null,{status:204,headers:CORS});
      }
      if (path === '/fetch') {
        const target=(url.searchParams.get('url')||'').trim();
        if (!/^https?:\/\//i.test(target)) return text('invalid url',400);
        const up=await fetch(target,{redirect:'follow',headers:{'User-Agent':'TheLastNoah/2.1'},signal:AbortSignal.timeout(45000)});
        if (!up.ok) return text('upstream HTTP '+up.status,502);
        return new Response(up.body,{headers:{...CORS,'Content-Type':up.headers.get('content-type')||'text/plain; charset=utf-8'}});
      }
      return text('404 Not Found',404);
    } catch(e) { return json({error:String(e&&e.message||e)},500); }
  },
};
