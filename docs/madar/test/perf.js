const http=require('http');const {spawn}=require('child_process');
const P=9466;
const get=p=>new Promise((res,rej)=>{http.get({host:'127.0.0.1',port:P,path:p},r=>{let d='';r.on('data',c=>d+=c);r.on('end',()=>{try{res(JSON.parse(d))}catch(e){rej(e)}})}).on('error',rej)});
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
(async()=>{
const ch=spawn('google-chrome',['--headless=new',`--remote-debugging-port=${P}`,'--user-data-dir=/tmp/perfprof','--no-first-run','--disable-dev-shm-usage','--window-size=360,640','about:blank'],{stdio:['ignore','pipe','pipe']});
let t=null;for(let i=0;i<40;i++){try{t=await get('/json/list');if(t&&t.length)break}catch(e){}await sleep(200)}
const page=t.find(x=>x.type==='page');
const ws=new WebSocket(page.webSocketDebuggerUrl);await new Promise(r=>ws.addEventListener('open',r));
let id=0;const pend=new Map();
ws.addEventListener('message',ev=>{const m=JSON.parse(ev.data);if(m.id&&pend.has(m.id)){const{res,rej}=pend.get(m.id);pend.delete(m.id);m.error?rej(new Error(JSON.stringify(m.error))):res(m.result)}});
const send=(m,p={})=>new Promise((res,rej)=>{const i=++id;pend.set(i,{res,rej});ws.send(JSON.stringify({id:i,method:m,params:p}))});
const ev=async e=>{const r=await send('Runtime.evaluate',{expression:e,returnByValue:true,awaitPromise:true});return r.result.value};
const click=async(x,y)=>{await send('Input.dispatchMouseEvent',{type:'mousePressed',x,y,button:'left',clickCount:1,buttons:1,pointerType:'touch'});await sleep(40);await send('Input.dispatchMouseEvent',{type:'mouseReleased',x,y,button:'left',clickCount:1,buttons:0,pointerType:'touch'})};
await send('Runtime.enable');await send('Page.enable');await send('Network.enable');
await send('Emulation.setDeviceMetricsOverride',{width:360,height:640,deviceScaleFactor:2,mobile:true});
await send('Emulation.setTouchEmulationEnabled',{enabled:true,maxTouchPoints:5});
await send('Page.navigate',{url:process.env.URL||'https://omegalampo7-ops.github.io/lampo-apps/madar/'});
await sleep(3000);
const sw = await ev("navigator.serviceWorker.getRegistration().then(r=>!!r)");
await ev("window.__start()");
async function fps(sec,rate){
  await send('Emulation.setCPUThrottlingRate',{rate});
  await ev("window.__diag.frames=0; window.__diag.cpuSum=0; window.__diag.cpuN=0; window.__t0=performance.now();");
  const end=Date.now()+sec*1000; let h=false,n=0;
  while(Date.now()<end){ n++; if(n%5===0){h=!h; await click(180,320);} await sleep(100);
    if(n%8===0){ const st=await ev("window.__state().state"); if(st!=="play"){ const b=await ev("(()=>{const e=document.getElementById('again').getBoundingClientRect();return{x:e.left+e.width/2,y:e.top+e.height/2};})()"); await click(b.x,b.y);} } }
  const d=await ev("({f:window.__diag.frames,ms:performance.now()-window.__t0,st:window.__state().state,cpu:window.__diag.cpuSum,cpuN:window.__diag.cpuN})");
  await send('Emulation.setCPUThrottlingRate',{rate:1});
  return {rate, fps:+(d.f/(d.ms/1000)).toFixed(1), frames:d.f, secs:+(d.ms/1000).toFixed(1), state:d.st, cpuMsPerFrame:+(d.cpu/d.cpuN).toFixed(2)};
}
const normal=await fps(8,1);
const throttled=await fps(8,4);
// ---- offline test ----
await send('Network.emulateNetworkConditions',{offline:true,latency:0,downloadThroughput:0,uploadThroughput:0});
await sleep(300);
let reloadOk=true, err=null;
try { await send('Page.reload',{ignoreCache:false}); } catch(e){ reloadOk=false; err=String(e.message).slice(0,120); }
await sleep(3000);
const off = await ev("({state: window.__state? window.__state().state : 'no-script', frames: window.__diag? window.__diag.frames : -1, title: document.title, canvas: !!document.getElementById('c')})");
await send('Network.emulateNetworkConditions',{offline:false,latency:0,downloadThroughput:-1,uploadThroughput:-1});
console.log(JSON.stringify({sw, normal, throttled, reloadOk, err, off},null,1));
ch.kill('SIGKILL');process.exit(0);
})();
