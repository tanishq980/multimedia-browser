// Only the two supported player origins.
(function(command, fraction) {
  const apple=location.origin==='https://music.apple.com';
  if(location.origin!=='https://open.spotify.com' && !apple)return null;
  const all = sel => Array.from(document.querySelectorAll(sel));
  const visible = x => !!x && x.getClientRects().length>0 &&
    !x.closest('[hidden],[aria-hidden="true"],[inert]') && getComputedStyle(x).visibility!=='hidden';
  const allowed = x => visible(x) && !x.disabled && !x.closest('[disabled],[aria-disabled="true"]');
  const find = sel => all(sel).find(visible);
  function label(x){
    if(!x || !x.getAttribute)return '';
    const raw=(x.getAttribute('aria-label') || x.getAttribute('title') || '').trim().toLowerCase();
    if(/^(?:go (?:back )?to (?:the )?previous (?:song|track)|previous (?:song|track) \(shift\s*\+\s*p\)|skip backward)$/.test(raw))return 'previous track';
    const plain=(x.textContent||'').trim().toLowerCase();
    if(!raw && /^(play|pause|resume|previous|next)( track| song)?$/.test(plain))return plain;
    if(!raw){
      const id=(x.getAttribute('data-testid')||'').toLowerCase();
      const action=/^(?:player|now-playing|playback)-(play|pause|next|previous)(?:-button)?$/.exec(id);
      if(action)return action[1];
    }
    if(raw)return raw.replace(/\s*\((?:space|shift\s*\+\s*[np])\)$/,'')
      .replace(/^skip to (next|previous)(?: track| song)?$/,'$1 track');
    const icon=x.querySelector && x.querySelector('svg[data-testid]');
    const id=icon && icon.getAttribute('data-testid');
    if(id && /^(play|pause|skipforward|skipback|next|previous)icon$/i.test(id))
      return id.toLowerCase().replace(/icon$/,'').replace('skipforward','next').replace('skipback','previous');
    return '';
  }
  const scope = '[data-testid="now-playing-bar"],[data-testid="now-playing-widget"],[data-testid="now-playing-view"],[data-testid="player-controls"],[data-testid="mini-player"],[data-testid="mobile-player"],[aria-label="Now playing"],[aria-label="Playback controls"],[aria-label="Now Playing"],[data-testid="now-playing-mini-bar"],[data-testid="mini-player-bar"],[data-testid="now-playing-bar-mobile"],.web-chrome-playback-controls,.web-chrome-playback-lcd,[data-testid="now-playing-screen"],[data-testid="now-playing-controls"],[data-testid="full-screen-player"],[data-testid="player-bar"]';
  const candidates = all('button[aria-label],[role="button"][aria-label],button[title],button,[role="button"]').filter(visible);
  const controls = candidates.filter(x=>x.closest(scope));
  // Recognize a compact previous / toggle / next row even without a known player ID.
  // Require a unique row. Never infer a transport from a lone generic Play button.
  const rows=[];
  if(!controls.length) for(const x of candidates){
    if(!/^(play|pause|resume)( track| song)?$/.test(label(x)))continue;
    let parent=x.parentElement;
    for(let depth=0;parent && depth<3;depth++,parent=parent.parentElement){
      if(/^(BODY|MAIN|HTML)$/.test(parent.tagName))break;
      const group=candidates.filter(b=>parent.contains(b));
      if(group.length>7)break;
      const keys=group.map(label);
      if(keys.filter(k=>/^(play|pause|resume)( track| song)?$/.test(k)).length!==1)break;
      if(keys.some(k=>/^(previous( song| track)?|skip back)$/.test(k)) &&
         keys.some(k=>/^(next( song| track)?|skip forward)$/.test(k))){
        rows.push(group);
        break;
      }
    }
  }
  if(rows.length===1)controls.push(...rows[0]);
  // A user-triggered play/pause transition on the same element is stronger
  // evidence than an isolated generic Play label. No coordinates or page text.
  const stateOf=b=>{
    const v=label(b);
    return /^(play|resume)( track| song)?$/.test(v)?1:/^pause( track| song)?$/.test(v)?2:0;
  };
  const key=Symbol.for('sound.transport.17');
  const now=Date.now();
  const known=candidates.filter(b=>stateOf(b)&&allowed(b));
  const matched=known.filter(b=>{
    const s=b[key];
    if(!s || s.until<now || s.path!==location.pathname)return false;
    if(s.confirmed)return true;
    if(s.clicked && s.before!==stateOf(b)){
      s.confirmed=true;
      s.until=now+300000;
      return true;
    }
    return false;
  });
  if(command==='read' && !controls.length && !matched.length){
    for(const b of known){
      if(!b.addEventListener || b.closest('form,a[href]'))continue;
      const old=b[key];
      if(old && old.until>=now && old.path===location.pathname && !old.clicked)continue;
      if(old && old.handler)b.removeEventListener('click',old.handler,true);
      const s={path:location.pathname,until:now+60000,before:stateOf(b)};
      s.handler=e=>{
        if(e.isTrusted && Date.now()<s.until && location.pathname===s.path)s.clicked=true;
      };
      b[key]=s;
      b.addEventListener('click',s.handler,{capture:true,once:true});
    }
  }
  // A responsive page may leave two copies in the DOM. Never change disabled state.
  function resolve(nodes,ok){
    const seen=Array.from(new Set(nodes.filter(visible)));
    const live=seen.filter(ok);
    return {node:live.length===1?live[0]:live.length===0?seen[0]:null,
      total:seen.length,enabled:live.length};
  }
  function button(key,labels){
    const direct=apple?null:find('button[data-testid="'+key+'"],[role="button"][data-testid="'+key+'"]');
    if(direct) return direct;
    const matched=controls.filter(x=>labels.includes(label(x)));
    if(matched.length) return matched.length===1?matched[0]:null;
    if(apple)return null;
    // Never select generic Play/Next/Previous controls outside the player.
    const unique=candidates.filter(x=>labels.includes(label(x)) &&
      /^(next track|previous track|next song|previous song|pause track|resume track|pause song|resume song)$/.test(label(x)));
    return unique.length===1 ? unique[0] : null;
  }
  const prevLabels=['previous','previous song','previous track','skip back'];
  const prevDirect=apple?[]:all('button[data-testid="control-button-skip-back"],[role="button"][data-testid="control-button-skip-back"]');
  const prevGroup=resolve(prevDirect.concat(controls.filter(b=>prevLabels.includes(label(b)))),allowed);
  const prev=prevGroup.total?prevGroup.node:button('control-button-skip-back',prevLabels);
  const next=button('control-button-skip-forward',['next','next song','next track','skip forward']);
  const toggle=button('control-button-playpause',['play','pause','play track','pause track','resume','resume track','pause song','resume song']) || (!controls.length && matched.length===1 ? matched[0] : null);
  const attr=(el,k)=>el && el.getAttribute && el.getAttribute(k) || '';
  const rangesOnPage=all('input[type="range"],[role="slider"]').filter(visible);
  function stamp(x){
    const match=/^(\d{1,3}:[0-5]\d(?::[0-5]\d)?)\s*(?:of|\/|out of)\s*(\d{1,3}:[0-5]\d(?::[0-5]\d)?)$/i.exec(attr(x,'aria-valuetext').trim());
    if(!match)return null;
    const sec=t=>t.split(':').reduce((a,b)=>60*a+Number(b),0);
    const pos=sec(match[1]),dur=sec(match[2]);
    return dur>0 && pos<=dur ? [pos,dur] : null;
  }
  const unrelated=x=>/volume|loudness|balance|speed|zoom|brightness|sound level/i.test(
    [label(x),attr(x,'name'),attr(x,'data-testid'),attr(x,'aria-labelledby')].join(' '));
  const directTime=apple?[]:all('[data-testid="playback-progressbar"] input[type="range"],[data-testid="playback-progressbar"] [role="slider"],input[type="range"][aria-label="Seek"],[role="slider"][aria-label="Seek"],input[data-testid="playback-progressbar"]');
  const timelines=rangesOnPage.filter(x=>!unrelated(x) && (
    /^(seek|seek bar|seek slider|playback position|track position|song position|playback progress|track progress|song progress|seek in track|seek in song|timeline)$/.test(label(x)) ||
    /^(playback-progressbar|playback-position|seek-bar|seek-slider|track-progress)$/.test(attr(x,'data-testid')) ||
    (x.closest(scope) && /^(position|progress)$/.test(label(x))) || !!stamp(x)));
  const timeGroup=resolve(directTime.concat(timelines).filter(x=>!unrelated(x)),
    x=>allowed(x)&&!x.readOnly&&attr(x,'aria-readonly')!=='true');
  const time=timeGroup.node;
  const copies=[prevGroup.total,prevGroup.enabled,timeGroup.total,timeGroup.enabled].map(n=>Math.min(999,n)).join('/');
  const times=stamp(time);
  const media = all('audio,video').filter(x=>x.readyState>0 && !x.ended && !x.muted && x.volume>0);
  const playing=media.filter(x=>!x.paused);
  const m=playing.length===1?playing[0]:(media.length===1?media[0]:null);
  function seconds(id){
    const node=find('[data-testid="'+id+'"]');
    const text=node && node.textContent.trim();
    if(!text || !/^([0-9]+:){1,2}[0-5][0-9]$/.test(text))return 0;
    return text.split(':').reduce((n,x)=>60*n+Number(x),0);
  }
  const duration=times?times[1]:seconds('playback-duration');
  const length=m && Number.isFinite(m.duration)?m.duration:duration;

  const ranges=m && m.seekable;
  const validMedia=!!(m && Number.isFinite(m.duration) && length>0 && ranges && ranges.length);
  const native=!!(validMedia && (!time || (!time.readOnly && attr(time,'aria-readonly')!=='true')) && (allowed(time) || (!time && m.controls && visible(m))));
  const slider=!!(allowed(time) && time.tagName==='INPUT' && !time.readOnly && attr(time,'aria-readonly')!=='true' && Number.isFinite(Number(time.value)) && Number.isFinite(Number(time.max)) && Number(time.max)>Number(time.min||0));
  const min=slider?Number(time.min||0):0,span=slider?Number(time.max)-min:0;
  const position=m?m.currentTime:times?times[0]:seconds('playback-position');
  const ratio=slider?(Number(time.value)-min)/span:length>0?position/length:0;
  const pos=slider && length>0?ratio*length:position;
  const seek=slider||native;
  const session=navigator.mediaSession;
  const meta=session && session.metadata;
  const title=meta && meta.title?(meta.title+(meta.artist?' · '+meta.artist:'')).slice(0,100):'';
  const action=label(toggle);
  const active=/^(play|resume|pause)( |$)/.test(action)?action.startsWith('pause'):
    m?!m.paused:!!(session&&session.playbackState==='playing');
  const play=toggle?allowed(toggle):!!m;
  if(['play','pause','check'].includes(command)){
    const btn=toggle;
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
  const reason=!play&&!seek?'Open the website player':!seek?(time&&!allowed(time)?'Seek disabled by page':'No accessible seek bar'):(!allowed(next)||!allowed(prev))?'Track buttons limited':'Drag to seek';
  const skipBack=!!allowed(prev),skipForward=!!allowed(next);
  const showDock=!!(play||seek||skipBack||skipForward);
  const showJumps=!!(seek&&length>0);
  const diagnostic=[candidates.length,controls.length,rows.length,all('audio,video').length,
    all('iframe').length,Number(!!time),Number(!!(time&&allowed(time))),Number(!!(session&&session.playbackState==='playing'))]
    .map(n=>Math.min(999,n)).join('/');
  const probe=[known.length,matched.length,candidates.filter(b=>!!label(b)).length,
    candidates.filter(b=>!!b.querySelector && !!b.querySelector('svg')).length,
    all('input[type="range"],[role="slider"]').length,all('iframe').filter(visible).length]
    .map(n=>Math.min(999,n)).join('/');
  const mode=timeGroup.enabled>1?'ambiguous':!time?(rangesOnPage.length?'unknown':'none'):!allowed(time)?'disabled':slider?'range':native?'media':'display';
  const prior=prevGroup.enabled>1?'ambiguous':!prev?'absent':allowed(prev)?'ready':'disabled';
  return {copies,mode,prior,probe,diagnostic,showDock,showJumps,title,active,play,prev:!!allowed(prev),next:!!allowed(next),seek,ratio,length,pos,note,flags,reason};
})
