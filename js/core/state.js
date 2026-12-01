/* ---------- ESTADO ---------- */
/* Tipos de conta: cada papel tem o seu; nenhum vira cliente por falta de outro. */
const TIPOS_CONTA=['cliente','profissional','administrador','moderador','financeiro','suporte'];
const TIPOS_EQUIPE=['administrador','moderador','financeiro','suporte'];
const NOME_TIPO={cliente:'Cliente',profissional:'Profissional',administrador:'Administrador',moderador:'Moderador',financeiro:'Financeiro',suporte:'Suporte'};
const ehEquipe=u=>!!u&&TIPOS_EQUIPE.includes(u.role);
const ehCliente=u=>!!u&&u.role==='cliente';
const S=Store.load();
const me=()=>S.users.find(u=>u.id===S.session)||null;
const proById=id=>S.pros.find(p=>p.id===id)||S.users.find(u=>u.proId===id)||null;
function clientOf(o){
  /* Sem e-mail no pedido (o profissional não o recebe antes da confirmação), '' casaria com qualquer conta sem e-mail. */
  const email=String(o.clientEmail||'').toLowerCase();
  return S.users.find(u=>u.id===o.clientId||(email&&String(u.email||'').toLowerCase()===email))||(S.clients||[]).find(c=>c.id===o.clientId)||
     {id:o.clientId,name:o.clientName||'Cliente',phone:o.clientPhone||'',address:o.address,since:null,photo:fotoDoPedido(o.clientUid,o.clientTemFoto)};
}
function fotoDoPedido(uid,tem){return uid&&tem&&typeof API_BASE_URL!=='undefined'?API_BASE_URL+'/api/fotos/'+encodeURIComponent(uid):null;}
/* Quem está logado atende este pedido: profissional, ou quem aceitou uma ajuda rápida. */
function souAtendente(o){const u=me();if(!u||!o)return false;return (!!o.proEmail&&String(o.proEmail).toLowerCase()===String(u.email||'').toLowerCase())||(!!u.proId&&o.proId===u.proId);}
function ladoAtende(o){const u=me();return !!u&&(u.role==='profissional'||souAtendente(o));}
/* quem aparece do outro lado do pedido, do ponto de vista de quem está logado */
function counterpart(o){const u=me();if(u&&ladoAtende(o))return clientOf(o);
  const base=S.users.find(x=>x.email&&x.email.toLowerCase()===String(o.proEmail||'').toLowerCase())||S.pros.find(x=>x.id===o.proId)||{name:o.proName||o.professionalName||'Profissional'};
  const foto=fotoDoPedido(o.proUid,o.proTemFoto);return foto&&!base.photo?Object.assign({},base,{photo:foto}):base;}
function counterLabel(o){const u=me();return (u&&(o?ladoAtende(o):u.role==='profissional'))?'Cliente':(o&&o.service==='ajuda'?'Quem ajuda':'Profissional');}
function myNotifs(){
  if(!DEMO_MODE)return S.notifs||[];
  const u=me();if(!u)return[];
  const createdAt=Number(u.since)||0;
  return S.notifs.filter(n=>{
    if(n.userId)return n.userId===u.id;
    if(n.for&&n.for!==u.role)return false;
    // Avisos antigos de demonstração não devem aparecer para contas criadas depois deles.
    return !createdAt||!n.ts||Number(n.ts)>=createdAt;
  }).sort((a,b)=>(b.ts||0)-(a.ts||0));
}
function notifyUser(userId,t,d,meta={}){
  if(!DEMO_MODE)return null;
  if(!userId||!S.users.some(u=>u.id===userId))return null;
  if(meta.type&&meta.orderId&&S.notifs.some(n=>n.userId===userId&&n.type===meta.type&&n.orderId===meta.orderId))return null;
  const n=Object.assign({id:uid(),userId,t,d,ts:Date.now(),read:false},meta);
  S.notifs.unshift(n);S.notifs=S.notifs.slice(0,200);Store.save();return n;
}
function notifyRole(role,t,d,meta={}){
  if(!DEMO_MODE)return null;
  if(meta.type&&meta.orderId&&S.notifs.some(n=>n.for===role&&n.type===meta.type&&n.orderId===meta.orderId))return null;
  const n=Object.assign({id:uid(),for:role,t,d,ts:Date.now(),read:false},meta);
  S.notifs.unshift(n);S.notifs=S.notifs.slice(0,200);Store.save();return n;
}
function notifyOrderOther(o,t,d,meta={}){
  if(!DEMO_MODE)return null;
  const u=me();if(!u||!o)return null;
  const other=u.role==='profissional'
    ?S.users.find(x=>x.role==='cliente'&&x.id===o.clientId)
    :S.users.find(x=>x.role==='profissional'&&x.proId===o.proId);
  return other?notifyUser(other.id,t,d,Object.assign({orderId:o.id,route:'/app/pedido/'+o.id},meta)):null;
}
async function markNotifRead(id){
  const n=myNotifs().find(x=>x.id===id);if(!n)return;
  if(!DEMO_MODE){try{await marcarNotificacaoLida(id);}catch(error){toast(error.message||'Falha ao atualizar a notificacao.','err');return false;}}
  n.read=true;Store.save();
  return true;
}
/* Abrir uma notificação: vai para onde ela fala (pedido, obra, conversa, carteira, situação da conta, filas da equipe);
   sem destino, mostra o aviso inteiro num cartão. */
