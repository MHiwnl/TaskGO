/* ---------- ROTEADOR ---------- */
let route={page:'home',sub:'',q:{}};
function parseHash(){
  const raw=location.hash.replace(/^#\/?/,'');
  const [pathPart,queryPart]=raw.split('?');
  const parts=pathPart.split('/').filter(Boolean);
  const q={};
  if(queryPart)queryPart.split('&').forEach(kv=>{const[a,b]=kv.split('=');q[decodeURIComponent(a)]=decodeURIComponent(b||'');});
  let page=parts[0]||'home',sub=parts[1]||'',id=parts[2]||'';
  /* URLs intuitivas que as pessoas digitam ou compartilham, mas que não são páginas próprias: levam à página real em vez de cair na home. */
  if(page==='faq'){page='ajuda';sub='';id='';}
  else if(page==='cadastro'){page='entrar';sub='';id='';if(!q.tipo)q.tipo='cliente';}/* abre já em "criar conta", não no login */
  /* Endereços antigos: o uso saiu do painel e de Contratar para a área (#/app). O painel tem duas telas: Perfil (#/painel) e Configurações (#/painel/config). */
  if(page==='painel'&&sub&&sub!=='config'){page='app';}
  else if(page==='contratar'){page='app';id='';sub='contratar';}
  return {page,sub,id,q};
}
function go(path){location.hash=path;}
window.addEventListener('hashchange',()=>{
  route=parseHash();
  const trocar=()=>{window.scrollTo({top:0,behavior:'instant'});render();const alvo=document.getElementById('conteudo')||document.querySelector('#root h1');if(alvo){alvo.setAttribute('tabindex','-1');alvo.focus({preventScroll:true});}};
  /* Transição curta entre páginas onde o navegador oferece; nos outros, a troca é direta. */
  if(!document.startViewTransition){trocar();return;}
  /* Duas trocas seguidas cancelam a transição anterior; isso é esperado e não é erro. */
  const t=document.startViewTransition(trocar);
  t.ready.catch(()=>{});t.finished.catch(()=>{});
});

