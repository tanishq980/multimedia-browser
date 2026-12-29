const vm=require('node:vm'),fs=require('node:fs'),assert=require('node:assert/strict')
const js=fs.readFileSync('app/src/main/assets/sound-controls.js','utf8')
let buttons=[],ranges=[],n=0,clicks=0
const ctx={location:{origin:'https://open.spotify.com'},getComputedStyle:()=>({visibility:'visible'}),navigator:{},Event,
 document:{querySelectorAll:q=>q.includes('button[aria-label]')?buttons:q.startsWith('input[type')?ranges:[]}}
const read=(op='read')=>vm.runInNewContext(js+"('"+op+"',0.5)",ctx)
const eq=(x,y)=>{assert.equal(x,y);n++}
function el(name,stamp=''){
 return {getAttribute:k=>k==='aria-valuetext'?stamp:k==='aria-label'?name:null,closest:()=>null,getClientRects:()=>[1],
 tagName:'INPUT',value:'25',min:'0',max:'100',click(){clicks++},dispatchEvent(){}}
}
buttons=[el('Go to previous song')]
eq(read().prior,'ready');read('prev');eq(clicks,1)
buttons[0].disabled=true;read('prev');eq(clicks,1);eq(read().prior,'disabled')
buttons=[];eq(read().prior,'absent')
ranges=[el('Volume','0:30 / 2:00')];eq(read().seek,false);read('seek');eq(ranges[0].value,'25')
ranges=[el('')];eq(read().mode,'unknown')
ranges=[el('','0:30 of 2:00')];eq(read().mode,'range');eq(read().length,120);eq(read().pos,30)
read('seek');eq(ranges[0].value,'50')
ranges[0].readOnly=true;eq(read().seek,false)
ranges[0].disabled=true;eq(read().mode,'disabled')
ranges=[el('Track progress'),el('Seek slider')];eq(read().seek,false)
ranges=[el('Song position')];eq(read().seek,true);eq(read().showJumps,false)
ranges[0].tagName='DIV';eq(read().mode,'display');eq(read().seek,false)
ctx.location.origin='https://music.apple.com'
ranges=[el('','0:20 / 1:20')];eq(read().length,80)
console.log('PASS',n,'RC18 cases')
