# Testes automatizados do TaskGo

## Comandos

Na raiz, execute os testes JavaScript do frontend:

```powershell
node --test tests/*.test.cjs
```

Valide também a sintaxe dos arquivos de produção:

```powershell
Get-ChildItem js -Recurse -Filter '*.js' | ForEach-Object { node --check $_.FullName }
```

Para a API, com JDK 17 e Maven 3.9 ou superior:

```powershell
cd backend
mvn test
```

Para executar apenas o teste JPA isolado:

```powershell
mvn -Dtest=UsuarioRepositoryIntegrationTest test
```

### Testes no PostgreSQL real

Os testes com nome `*PostgresTest` só rodam contra um Postgres de verdade; na suíte normal (H2) eles são pulados. Com o TaskGO no ar (`.\scripts\iniciar.ps1`):

```powershell
.\scripts\testar-postgres.ps1
```

O script cria um banco vazio `taskgo_corrida` no Postgres do docker-compose (o `taskgo_db` não é tocado), aplica todas as migrações Flyway, valida o esquema com o Hibernate, roda os testes e apaga o banco no fim. Hoje ele cobre:

- **Migrações:** as migrações V1 em diante aplicam num banco vazio e batem com as entidades (`ddl-auto=validate`).
- **Corridas de dinheiro** (`CorridaDinheiroPostgresTest`): várias liberações do mesmo repasse ao mesmo tempo creditam o profissional uma vez só, sem deadlock; o mesmo resgate disparado várias vezes ao mesmo tempo manda um Pix só; e a segunda transação espera a primeira e depois não reserva nada. Com as travas removidas, o teste falha (8 Pix em vez de 1; deadlock na liberação).

A suíte Node e toda a suíte Maven são executadas por `.github/workflows/testes.yml` em cada push e pull request. A pipeline falha se qualquer teste falhar e também verifica a sintaxe JavaScript.

## Cobertura existente

O backend usa JUnit 5, Mockito, Spring Boot Test, MockMvc e Spring Security Test via `spring-boot-starter-test` e `spring-security-test`. Os testes atuais cobrem autenticação e sessão, segurança HTTP, CORS, pedidos e oportunidades, mensagens, notificações, localização, contatos, recuperação de senha e regras do financeiro. Há testes unitários de serviços e testes MVC que exercitam endpoints com dependências simuladas.

`UsuarioRepositoryIntegrationTest` usa H2 em memória, isolado por execução, para verificar gravação e consulta JPA e rejeição de e-mail duplicado. O frontend não usa framework de componentes; os testes usam `node:test` e `vm`, sem dependências adicionais, para validar configuração da API, sanitização do armazenamento e falhas ao persistir pedidos e mensagens.

## Limites conhecidos

- A suíte H2 não valida compatibilidade com PostgreSQL. A suíte `*PostgresTest` cobre as migrações e as corridas de dinheiro, mas roda só na máquina (`.\scripts\testar-postgres.ps1`), não no GitHub Actions; as demais consultas seguem validadas só no H2.
- Não há suíte Playwright/E2E configurada; fluxos completos no navegador e integração conjunta frontend/API não foram validados.
- Pagamentos e login social não possuem integração real habilitada. Os testes locais não representam cobranças, webhooks ou autenticação de provedores.
- E-mail de recuperação não foi exercitado contra um servidor de captura. Os testes existentes verificam regras locais e controllers isoladamente.
- Não há relatório de cobertura configurado; a porcentagem de cobertura não foi medida.

Execute os testes com dados fictícios. Não configure credenciais de produção como banco de teste.
