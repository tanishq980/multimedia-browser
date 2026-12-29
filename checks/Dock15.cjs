const vm=require('node:vm'), fs=require('node:fs'), assert=require('node:assert/strict')
const src=fs.readFileSync('app/src/main/assets/sound-controls.js','utf8')
let clicks=[], buttons=[], range=[], media=[], n=0
function item(label,selector) {
  return {getClientRects:()=>[1], getAttribute:k=>k==='aria-label'?label:null,
    closest:q=>selector && q.includes(selector)?{}:null, click:()=>clicks.push(label)}
}
const ctx={location:{origin:'https://music.apple.com'}, navigator:{}, Event,
 getComputedStyle:()=>({visibility:'visible'}),
 document:{querySelectorAll:q=>q==='audio,video'?media:q.includes('button[aria-label]')?buttons:q.startsWith('input[type')?range:[]}}
const run=(op='read')=>vm.runInNewContext(src+"('"+op+"',0.5)",ctx)
function eq(a,b){assert.equal(a,b);n++}
eq(run().showDock,false)
buttons=[item('Play',null)]
eq(run().play,false)
buttons.push(item('Pause','.web-chrome-playback-controls'))
eq(run().active,true)
run('toggle');eq(clicks.join(),'Pause')
buttons[1].disabled=true
run('toggle');eq(clicks.length,1)
buttons=[]
media=[{paused:true,volume:1,readyState:4,currentTime:10,duration:120,play(){this.paused=false},pause(){this.paused=true}}]
eq(run().play,true);run('toggle');eq(run().active,true);eq(run().seek,false)
range=[{...item('Playback position','.web-chrome-playback-lcd'),tagName:'INPUT',value:'25',max:'100',dispatchEvent(){}}]
eq(run().pos,30);eq(run().showJumps,true);run('seek');eq(range[0].value,'50')
range[0].disabled=true;eq(run().seek,false)
ctx.location.origin='https://music.apple.com.invalid';eq(run('toggle'),null)
ctx.location.origin='https://open.spotify.com'
media=[];range=[]
buttons=[item('Play','now-playing-bar-mobile')]
run('toggle');eq(clicks.join(),'Pause,Play')
buttons.push(item('Pause','mini-player-bar'));eq(run().play,false)
buttons=[item('Pause','mini-player-bar')];eq(run().active,true)
console.log('PASS',n,'RC15 dock simulations')
