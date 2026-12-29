const vm=require('node:vm'),fs=require('node:fs'),assert=require('node:assert/strict')
const code=fs.readFileSync('app/src/main/assets/sound-controls.js','utf8')
let buttons=[],bars=[],n=0
const el=(disabled=false,name='Seek')=>({disabled,getClientRects:()=>[1],closest:()=>null,getAttribute:k=>k==='aria-label'?name:null,tagName:'INPUT',min:'0',max:'100',value:'10',clicks:0,click(){this.clicks++},dispatchEvent(){}})
const ctx={location:{origin:'https://open.spotify.com'},navigator:{},getComputedStyle:()=>({visibility:'visible'}),Event,document:{querySelectorAll:q=>q.includes('control-button-skip-back')?buttons:q.includes('progressbar')||q.startsWith('input[type')?bars:[]}}
function run(op='read'){return vm.runInNewContext(code+"('"+op+"',0.5)",ctx)}
function eq(a,b){assert.equal(a,b);n++}
for(const reverse of [false,true]){
 const dead=el(true),live=el(),off=el(true),on=el()
 buttons=[dead,live];bars=[off,on]
 if(reverse){buttons.reverse();bars.reverse()}
 eq(run().copies,'2/1/2/1');eq(run().prior,'ready');eq(run().mode,'range')
 run('prev');run('seek');eq(live.clicks,1);eq(dead.clicks,0);eq(off.value,'10');eq(on.value,'50')
}
buttons=[el(true)];bars=[el(true)]
eq(run('prev').prior,'disabled');eq(run('seek').mode,'disabled');eq(buttons[0].clicks,0);eq(bars[0].value,'10')
buttons=[el(),el()];bars=[el(),el()]
eq(run('prev').prior,'ambiguous');eq(run('seek').mode,'ambiguous');eq(buttons[0].clicks,0);eq(bars[0].value,'10')
bars=[el(true),el(false,'Volume')];eq(run('seek').seek,false);eq(bars[1].value,'10')
console.log('PASS',n,'RC21 cases')
