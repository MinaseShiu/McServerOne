(function(){
var $=function(s){return document.querySelector(s)};
var root=document.documentElement;
$('#theme').onclick=function(){var d=root.dataset.theme==='dark'?'light':'dark';root.dataset.theme=d;try{localStorage.setItem('theme',d)}catch(e){}};
var side=$('#side'),scrim=$('#scrim');
function closeMenu(){side.classList.remove('open');scrim.classList.remove('open')}
$('#menu').onclick=function(){side.classList.toggle('open');scrim.classList.toggle('open')};scrim.onclick=closeMenu;
// outline highlight
var links=[].slice.call(document.querySelectorAll('.outline a'));
var heads=links.map(function(a){return document.getElementById(decodeURIComponent(a.getAttribute('href').slice(1)))});
function spy(){var y=window.scrollY+90,cur=-1;heads.forEach(function(h,i){if(h&&h.offsetTop<=y)cur=i});links.forEach(function(a,i){a.classList.toggle('on',i===cur)})}
addEventListener('scroll',spy,{passive:true});spy();
// search
var modal=$('#search'),q=$('#q'),res=$('#results'),data=null,sel=0;
function esc(s){return s.replace(/[&<>]/g,function(c){return{'&':'&amp;','<':'&lt;','>':'&gt;'}[c]})}
function open(){modal.hidden=false;q.value='';res.innerHTML='';q.focus();if(!data)fetch('assets/search.json').then(function(r){return r.json()}).then(function(d){data=d})}
function close(){modal.hidden=true}
$('#search-open').onclick=open;modal.onclick=function(e){if(e.target===modal)close()};
addEventListener('keydown',function(e){
 if(e.key==='/'&&modal.hidden&&!/INPUT|TEXTAREA/.test(document.activeElement.tagName)){e.preventDefault();open()}
 else if(e.key==='Escape')close();
 else if(!modal.hidden&&(e.key==='ArrowDown'||e.key==='ArrowUp')){var a=res.querySelectorAll('a');if(!a.length)return;e.preventDefault();sel=(sel+(e.key==='ArrowDown'?1:-1)+a.length)%a.length;a.forEach(function(x,i){x.classList.toggle('sel',i===sel)})}
 else if(!modal.hidden&&e.key==='Enter'){var s=res.querySelector('a.sel')||res.querySelector('a');if(s)location.href=s.href}
});
q.oninput=function(){
 var k=q.value.trim().toLowerCase();res.innerHTML='';sel=0;if(!k||!data)return;
 var out=[];data.forEach(function(p){var t=p.t.toLowerCase().indexOf(k),x=p.x.toLowerCase().indexOf(k);if(t<0&&x<0)return;
  var sn=x<0?p.x.slice(0,60):p.x.slice(Math.max(0,x-24),x+60);
  var re=new RegExp(k.replace(/[.*+?^${}()|[\]\\]/g,'\\$&'),'gi');
  out.push({s:(t>=0?2:0)+(x>=0?1:0),h:'<a href="'+p.u+'"><b>'+esc(p.t)+'</b><small>'+esc(sn).replace(re,function(m){return'<mark>'+m+'</mark>'})+'…</small></a>'})});
 out.sort(function(a,b){return b.s-a.s});res.innerHTML=out.map(function(o){return o.h}).join('')||'<p style="padding:10px;color:var(--muted)">没有找到相关内容</p>';
 var f=res.querySelector('a');if(f)f.classList.add('sel')};
})();
