const assert=require('node:assert/strict'), fs=require('node:fs'), vm=require('node:vm')
const code=fs.readFileSync('app/src/main/assets/sound-controls.js','utf8')
let buttons=[],clicked=[],count=0
const ctx={navigator:{},location:{origin:'https://open.spotify.com'},getComputedStyle:()=>({visibility:'visible'}),
document:{querySelectorAll:s=>s.includes('button[aria-label]')?buttons:[]}}
function run(op='read'){return vm.runInNewContext(code+"('"+op+"',0)",ctx)}
function eq(a,b){assert.equal(a,b);count++}
function row(labels){
 const parent={tagName:'DIV',contains:b=>b.parentElement===parent}
 return labels.map(name=>({parentElement:parent,getClientRects:()=>[1],closest:()=>null,
 getAttribute:k=>k==='aria-label'&&!name.endsWith('Icon')?name:null,
 querySelector:()=>({getAttribute:()=>name}),click:()=>clicked.push(name)}))
}
buttons=row(['Previous','Pause (Space)','Next'])
eq(run().active,true);eq(run().diagnostic,'3/3/1/0/0/0/0/0')
run('toggle');eq(clicked[0],'Pause (Space)')
buttons[2].disabled=true;run('next');eq(clicked.length,1);eq(run().next,false)
buttons=row(['SkipBackIcon','PlayIcon','SkipForwardIcon'])
eq(run().play,true);run('prev');eq(clicked.at(-1),'SkipBackIcon')
buttons.push(...row(['Previous','Pause','Next']))
eq(run().play,false);eq(run().showDock,false)
buttons=row(['Play']);eq(run().play,false)
buttons=row(['Skip to previous song','Pause','Skip to next song'])
eq(run().showDock,true);eq(run().next,true)
ctx.location.origin='https://invalid.example';eq(run(),null)
console.log('PASS',count,'RC16 simulations')
