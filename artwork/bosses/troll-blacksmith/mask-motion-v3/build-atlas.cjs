/* Pose-indexed, independent module replacement layers for the original 38x39 art.
 * Each mask is manually bounded by the actual pose. No weapon, head or global tint.
 * Static-compatible poses use the exact approved replacement pixels when aligned.
 * This generates review-only art, not gameplay or production sprites. */
const fs=require('fs'),path=require('path'),crypto=require('crypto'),{PNG}=require('pngjs');
const root=__dirname,src=path.resolve(root,'../clear-glass-v2');
const W=38,H=39, N=W*H;
const read=name=>PNG.sync.read(fs.readFileSync(path.join(src,name)));
const frame=(p,k,row=0)=>{let b=Buffer.alloc(N*4);for(let y=0;y<H;y++)p.data.copy(b,y*W*4,((y+row*H)*p.width+k*W)*4,((y+row*H)*p.width+(k+1)*W)*4);return b};
const rgb=(b,x,y)=>[...b.subarray((x+y*W)*4,(x+y*W)*4+4)];
const put=(b,x,y,c)=>{b.set(c,(x+y*W)*4)};
const key=b=>crypto.createHash('sha1').update(b).digest('hex');
const assets={},poses=[],seen=new Map();
for(const f of fs.readdirSync(src).filter(x=>/phase1-(idle|walk|activation|uppercut|heavy-slam|leap|charge)-strip/.test(x))){
 let im=read(f);assets[f]=[];for(let k=0;k<im.width/W;k++){let b=frame(im,k),h=key(b);if(!seen.has(h)){seen.set(h,poses.length);poses.push(b)}assets[f].push(seen.get(h));}
}
const staticAtlas=read('phase1-damage-combinations-304x39.png'),base=frame(staticAtlas,0);
const stat=[1,2,4].map(k=>frame(staticAtlas,k));
const delta=stat.map((d,k)=>Array.from({length:N},(_,i)=>i).filter(i=>!d.subarray(i*4,i*4+4).equals(base.subarray(i*4,i*4+4))));
const polygon=(...a)=>a;const rect=(l,t,r,b)=>[l,t,r+1,t,r+1,b+1,l,b+1];
function contains(poly,x,y){x+=.5;y+=.5;let v=false;for(let i=0,j=poly.length-2;i<poly.length;j=i,i+=2){let xi=poly[i],yi=poly[i+1],xj=poly[j],yj=poly[j+1];if((yi>y)!=(yj>y)&&x<(xj-xi)*(y-yi)/(yj-yi)+xi)v=!v}return v}
function inPolys(p,x,y){return p.some(q=>contains(q,x,y))}
const R=rect,P=polygon;
// In each record: removed left half-plate/shoulder and exposed torso, two coil housings.
// Exposed right arm and hammer are outside the plate polygons. Coordinates are native art pixels.
const pg={
 0:[[P(5,13,10,10,16,11,17,16,15,20,9,21,5,18),P(17,13,22,13,24,20,23,24,17,24,16,19)],[R(9,3,14,10),R(25,5,28,12)]],
 1:[[P(5,16,9,13,14,13,17,16,17,21,13,23,5,22),P(17,17,23,17,24,22,20,27,16,26,16,22)],[R(10,7,15,14),R(25,10,28,17)]],
 2:[[P(4,12,9,10,15,11,16,15,14,19,9,21,4,18),P(15,13,20,13,22,18,19,22,16,21)],[R(5,6,10,12),R(19,9,22,13)]],
 3:[[P(6,15,10,12,16,13,17,17,16,22,10,23,6,21),P(18,18,23,17,25,22,22,25,17,24)],[R(11,7,16,13),R(26,12,29,18)]],
 4:[[P(5,18,9,15,14,16,16,18,15,23,10,24,5,23),P(17,20,21,19,25,23,22,27,16,27)],[R(10,10,15,17),R(24,15,26,21)]],
 6:[[P(5,16,10,14,16,14,18,18,17,22,12,25,6,23),P(18,20,23,19,26,22,25,27,18,27)],[R(11,9,16,15),R(27,13,29,18)]],
 7:[[P(9,19,14,15,20,16,22,20,20,25,15,27,9,23),P(21,22,27,21,29,26,24,28,21,25)],[R(14,12,19,18),R(30,17,32,22)]],
 8:[[P(6,17,11,13,18,13,21,16,19,23,12,24,7,22),P(21,20,26,20,29,24,27,27,21,26)],[R(14,9,19,15),R(29,14,31,20)]],
 9:[[P(3,12,8,10,14,12,15,17,12,20,5,23,2,19),P(15,12,22,12,24,17,22,21,16,21)],[R(3,7,8,12),R(19,8,22,13)]],
 10:[[P(4,15,10,12,16,13,18,17,16,21,10,24,4,21),P(17,17,23,16,25,21,23,27,17,25)],[R(12,8,17,13),R(28,17,30,20)]],
 11:[[P(7,15,11,12,13,13,13,19,9,23,6,22),P(15,22,21,20,24,23,22,28,15,27)],[R(10,9,14,15)]],
 12:[[P(5,13,9,11,14,12,16,16,16,19,10,19,6,20,4,17),P(16,17,21,16,24,19,23,23,17,22)],[R(10,8,14,13),R(24,14,27,19)]],
 13:[[P(5,15,10,12,15,14,17,18,15,21,9,21,5,21),P(17,18,22,17,25,20,23,24,17,23)],[R(11,9,15,14),R(23,13,26,19)]],
 16:[[P(5,19,10,16,15,16,16,21,15,24,10,25,5,24),P(17,20,21,20,24,23,22,27,16,27)],[R(9,13,14,18),R(24,15,27,21)]],
 17:[[P(5,17,10,14,14,15,16,19,13,23,9,25,5,22),P(16,19,22,18,24,23,21,26,16,26)],[R(8,12,13,18),R(23,17,25,20)]],
 18:[[P(5,15,10,14,13,17,13,21,8,23,4,22),P(12,20,20,19,24,23,22,28,13,28)],[R(10,13,14,18),R(22,13,25,18)]],
 19:[[P(5,10,10,9,15,11,17,15,15,20,10,21,6,18),P(17,15,23,14,25,18,22,25,17,24)],[R(10,5,14,11),R(23,9,27,15)]],
 20:[[P(5,14,10,11,16,12,18,16,17,20,12,21,6,19),P(17,16,22,14,24,17,24,22,20,24,17,22)],[R(11,7,15,13),R(23,12,26,17)]],
 21:[[P(2,15,7,12,13,12,15,16,14,20,9,21,3,20),P(16,14,22,14,24,19,21,23,16,22)],[R(7,10,12,15),R(21,12,24,17)]],
 22:[[P(4,15,9,12,14,13,16,17,13,20,8,21,3,21),P(15,15,20,14,23,18,21,23,15,23)],[R(6,11,10,15),R(22,13,24,16)]],
};
const near=new Set([14,15,23,24,25,26]);
function aligned(b,k){
 let best=null;
 for(let dy=-4;dy<=4;dy++)for(let dx=-4;dx<=4;dx++){let score=0,valid=0;for(const i of delta[k]){let x=i%W+dx,y=Math.floor(i/W)+dy;if(x<0||x>=W||y<0||y>=H)continue;valid++;let a=rgb(base,i%W,Math.floor(i/W)),c=rgb(b,x,y);if(a.join()==c.join())score+=1;else if(a[3]===c[3]&&Math.abs(a[0]-c[0])+Math.abs(a[1]-c[1])+Math.abs(a[2]-c[2])<36)score+=.5;}
 if(!best||score>best.score)best={dx,dy,score,valid};
 }
 return best;
}
const isGold=([r,g,b,a])=>a>=190&&r>g+9&&g>b+10&&r>65;
const isCyan=([r,g,b,a])=>a>100&&g>r+12&&b>r+10;
const isGlass=([r,g,b,a])=>r===g&&g===b&&[82,190,230].includes(a);
const isSkin=([r,g,b,a])=>a>=190&&b>=g+4&&r>=g&&r-b<24&&r>55;
function skin(c){const l=.26*c[0]+.56*c[1]+.18*c[2];const s=l<61?[68,58,77]:l<102?[100,85,112]:l<148?[126,109,138]:l<190?[154,135,164]:[180,163,187];return [...s,c[3]]}
function stone(c){let l=.26*c[0]+.56*c[1]+.18*c[2];let s=l<63?[41,37,43]:l<120?[65,58,70]:l<170?[88,78,95]:[118,105,125];return [...s,c[3]]}
function glassSites(b){let p=[];for(let y=20;y<39;y++)for(let x=0;x<12;x++)if(isGlass(rgb(b,x,y)))p.push([x,y]);return p}
function masksFor(id,b){
 if(id===5)return stat.map(x=>Buffer.from(x));
 if(near.has(id)){
  return delta.map((d,k)=>{let o=Buffer.from(b),{dx,dy,score}=aligned(b,k);if(score/d.length<.62)throw Error('near mismatch '+id+' '+k+' '+score/d.length);for(const i of d){let x=i%W+dx,y=Math.floor(i/W)+dy;if(x<0||x>=W||y<0||y>=H)continue;let c=rgb(b,x,y),a=rgb(base,i%W,Math.floor(i/W));if(c.join()===a.join()||(c[3]===a[3]&&Math.abs(c[0]-a[0])+Math.abs(c[1]-a[1])+Math.abs(c[2]-a[2])<65))put(o,x,y,rgb(stat[k],i%W,Math.floor(i/W)));}
  if(k===2){for(const [x,y] of glassSites(b)){if(rgb(o,x,y).join()===rgb(b,x,y).join())put(o,x,y,[43,37,42,255]);}} return o;});
 }
 const [plate,coil]=pg[id];
 let out=[Buffer.from(b),Buffer.from(b),Buffer.from(b)];
 // Plate: transform metal highlights and recessed inner shading, retain outer contour and existing visible skin.
 for(let y=0;y<H;y++)for(let x=0;x<W;x++){let c=rgb(b,x,y);if(!c[3]||!inPolys(plate,x,y)||inPolys(coil,x,y))continue;
  if(isGold(c))put(out[0],x,y,skin(c));
  else if(!isSkin(c)&&c[3]>=245&&c[0]<110&&Math.max(c[0],c[1],c[2])-Math.min(c[0],c[1],c[2])<55){
   // Only recesses surrounded by sprite interior; preserve transparent silhouette outline.
   let n=0,g=0;for(let [dx,dy] of [[0,1],[0,-1],[1,0],[-1,0]]){let q=rgb(b,x+dx,y+dy);n+=q[3]>=200?1:0;g+=isGold(q)?1:0}
   if(n===4&&g>=1)put(out[0],x,y,skin(c));
  }
 }
 // Coil: dismantle energized cyan conduits and their brass caps. Leave just dark fractured stubs.
 for(let y=0;y<H;y++)for(let x=0;x<W;x++){let c=rgb(b,x,y);if(!c[3]||(!inPolys(coil,x,y)&&!(y<20&&isCyan(c))))continue;if(isCyan(c)||isGold(c))put(out[1],x,y,stone(c));}
 // Tank: use the actual chamber in this pose. Remove exposed outer chamber/cap,
 // preserve off-hand, elbow, leg and waist behind it; keep only a damaged short copper coupling.
 const sites=glassSites(b);if(!sites.length)throw Error('missing vessel '+id);
 let l=Math.min(...sites.map(p=>p[0])),r=Math.max(...sites.map(p=>p[0])),t=Math.min(...sites.map(p=>p[1])),bt=Math.max(...sites.map(p=>p[1]));
 for(let y=t-2;y<=bt+2;y++)for(let x=Math.max(0,l-2);x<=r+1;x++){
  let c=rgb(b,x,y);if(!c[3]||isSkin(c)||inPolys(plate,x,y)||inPolys(coil,x,y))continue;
  if(isGlass(c))put(out[2],x,y,x<=l?[32,30,32,255]:[45,39,43,255]);
  else if(x<=l-1&&y>=t-1&&y<=bt+1)put(out[2],x,y,[0,0,0,0]);
  else if(isGold(c))put(out[2],x,y,stone(c));
 }
 // Confirm no glass remains even if its exact pixel falls on the plate boundary.
 for(let [x,y] of sites)put(out[2],x,y,[43,37,42,255]);
 // Disjoint edits: pressure chamber then coil own their physical region.
 for(let i=0;i<N;i++){let z=i*4;const changed=k=>!out[k].subarray(z,z+4).equals(b.subarray(z,z+4));
  if(changed(2)||changed(1))b.copy(out[0],z,z,z+4);
  if(changed(2))b.copy(out[1],z,z,z+4);
 }
 return out;
}
const masks=poses.map((b,i)=>masksFor(i,b));
function combine(b,mods,m){let o=Buffer.from(b);for(let k=0;k<3;k++)if(m&(1<<k))for(let i=0;i<N;i++){let z=i*4;if(!mods[k].subarray(z,z+4).equals(b.subarray(z,z+4)))mods[k].copy(o,z,z,z+4);}return o;}
function writeAtlas(name, cols, rows, fn){let out=new PNG({width:cols*W,height:rows*H});for(let y=0;y<rows;y++)for(let x=0;x<cols;x++){let b=fn(x,y);for(let j=0;j<H;j++)b.copy(out.data,((y*H+j)*out.width+x*W)*4,j*W*4,(j+1)*W*4);}fs.writeFileSync(path.join(root,name),PNG.sync.write(out));}
let changes=[], errors=[];
for(let i=0;i<poses.length;i++){
 let b=poses[i],mo=masks[i],cnt=mo.map(v=>Array.from({length:N},(_,j)=>j).filter(j=>!v.subarray(j*4,j*4+4).equals(b.subarray(j*4,j*4+4))).length);
 for(let z=0;z<N*4;z+=4){let q=mo.filter(v=>!v.subarray(z,z+4).equals(b.subarray(z,z+4)));if(q.length>1)errors.push([i,z/4]);}
 if(cnt.some(x=>x===0))throw Error('missing mask '+i+' '+cnt);
 if(i!==5&&!near.has(i)&&glassSites(combine(b,mo,4)).length)throw Error('broken tank retained glass '+i);
 changes.push({i,counts:cnt,alignment:near.has(i)?delta.map((_,k)=>aligned(b,k)):null});
}
if(errors.length)throw Error('overlap '+JSON.stringify(errors.slice(0,8)));
writeAtlas('phase1-pose-damage-atlas-1026x312.png',27,8,(i,m)=>combine(poses[i],masks[i],m));
// Vent only if tank is attached. 4 rows (plate/coil damage bits), 24 existing vent poses.
let vent=read('phase1-exhaust-glass-912x39.png'),ventCount=0;
writeAtlas('phase1-vent-damage-atlas-912x156.png',24,4,(i,m)=>{
 let b=frame(vent,i),f=i%8,id=f>=1&&f<=4?6:5,source=poses[id],o=Buffer.from(b),mo=masks[id];
 for(let k=0;k<2;k++)if(m&(1<<k))for(let z=0;z<N*4;z+=4)
  if(!mo[k].subarray(z,z+4).equals(source.subarray(z,z+4))&&b.subarray(z,z+4).equals(source.subarray(z,z+4)))mo[k].copy(o,z,z,z+4);
 // Gas and valve pixels are exactly unchanged.
 for(let z=0;z<N*4;z+=4)if(!b.subarray(z,z+4).equals(source.subarray(z,z+4))&&!b.subarray(z,z+4).equals(o.subarray(z,z+4)))throw Error('gas tint damaged');
 ventCount++;return o;
});
fs.writeFileSync(path.join(root,'manifest.json'),JSON.stringify({native:[W,H],logical:[25,26],assets,uniquePoses:27,baseActionFrames:38,maskCount:8,ventFrames:24,legalVentMasks:4,changes,ventCount},null,2));
console.log(JSON.stringify({poses:poses.length,combinationFrames:poses.length*8,ventCount,changes},null,2));
