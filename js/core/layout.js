/* ---------- LAYOUT ---------- */
const NAV=[['home','Início'],['servicos','Serviços'],['como-funciona','Como Funciona'],['profissionais','Para Profissionais'],['sobre','Quem Somos'],['planos','Preços']];
function themeBtn(){
  const dark=document.documentElement.getAttribute('data-theme')==='dark';
  const rotulo=dark?'Usar tema claro':'Usar tema escuro';
  return '<button class="icon-btn" data-fk="tema" data-click="toggleTheme" title="'+rotulo+'" aria-label="'+rotulo+'">'+ic(dark?'sun':'moon')+'</button>';
}
function bellBtn(){
  const unreadCount=me()?myNotifs().filter(n=>!n.read).length:0;
  return '<a class="icon-btn" href="#/app/notificacoes" title="Notifica\u00e7\u00f5es" aria-label="Notifica\u00e7\u00f5es, '+unreadCount+' n\u00e3o lidas" style="position:relative">'+ic('bell')+(unreadCount?'<span style="position:absolute;top:-4px;right:-5px;min-width:17px;height:17px;padding:0 4px;border-radius:999px;background:var(--brand);color:#fff;font-size:10px;font-weight:700;display:grid;place-items:center">'+(unreadCount>9?'9+':unreadCount)+'</span>':'')+'</a>';
}
/* Botões globais do painel: fazem parte do dash, em todas as telas dele. */
function dashTools(){return '<div class="dash-tools"><a class="btn btn-ghost btn-sm voltar-site" href="#/home">'+ic('arrowLeft')+'Voltar ao site</a><span class="dash-tools-acoes">'+themeBtn()+bellBtn()+'</span></div>';}
/* Selo de estado do recurso: diz se algo já funciona, funciona em parte ou está planejado. */
const STATUS_TAGS={ok:['Funciona','estado-ok'],parcial:['Parcial','estado-parcial'],espera:['Pronto, sem pedidos ainda','estado-espera'],plan:['Planejado','estado-plan']};
function statusTag(k,rotulo){const s=STATUS_TAGS[k]||STATUS_TAGS.plan;return '<span class="estado '+s[1]+'">'+(rotulo||s[0])+'</span>';}
/* Título em duas vozes: itálico leve e negrito. */
/* Título de seção de uma voz só: para as seções que não são o topo nem a segunda seção da página. */
function titulo(texto,nivel){const n=nivel||2;return '<h'+n+' class="secao-titulo">'+texto+'</h'+n+'>';}
function duo(leve,forte,nivel,cls){const n=nivel||2;return '<h'+n+' class="duo'+(cls?' '+cls:'')+'"><span>'+leve+'</span> <strong>'+forte+'</strong></h'+n+'>';}
/* Ação pública: texto com seta em círculo. */
function linkSeta(href,texto,forte){return '<a class="seta'+(forte?' seta-forte':'')+'" href="'+href+'"><span>'+texto+'</span><i>'+ic('arrow')+'</i></a>';}
/* Seção da página: o rótulo vira o nome da região para leitores de tela. */
function folha(rotulo,html,cls){return '<section class="folha'+(cls?' '+cls:'')+'" aria-label="'+rotulo+'"><div class="wrap folha-in"><div class="folha-corpo">'+html+'</div></div></section>';}
/* Marca: símbolo original da TaskGO e o nome ao lado ("Task" na cor do texto, "GO" no azul da marca). */
function marca(){return '<a href="#/home" class="logo" aria-label="TaskGO, ir para o início"><img class="logo-simbolo" src="assets/marca/taskgo-simbolo-96.png" alt="" width="32" height="32"><span class="lt" aria-hidden="true">Task<b>GO</b></span></a>';}
function header(){
  /* O painel não usa a barra do site. */
  if(route.page==='painel')return '';
  const u=me();
  const links=NAV.map(([p,l])=>'<a href="#/'+p+'" class="'+(route.page===p?'active':'')+'"'+(route.page===p?' aria-current="page"':'')+'>'+l+'</a>').join('');
  return '<header class="site"><div class="wrap"><nav class="nav" aria-label="Principal">'+
    marca()+
    '<div class="nav-links">'+links+'</div>'+
    '<div class="nav-right">'+
      themeBtn()+
      (u
        ? bellBtn()+
          menuConta(u)
        : '<a class="btn btn-ghost btn-sm" href="#/entrar">'+ic('user')+' Entrar</a>'+
          '<a class="btn btn-ghost btn-sm nav-participar" href="#/entrar?tipo=profissional">Criar conta</a>')+
      '<button class="icon-btn burger" id="burger" aria-label="Abrir menu" aria-expanded="false" aria-controls="mnav" data-click="toggleMenu">'+ic('menu')+'</button>'+
    '</div></nav></div></header>'+
    '<nav class="mobile-nav" id="mnav" aria-label="Menu">'+NAV.map(([p,l])=>'<a href="#/'+p+'" data-click="toggleMenu">'+l+'</a>').join('')+
            (u?'<a href="#/app" data-click="toggleMenu">Minha área</a><a href="#/painel" data-click="toggleMenu">Perfil</a><a href="#" data-click="sairMenuMobile" data-com="ev">Sair da conta</a>':'<a href="#/entrar" data-click="toggleMenu">Entrar / Criar conta</a>')+
      '<a href="#/ajuda" data-click="toggleMenu">Ajuda</a><a href="#/contato" data-click="toggleMenu">Contato</a></nav>';
}
/* Menu da conta no cabeçalho: o nome abre as opções Painel e Sair. */
function menuConta(u){
  const nome=esc(String(u.name||'Minha conta').trim().split(/\s+/)[0]);
  return '<div class="conta"><span id="contaContexto" class="leitor">Conta de '+esc(u.name||'')+'</span>'+
    '<button type="button" class="btn btn-ghost btn-sm conta-botao" id="contaBotao" data-fk="conta" aria-haspopup="menu" aria-expanded="false" aria-controls="contaMenu" aria-describedby="contaContexto" data-click="alternarMenuConta"><span aria-hidden="true">'+avatar(u,22)+'</span><span class="conta-nome">'+nome+'</span>'+ic('chevDown')+'</button>'+
    '<div class="conta-menu" id="contaMenu" role="menu" aria-labelledby="contaBotao" hidden>'+
      (route.page==='app'?'':'<a role="menuitem" href="#/app" data-click="fecharMenuConta">'+ic('grid')+(u.role==='administrador'?'Administração':'Minha área')+'</a>')+
      (route.page==='painel'&&route.sub!=='config'?'':'<a role="menuitem" href="#/painel" data-click="fecharMenuConta">'+ic('user')+'Perfil</a>')+
      (route.page==='painel'&&route.sub==='config'?'':'<a role="menuitem" href="#/painel/config" data-click="fecharMenuConta">'+ic('cog')+'Configurações</a>')+
      '<button type="button" role="menuitem" data-click="sairConta">'+ic('logout')+'Sair da conta</button>'+
    '</div></div>';
}
function alternarMenuConta(forcar){
  const menu=$('#contaMenu'),botao=$('#contaBotao');if(!menu||!botao)return;
  const abrir=forcar===undefined?menu.hidden:forcar;
  menu.hidden=!abrir;botao.setAttribute('aria-expanded',String(abrir));
  if(abrir)menu.querySelector('[role=menuitem]')?.focus();
}
function fecharMenuConta(){alternarMenuConta(false);}
document.addEventListener('click',e=>{if(!e.target.closest('.conta'))fecharMenuConta();});
/* Contratar exige conta: sem login, um aviso animado explica o motivo e leva para Entrar. */
const AVISO_CONTRATAR_MS=1600;
let avisoContratarAtivo=false;
function avisarLoginParaContratar(origem){
  if(avisoContratarAtivo)return;
  avisoContratarAtivo=true;
  const reduzido=matchMedia('(prefers-reduced-motion: reduce)').matches;
  const espera=reduzido?900:AVISO_CONTRATAR_MS;
  const aviso=document.createElement('div');
  aviso.className='aviso-login';aviso.setAttribute('role','status');
  aviso.style.setProperty('--espera',espera+'ms');
  aviso.innerHTML='<div class="aviso-login-topo">'+ic('lock')+'<div><b>Para contratar, entre na sua conta.</b><span>Levando você para Entrar...</span></div></div><i class="aviso-login-barra" aria-hidden="true"></i>';
  document.body.appendChild(aviso);
  /* Ancora o aviso logo abaixo do link clicado; no celular, ocupa a largura da tela. */
  const r=origem&&origem.getBoundingClientRect();
  if(r&&r.width&&innerWidth>560){const largura=300;aviso.style.left=Math.max(12,Math.min(innerWidth-largura-12,r.left+r.width/2-largura/2))+'px';aviso.style.top=(r.bottom+10)+'px';aviso.style.setProperty('--seta',(r.left+r.width/2-parseFloat(aviso.style.left))+'px');}
  else aviso.classList.add('aviso-login-largo');
  if($('#mnav')?.classList.contains('open'))toggleMenu();
  setTimeout(()=>{aviso.classList.add('saindo');go('/entrar?next=app/contratar');},espera);
  setTimeout(()=>{aviso.remove();avisoContratarAtivo=false;},espera+260);
}
document.addEventListener('click',e=>{
  const link=e.target.closest('a[href="#/contratar"],a[href="#/app/contratar"]');
  if(!link||me())return;
  e.preventDefault();
  avisarLoginParaContratar(link);
});
document.addEventListener('keydown',e=>{
  const menu=$('#contaMenu');if(!menu||menu.hidden)return;
  const itens=[...menu.querySelectorAll('[role=menuitem]')],i=itens.indexOf(document.activeElement);
  if(e.key==='Escape'){e.preventDefault();fecharMenuConta();$('#contaBotao')?.focus();}
  else if(e.key==='ArrowDown'){e.preventDefault();itens[(i+1)%itens.length].focus();}
  else if(e.key==='ArrowUp'){e.preventDefault();itens[(i-1+itens.length)%itens.length].focus();}
  else if(e.key==='Tab')fecharMenuConta();
});
function toggleMenu(){
  const m=$('#mnav'),b=$('#burger');if(!m)return;
  const aberto=m.classList.toggle('open');
  if(b){b.setAttribute('aria-expanded',String(aberto));b.setAttribute('aria-label',aberto?'Fechar menu':'Abrir menu');}
}
document.addEventListener('keydown',e=>{if(e.key==='Escape'&&$('#mnav')?.classList.contains('open')){toggleMenu();$('#burger')?.focus();}});

