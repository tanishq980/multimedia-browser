const vm=require('node:vm'),fs=require('node:fs'),assert=require('node:assert/strict')
const js=fs.readFileSync('app/src/main/assets/sound-controls.js','utf8')
let list=[],n=0,clicks=0
const ctx={location:{origin:'https://open.spotify.com',pathname:'/player'},getComputedStyle:()=>({visibility:'visible'}),navigator:{},document:{querySelectorAll:q=>q.includes('button[aria-label]')?list:[]}}
const read=(op='read')=>vm.runInNewContext(js+"('"+op+"',0)",ctx)
const eq=(x,y)=>{assert.equal(x,y);n++}
function make(){
 return {textContent:'Pause',closest:()=>null,getClientRects:()=>[1],getAttribute:()=>null,
 addEventListener(k,f){this.f=f},removeEventListener(){delete this.f},click(){clicks++}}
}
let b=make();list=[b]
eq(read().play,false);eq(read().probe,'1/0/1/0/0/0')
b.f({isTrusted:false});b.textContent='Play';eq(read().play,false)
b=make();list=[b];read();b.f({isTrusted:true});b.textContent='Play'
eq(read().play,true);eq(read().active,false);read('toggle');eq(clicks,1)
b.disabled=true;eq(read().play,false);b.disabled=false
ctx.location.pathname='/other';eq(read().play,false)
list=[make()];eq(read().play,false);eq(clicks,1)
list=[make(),make()];read();for(const x of list){x.f({isTrusted:true});x.textContent='Play'}
eq(read().play,false)
list=[make()];list[0].textContent='Private name';eq(read().probe,'0/0/0/0/0/0')
console.log('PASS',n,'RC17 cases')