async function openNotif(id){
  const n=myNotifs().find(x=>x.id===id);if(!n)return;
  if(!n.read){if(!DEMO_MODE&&!await markNotifRead(id))return;n.read=true;Store.save();}
  const destino=typeof rotaDaNotif==='function'?rotaDaNotif(n):n.route;
  if(destino){if(typeof chatAtivo!=='undefined'&&/^\/app\/mensagens/.test(destino)&&n.pedidoId)chatAtivo=n.pedidoId;go(destino);return;}
  render();
  openModal('<div class="modal-head"><div><h3>'+esc(n.t||'Notificação')+'</h3><p>'+dt(n.ts)+'</p></div><button class="icon-btn" aria-label="Fechar" data-click="fecharModal">'+ic('x')+'</button></div>'+
    '<p class="t2" style="white-space:pre-line">'+esc(n.d||'')+'</p><div class="pag-form-acoes"><button class="btn btn-primary" data-click="fecharModal">Entendi</button></div>');
}
async function markAllNotifsRead(){
  if(!DEMO_MODE){try{await marcarTodasNotificacoesLidas();}catch(error){toast(error.message||'Falha ao atualizar as notificacoes.','err');return;}}
  myNotifs().forEach(n=>n.read=true);Store.save();render();
}
async function saveUser(patch){
  const u=me();if(!u)return false;
  const seguro={...patch};delete seguro.pass;
  if(DEMO_MODE){Object.assign(u,seguro);Store.save();return true;}
  const permitido=new Set(['name','cpf','phone','city','address','bio','service','birth','photo','notif','pixKey','addresses']);
  const invalidos=Object.keys(seguro).filter(key=>!permitido.has(key));
  if(invalidos.length)throw new Error('Não foi possível salvar estes campos: '+invalidos.join(', '));
  if(!String(u.id).startsWith('db_'))throw new Error('A sessão persistida não foi confirmada pelo servidor.');
  const server={nome:seguro.name??u.name,cpf:seguro.cpf??u.cpf,telefone:seguro.phone??u.phone,cidade:seguro.city??u.city,endereco:seguro.address??u.address,bio:seguro.bio??u.bio,service:seguro.service??u.service,birth:seguro.birth??u.birth};
  const profile=await fetch(API_BASE_URL+'/api/auth/perfil',{method:'PUT',headers:{'Content-Type':'application/json'},body:JSON.stringify(server)});
  if(!profile.ok)throw new Error('Não foi possível salvar o perfil no servidor (HTTP '+profile.status+').');
  const extras={profile:{photo:seguro.photo??u.photo,notif:seguro.notif??u.notif,pixKey:seguro.pixKey??u.pixKey,addresses:seguro.addresses??u.addresses??[]}};
  const extraResponse=await fetch(API_BASE_URL+'/api/auth/dados',{method:'PUT',headers:{'Content-Type':'application/json'},body:JSON.stringify({dados:extras})});
  if(!extraResponse.ok)throw new Error('Perfil salvo, mas as preferências não foram confirmadas pelo servidor.');
  Object.assign(u,seguro);Store.save();
  if(u.role==='profissional'&&seguro.service)await carregarProfissionaisPersistidos();
  return true;
}

/* ---------- TEMA ---------- */
function applyTheme(t){document.documentElement.setAttribute('data-theme',t);}
/* Escuro por padrão; a escolha da pessoa fica guardada neste navegador. */
const TEMA_SALVO=(()=>{try{return localStorage.getItem('taskgo-tema');}catch(e){return null;}})();
applyTheme(TEMA_SALVO==='light'?'light':'dark');
/* Troca de tema: o tema novo se abre em círculo a partir do botão clicado. */
function toggleTheme(){
  const raiz=document.documentElement;
  const proximo=raiz.getAttribute('data-theme')==='dark'?'light':'dark';
  const trocar=()=>{applyTheme(proximo);try{localStorage.setItem('taskgo-tema',proximo);}catch(e){}render();};
  if(!document.startViewTransition){trocar();return;}
  const reduzido=matchMedia('(prefers-reduced-motion: reduce)').matches;
  const botao=document.activeElement?.dataset?.fk==='tema'?document.activeElement:document.querySelector('[data-fk="tema"]');
  const caixa=botao?.getBoundingClientRect();
  const x=caixa?caixa.left+caixa.width/2:innerWidth-40,y=caixa?caixa.top+caixa.height/2:40;
  const raio=Math.hypot(Math.max(x,innerWidth-x),Math.max(y,innerHeight-y));
  raiz.classList.add('tema-trocando');
  const transicao=document.startViewTransition(trocar);
  transicao.ready.then(()=>{
    if(reduzido)return;
    raiz.animate({clipPath:['circle(0px at '+x+'px '+y+'px)','circle('+raio+'px at '+x+'px '+y+'px)']},
      {duration:720,easing:'cubic-bezier(.65,0,.25,1)',pseudoElement:'::view-transition-new(root)'});
  }).catch(()=>{});
  transicao.finished.catch(()=>{}).finally(()=>raiz.classList.remove('tema-trocando'));
}

acoes({fecharModal(){closeModal()}});