function footer(){
  return '<footer class="site azul"><div class="wrap">'+
  '<div class="foot-grid">'+
    '<div class="foot-brand">'+marca()+
      '<p>Profissionais verificados da sua região, do pedido ao pagamento, num lugar só.</p></div>'+
    '<div><h2>serviços</h2><div class="foot-links">'+SERVICES.slice(0,6).map(s=>'<a href="#/servicos/'+s.id+'">'+s.n+'</a>').join('')+'</div></div>'+
    '<div><h2>TaskGO</h2><div class="foot-links">'+
      '<a href="#/sobre">Quem somos</a><a href="#/como-funciona">Como funciona</a><a href="#/profissionais">Para profissionais</a><a href="#/planos">Preços</a><a href="#/seguranca">Segurança</a><a href="#/contato">Contato</a></div></div>'+
    '<div><h2>suporte</h2><div class="foot-links">'+
      '<a href="#/ajuda">Perguntas frequentes</a><a href="#/legal/termos">Termos de uso</a><a href="#/legal/privacidade">Privacidade</a><a href="#/legal/cancelamento">Cancelamento</a><a href="#/acessibilidade">Acessibilidade</a></div></div>'+
  '</div>'+
  '<div class="foot-bottom"><span>© '+new Date().getFullYear()+' TaskGO · Recife/PE</span><span>taskgo.adm@gmail.com</span></div>'+
  '</div></footer>';
}


acoes({toggleTheme,toggleMenu,alternarMenuConta,fecharMenuConta,sairMenuMobile(ev){ev.preventDefault();toggleMenu();logout()},sairConta(){logout()}});
