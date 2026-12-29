// Only the foreground Spotify document. Return plain capability flags, not page contents.
(function(command, fraction) {
  const apple=location.origin==='https://music.apple.com';
  if(location.origin!=='https://open.spotify.com' && !(apple && ['play','pause','check'].includes(command)))return null;
  const all = sel => Array.from(document.querySelectorAll(sel));
  const visible = x => !!x && x.getClientRects().length>0 &&
    !x.closest('[hidden],[aria-hidden="true"],[inert]') && getComputedStyle(x).visibility!=='hidden';
  const allowed = x => visible(x) && !x.disabled && !x.closest('[disabled],[aria-disabled="true"]');
  const find = sel => all(sel).find(visible);
  const label = x => ((x && x.getAttribute && (x.getAttribute('aria-label') || x.getAttribute('title'))) || '').trim().toLowerCase();
  const scope = '[data-testid="now-playing-bar"],[data-testid="now-playing-widget"],[data-testid="now-playing-view"],[data-testid="player-controls"],[data-testid="mini-player"],[data-testid="mobile-player"],[aria-label="Now playing"],[aria-label="Playback controls"]';
  const candidates = all('button[aria-label],[role="button"][aria-label],button[title]').filter(visible);
  const controls = candidates.filter(x=>x.closest(scope));
  function button(key,labels){
    const direct=find('button[data-testid="'+key+'"],[role="button"][data-testid="'+key+'"]');
    if(direct) return direct;
    const matched=controls.filter(x=>labels.includes(label(x)));
    if(matched.length) return matched.length===1?matched[0]:null;
    // Never select generic Play/Next/Previous controls outside the player.
    const unique=candidates.filter(x=>labels.includes(label(x)) &&
      /^(next track|previous track|next song|previous song|pause track|resume track|pause song|resume song)$/.test(label(x)));
    return unique.length===1 ? unique[0] : null;
  }
  const prev=button('control-button-skip-back',['previous','previous song','previous track','skip back']);
  const next=button('control-button-skip-forward',['next','next song','next track','skip forward']);
  const toggle=button('control-button-playpause',['play','pause','play track','pause track','resume','resume track','pause song','resume song']);
  const time=find('[data-testid="playback-progressbar"] input[type="range"],[data-testid="playback-progressbar"] [role="slider"],input[type="range"][aria-label="Seek"],[role="slider"][aria-label="Seek"],input[data-testid="playback-progressbar"]') ||
    all('input[type="range"],[role="slider"]').find(x=>visible(x)&&x.closest(scope)&& /^(seek|position|playback position|track position|song progress|progress|seek slider)$/.test(label(x)));
  const media = all('audio,video').filter(x=>x.readyState>0 && !x.ended && !x.muted && x.volume>0);
  const playing=media.filter(x=>!x.paused);
  const m=playing.length===1?playing[0]:(media.length===1?media[0]:null);
  function seconds(id){
    const node=find('[data-testid="'+id+'"]');
    const text=node && node.textContent.trim();
    if(!text || !/^([0-9]+:){1,2}[0-5][0-9]$/.test(text))return 0;
    return text.split(':').reduce((n,x)=>60*n+Number(x),0);
  }
  const length=m && Number.isFinite(m.duration)?m.duration:seconds('playback-duration');
  const pos=m?m.currentTime:seconds('playback-position');
  const ranges=m && m.seekable;
  const validMedia=!!(m && Number.isFinite(m.duration) && length>0 && ranges.length);
  const native=!!(validMedia && (allowed(time) || (!time && m.controls && visible(m))));
  const slider=!!(allowed(time) && time.tagName==='INPUT' && !time.readOnly && time.max && Number(time.max)>Number(time.min||0));
  const min=slider?Number(time.min||0):0,span=slider?Number(time.max)-min:0;
  const ratio=slider?(Number(time.value)-min)/span:length>0?pos/length:0;
  const seek=slider||native;
  const session=navigator.mediaSession;
  const meta=session && session.metadata;
  const title=meta && meta.title?(meta.title+(meta.artist?' · '+meta.artist:'')).slice(0,100):'';
  const active=m?!m.paused:label(toggle).startsWith('pause') || !!(session&&session.playbackState==='playing'&&!label(toggle).startsWith('play'));
  const play=toggle?allowed(toggle):!!m;
  if(['play','pause','check'].includes(command)){
    const btn=apple?null:toggle;
    const state=label(btn);
    const known=/^(play|resume|pause)( |$)/.test(state);
    const isPlaying=known?state.startsWith('pause'):!!(m&&!m.paused);
    const usable=btn?allowed(btn)&&(known||!!m):!!m;
    if(usable && command!=='check' && (command==='play')!==isPlaying){
      if(btn)btn.click();
      else if(command==='pause')m.pause();
      else {const promise=m.play();if(promise)promise.catch(()=>{});}
    }
    return {play:!!usable,active:isPlaying};
  }
  let note='';
  if(command==='toggle'&&play){
    if(toggle)toggle.click();
    else if(m.paused){const p=m.play();if(p)p.catch(()=>{});}
    else m.pause();
  }else if(command==='prev'&&allowed(prev))prev.click();
  else if(command==='next'&&allowed(next))next.click();
  else if(['seek','back','ahead'].includes(command)&&seek&&(command==='seek'||length>0)){
    const goal=Math.min(1,Math.max(0,command==='seek'?fraction:ratio+(command==='ahead'?10:-10)/length));
    if(slider){
      const v=String(min+span*goal);
      if(typeof HTMLInputElement!=='undefined' && time instanceof HTMLInputElement)
        Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value').set.call(time,v);
      else time.value=v;
      time.dispatchEvent(new Event('input',{bubbles:true}));
      time.dispatchEvent(new Event('change',{bubbles:true}));
    }else{
      const target=goal*length;
      let permitted=false;
      for(let i=0;i<ranges.length;i++) if(target>=ranges.start(i)&&target<=ranges.end(i))permitted=true;
      if(permitted)m.currentTime=target;
      else note='Outside the available seek range';
    }
  }else if(command!=='read')note='Unavailable on this page';
  const flags='M'+media.length+' P'+(+play)+' S'+(+seek)+' B'+(+allowed(prev))+' N'+(+allowed(next));
  const reason=!play&&!seek?'Open the track in Spotify':!seek?(time&&!allowed(time)?'Seek disabled by page':'No accessible seek bar'):(!allowed(next)||!allowed(prev))?'Track buttons limited':'Drag to seek';
  const skipBack=!!allowed(prev),skipForward=!!allowed(next);
  const showDock=!!(play||seek||skipBack||skipForward);
  const showJumps=!!(seek&&length>0);
  return {showDock,showJumps,title,active,play,prev:!!allowed(prev),next:!!allowed(next),seek,ratio,length,pos,note,flags,reason};
})
