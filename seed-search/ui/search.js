"use strict";
const $=id=>document.getElementById(id);
const en={brandSub:"RENEWED PIXEL DUNGEON",title:"Renewed Seed Search",subtitle:"Find your next dungeon before you enter.",loading:"Connecting Rust engine",conditions:"Search conditions",target:"Target item",artifact:"Artifact",category:"Category",item:"Choose item",watch:"Chronoflow Pocket Watch",earlyArtifacts:"Timekeeper’s Hourglass",source:"Loot source",main:"Main dungeon",mine:"Mine",vault:"Planned Vault loot",all:"All verified sources",region1:"Sewers",region2:"Prison",region3:"Caves",region4:"City",region5:"Halls",whole:"All floors",first:"First floor",last:"Last floor",level:"Minimum upgrade",uncursed:"Uncursed",start:"Numeric starting seed",count:"Candidates",search:"Start search",results:"Search results",ready:"Ready",speed:"Search speed",seedsSec:"seeds / second",scanned:"Scanned",hits:"Matches",empty:"Matching seeds will appear here.",next:"Scan next batch",profile:"R5 · Warrior · No challenges · No trinkets. Verified planned loot only; excludes combat and dynamic player-dependent drops. First 32 matching seeds displayed.",connected:"Offline Rust engine",unavailable:"Native engine unavailable",running:"Searching",stopped:"Stopped",done:"Complete",failed:"Failed",stop:"Stop search",stopping:"Stopping…",copy:"Copy",copied:"Seed copied",noMatches:"No matching seeds in this range.",invalid:"Check the floor range and seed limits.",nativeError:"Native search failed."};
const zh={search:"开始寻种",connected:"离线 Rust 引擎",unavailable:"未连接原生查种引擎",running:"寻种中",stopped:"已停止",done:"已完成",failed:"失败",stop:"停止寻种",stopping:"正在停止…",copy:"复制",copied:"已复制种子",noMatches:"这批种子中没有匹配结果。",invalid:"请检查楼层范围和种子上限。",nativeError:"Rust 引擎搜索失败。"};
const bridge=window.RenewedNative;
let config=null,language="zh",catalog=[],phase="idle",query=null,lastShown="",toastTimer;
if(bridge){try{config=JSON.parse(bridge.config());language=config.language;catalog=config.items}catch(_){}}
const t=key=>language==="zh"?(zh[key]||document.querySelector('[data-t="'+key+'"]')?.textContent||key):(en[key]||key);
document.documentElement.lang=language==="zh"?"zh-CN":"en";
if(language!=="zh")document.querySelectorAll("[data-t]").forEach(e=>{e.textContent=en[e.dataset.t]||e.textContent});
const fmt=n=>Number(n||0).toLocaleString(language==="zh"?"zh-CN":"en-US");
function option(select,value,label){const o=document.createElement("option");o.value=value;o.textContent=label;select.append(o);}
function activeItem(){return catalog.find(i=>i.category===Number($("category").value)&&i.slot===Number($("item").value))}
function updateCard(){
 const item=activeItem();if(!item)return;
 $("targetName").textContent=item.name;$("targetCategory").textContent=item.categoryName;
 const icon=$("itemIcon");icon.replaceChildren();
 if(item.key==="ChronoflowPocketWatch"){const img=document.createElement("img");img.src="assets/watch.png";img.alt="";icon.append(img);}
 else if(Number.isInteger(item.image)&&item.image>=0){
  const sprite=document.createElement("div");sprite.className="sprite";
  const n=item.image>=10000?item.image-10000:item.image;
  sprite.style.backgroundImage='url("'+(item.image>=10000?"custom/items_custom.png":"sprites/items.png")+'")';
  sprite.style.backgroundPosition=(-n%16*48)+"px "+(-Math.floor(n/16)*48)+"px";icon.append(sprite);
 }
}
function selectCategory(id,slot){
 $("category").value=String(id);$("item").replaceChildren();
 catalog.filter(i=>i.category===Number(id)).forEach(i=>option($("item"),i.slot,i.name));
 if(slot!==undefined)$("item").value=String(slot);
 updateCard();
}
const controls=[...$("form").querySelectorAll("input,select,button")].filter(e=>e.id!=="run");
function locked(value){controls.forEach(e=>e.disabled=value)}
function setFloor(a,b){$("first").value=a;$("last").value=b;highlightFloors();}
function highlightFloors(){
 document.querySelectorAll("[data-floor]").forEach(b=>b.classList.toggle("active",b.dataset.floor===$("first").value+","+$("last").value));
}
function error(msg){$("error").hidden=!msg;$("error").textContent=msg||""}
function showToast(value){clearTimeout(toastTimer);$("toast").textContent=value;$("toast").hidden=false;toastTimer=setTimeout(()=>$("toast").hidden=true,1500)}
function selectWatch(){
 const item=catalog.find(i=>i.key==="ChronoflowPocketWatch");
 if(item){selectCategory(item.category,item.slot);$("scope").value="0";$("level").value="0";$("uncursed").checked=true;setFloor(1,4);}
}
const codes=new Set();
function renderResults(seeds){
 const k=seeds.join(",");
 if(k===lastShown)return;lastShown=k;codes.clear();$("resultList").replaceChildren();
 for(const code of seeds){codes.add(code);const row=document.createElement("div");row.className="hit";const text=document.createElement("code");text.textContent=code;
  const button=document.createElement("button");button.type="button";button.textContent=t("copy");button.addEventListener("click",()=>{if(bridge&&codes.has(code)&&bridge.copy(code))showToast(t("copied"));});
  row.append(text,button);$("resultList").append(row);
 }
}
function update(){
 if(!bridge)return;
 let p;try{p=JSON.parse(bridge.state())}catch(_){return}
 if(p.phase==="idle")return;
 phase=p.phase;
 $("rate").textContent=fmt(Math.floor(p.scanned/Math.max(p.seconds,.001)));
 $("scanned").textContent=fmt(p.scanned);$("hits").textContent=fmt(p.matches);
 const pct=Math.min(100,p.total?100*p.scanned/p.total:0);$("meter").style.width=pct+"%";$("fraction").textContent=pct.toFixed(1)+"%";$("elapsed").textContent=p.seconds.toFixed(1)+"s";
 document.querySelector(".meter").setAttribute("aria-valuenow",String(Math.round(pct)));
 $("stateTag").textContent=t(phase);
 renderResults(p.seeds);
 const busy=phase==="running"||phase==="stopping";
 $("run").textContent=t(busy?(phase==="stopping"?"stopping":"stop"):"search");$("run").classList.toggle("stopping",busy);$("run").disabled=phase==="stopping";locked(busy);
 if(!busy){
  if(p.seeds.length===0&&!$("resultList").querySelector(".empty")){const e=document.createElement("p");e.className="empty";e.textContent=t("noMatches");$("resultList").append(e);}
  $("continue").hidden=!query||p.scanned===0||query.start+p.scanned>=config.totalSeeds||phase==="failed";
  if(phase==="failed")error(t("nativeError"));
 }
}
function formQuery(){
 const item=activeItem();if(!item)return null;
 const q={category:item.category,slot:item.slot,level:Number($("level").value),uncursed:$("uncursed").checked,first:Number($("first").value),last:Number($("last").value),start:Number($("start").value),count:Number($("count").value),scope:Number($("scope").value)};
 if(![q.level,q.first,q.last,q.start,q.count,q.scope].every(Number.isSafeInteger)||q.first<1||q.last>24||q.first>q.last||q.start<0||q.start>=config.totalSeeds||q.count<1||q.count>1000000)return null;
 return q;
}
function start(){
 error("");const q=formQuery();if(!q){error(t("invalid"));return}
 try{if(!bridge.start(JSON.stringify(q))){error(t("nativeError"));return}}catch(_){error(t("nativeError"));return}
 query=q;lastShown="!";$("resultList").replaceChildren();$("continue").hidden=true;locked(true);update();
}
$("close").onclick=()=>{if(bridge)bridge.close();};
$("form").onsubmit=e=>{e.preventDefault();if(!bridge)return;if(phase==="running"){bridge.stop();update();}else if(phase!=="stopping")start();};
$("continue").onclick=()=>{if(!query)return;const p=JSON.parse(bridge.state());$("start").value=String(query.start+p.scanned);start();};
if(config&&config.available&&catalog.length){
 const cats=new Map(catalog.map(i=>[i.category,i.categoryName]));cats.forEach((name,id)=>option($("category"),id,name));
 for(let i=0;i<=10;i++)option($("level"),i,"+"+i);
 const watch=catalog.find(i=>i.key==="ChronoflowPocketWatch")||catalog[0];selectCategory(watch.category,watch.slot);
 $("category").onchange=()=>selectCategory(Number($("category").value));
 $("item").onchange=updateCard;
 $("scope").onchange=()=>{const s=Number($("scope").value);if(s===1)setFloor(12,14);else if(s===2)setFloor(17,19);else if(s===3)setFloor(1,24);};
 $("presetWatch").onclick=selectWatch;
 $("presetArtifact").onclick=()=>{const a=catalog.find(i=>i.key==="TimekeepersHourglass");if(a){selectCategory(a.category,a.slot);$("scope").value="0";$("level").value="0";$("uncursed").checked=true;setFloor(1,4);}};
 document.querySelectorAll("[data-floor]").forEach(b=>b.onclick=()=>setFloor(...b.dataset.floor.split(",").map(Number)));
 $("first").oninput=$("last").oninput=highlightFloors;
 $("engineStatus").textContent=t("connected");$("run").disabled=false;highlightFloors();setInterval(update,200);update();
}else{
 $("engineStatus").textContent=t("unavailable");locked(true);$("run").disabled=true;$("close").hidden=!bridge;
}
