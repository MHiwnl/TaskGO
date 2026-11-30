/* ---------- AÇÕES (sem JavaScript dentro do HTML) ----------
   Substitui os atributos de evento no HTML (on + nome do evento), para a CSP não precisar de 'unsafe-inline'.
   No HTML: data-click="nome" (ou data-input, data-change, data-submit, data-keydown, data-error, data-mouseenter...),
   data-args='[...]' com JSON.stringify passado por esc(), e data-com="valor|checked|el|ev" para anexar
   o valor do campo, o checkbox, o elemento ou o evento DEPOIS dos args.
   Só roda função registrada com acoes({nome:fn}): HTML injetado não chama outra função global. */
const ACOES=Object.create(null);
function acoes(o){Object.assign(ACOES,o);}
function executarAcao(el,tipo,ev){
  const nome=el.dataset[tipo],fn=ACOES[nome];
  if(typeof fn!=='function'){console.error('Ação não registrada: '+nome);return;}
  let args=[];
  if(el.dataset.args){try{args=JSON.parse(el.dataset.args);}catch(e){console.error('data-args inválido em '+nome);return;}}
  if(!Array.isArray(args))args=[args];
  (el.dataset.com||'').split('|').filter(Boolean).forEach(c=>args.push(c==='valor'?el.value:c==='checked'?el.checked:c==='el'?el:c==='ev'?ev:undefined));
  return fn.apply(el,args);
}
/* Eventos que borbulham: o mais próximo com o atributo responde. */
['click','input','change','submit','keydown','focusin','focusout','pointerdown','pointermove'].forEach(tipo=>{
  document.addEventListener(tipo,ev=>{
    const el=ev.target.closest&&ev.target.closest('[data-'+tipo+']');if(!el)return;
    /* Formulário nunca segue o envio padrão (senha na URL se a ação quebrar). */
    if(tipo==='submit')ev.preventDefault();
    /* Acima dele, quem tem data-sempre também responde (como o clique que sobe até o card).
       A lista sai antes da ação: se ela redesenhar a tela, o card ainda recebe o clique. */
    const acima=[];for(let p=el.parentElement&&el.parentElement.closest('[data-'+tipo+'][data-sempre]');p;p=p.parentElement&&p.parentElement.closest('[data-'+tipo+'][data-sempre]'))acima.push(p);
    executarAcao(el,tipo,ev);
    acima.forEach(p=>executarAcao(p,tipo,ev));
  });
});
/* Eventos que não borbulham: escuta na captura e só o próprio alvo responde (o filho não dispara o pai). */
['focus','blur','mouseenter','mouseleave','error','load'].forEach(tipo=>{
  document.addEventListener(tipo,ev=>{
    const el=ev.target;if(!el||!el.dataset||!el.dataset[tipo])return;
    executarAcao(el,tipo,ev);
  },true);
});
/* Ações genéricas usadas em vários arquivos. */
acoes({
  /* Enter ou espaço num elemento com role="button". */
  teclaAtiva(ev){if(ev.key==='Enter'||ev.key===' '){ev.preventDefault();this.click();}},
  semPadrao(ev){ev.preventDefault();}
});
