const fs=require("fs"),vm=require('vm'),assert=require('assert')
const source=fs.readFileSync('app/src/main/assets/sound-controls.js','utf8');
let n=0;function check(x){assert(x);n++}
let media=[],buttons={},timeline,clicks=[],events=[]
let ctx={location:{origin:'https://open.spotify.com'},document:{querySelectorAll:s=>s==='audio,video'?media:s.includes('progressbar')?(timeline?[timeline]:[]):Object.keys(buttons).filter(k=>s.includes(k)).map(k=>buttons[k])},navigator:{},getComputedStyle:()=>({visibility:'visible'}),Event}
function run(cmd='read',f=0){return vm.runInNewContext(source+"('"+cmd+"',"+f+")",ctx)}
function button(k){return {getClientRects:()=>[{}],closest:()=>null,click:()=>clicks.push(k)}}
const m={volume:1,readyState:4,currentTime:30,duration:180,seekable:{length:1,start:()=>0,end:()=>180},paused:false,pause(){clicks.push("pause");this.paused=true},play(){clicks.push("play");this.paused=false}}
for(const origin of ['https://open.spotify.com','https://music.apple.com']){
 ctx.location.origin=origin
 media=[]
 check(!run("play").play)
 media=[m]; clicks=[]
 run('pause');run('pause');check(m.paused&&clicks.length===1)
 run('play');run('play');check(!m.paused&&clicks.length===2)
 check(run('check').active)
 media=[m,{...m}];check(!run('pause').play)
}
ctx.location.origin='https://open.spotify.com'
media=[]
const k='control-button-playpause'
buttons[k]=button(k)
buttons[k].getAttribute=()=>'Pause'
clicks=[]
run('play');check(clicks.length===0)
run('pause');check(clicks.length===1)
buttons[k].disabled=true
run('pause');check(clicks.length===1)
ctx.location.origin='https://example.org';check(run('play')===null)
console.log("PASS",n)
