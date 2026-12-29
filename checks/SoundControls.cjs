const fs=require("fs"),vm=require('vm'),assert=require('assert')
const source=fs.readFileSync('app/src/main/assets/sound-controls.js','utf8');
let n=0;function check(x){assert(x);n++}
let media=[],buttons={},timeline,clicks=[],events=[]
let ctx={location:{origin:'https://open.spotify.com'},document:{querySelectorAll:s=>s==='audio,video'?media:s.includes('progressbar')?(timeline?[timeline]:[]):Object.keys(buttons).filter(k=>s.includes(k)).map(k=>buttons[k])},navigator:{},getComputedStyle:()=>({visibility:'visible'}),Event}
function run(cmd='read',f=0){return vm.runInNewContext(source+"('"+cmd+"',"+f+")",ctx)}
function button(k){return {getClientRects:()=>[{}],closest:()=>null,click:()=>clicks.push(k)}}
check(!run().play)
const m={volume:1,readyState:4,currentTime:30,duration:180,seekable:{length:1,start:()=>0,end:()=>180},paused:false,pause(){this.paused=true},play(){this.paused=false}}
media=[m]; check(run().active);check(!run().seek);run('ahead');check(m.currentTime===30)
run('toggle');check(m.paused);run('toggle');check(!m.paused)
timeline=button('slider');check(run().seek)
run('ahead');check(m.currentTime===40);run('back');check(m.currentTime===30);run('seek',.5);check(m.currentTime===90)
run('seek',2);check(m.currentTime===180);run('seek',-1);check(m.currentTime===0)
timeline.disabled=true;check(!run().seek);timeline.disabled=false;m.seekable.length=0;check(!run().seek)
media=[m,{...m}];check(!run().play);media=[]
timeline={...button('range'),tagName:'INPUT',min:'0',max:'1000',value:'400',dispatchEvent:e=>events.push(e.type)}
check(run().seek);run('seek',.7);check(timeline.value==='700');check(events.join()==='input,change')
let key='control-button-skip-forward'
buttons[key]=button(key);run('next');check(clicks.length===1);buttons[key].disabled=true;run('next');check(clicks.length===1)
buttons['control-button-skip-back']=button('p');run('prev');check(clicks[1]==='p')
buttons['control-button-playpause']=button('pp');run('toggle');check(clicks[2]==='pp')
ctx.location.origin='https://open.spotify.com.invalid';check(run('toggle')===null);check(clicks.length===3)
console.log(n,'simulations passed')
ctx.location.origin='https://open.spotify.com'
let mobile=[],range=null
ctx.document.querySelectorAll=s=>s==='audio,video'?media:s.includes('button[aria-label]')?mobile:s.startsWith('input[type')?(range?[range]:[]):[]
function labelled(text,inPlayer=true){return {...button(text),getAttribute:k=>k==='aria-label'?text:'',closest:q=>inPlayer&&q.includes('now-playing')?{}:null}}
mobile=[labelled('Play',false),labelled('Pause'),labelled('Next track'),labelled('Previous track')]
media=[]
check(run().flags==='M0 P1 S0 B1 N1')
check(run().active)
run('toggle');check(clicks.at(-1)==='Pause')
run('next');check(clicks.at(-1)==='Next track')
run('prev');check(clicks.at(-1)==='Previous track')
mobile[1].disabled=true;check(!run().play)
mobile=[labelled('Play',false)];check(!run().play)
mobile=[labelled('Next track',false),labelled('Next track',false)];check(!run().next)
mobile=[labelled('Next track',false)];check(run().next)
range={...labelled('Volume'),tagName:'INPUT',min:'0',max:'100',value:'50',dispatchEvent:e=>events.push(e.type)}
check(!run().seek)
range={...range,...labelled('Playback position')};check(run().seek)
run('seek',.8);check(range.value==='80')
range.disabled=true;check(!run().seek)
range=labelled('Seek');media=[m];m.seekable={length:2,start:i=>[0,90][i],end:i=>[30,110][i]}
check(run().seek)
run('seek',.55);check(Math.abs(m.currentTime-99)<.01)
check(run('seek',.25).note==='Outside the available seek range')
console.log(n,'total simulations passed')

// The exact state reported on the OnePlus.
media=[];mobile=[];range=null
check(run().flags==='M0 P0 S0 B0 N0' && !run().showDock)
mobile=[labelled('Pause')];check(run().showDock&&!run().showJumps)
mobile[0].disabled=true;check(!run().showDock)
mobile=[labelled('Previous track')];check(run().showDock&&!run().play)
mobile=[labelled('Next track')];check(run().showDock&&!run().seek)
mobile=[];range={...labelled('Playback position'),tagName:'INPUT',min:'0',max:'100',value:'50'}
check(run().showDock && !run().showJumps)
media=[m];check(run().showJumps)
range.disabled=true;check(run().showDock && !run().showJumps)
console.log(n,'including adaptive dock cases')
