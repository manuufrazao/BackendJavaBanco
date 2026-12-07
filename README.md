# Banco Aurora

Aplicacao web local com API Java e persistencia PostgreSQL.

## Requisitos

- Java 17 ou superior
- PostgreSQL
- Acesso a internet na primeira execucao (para baixar Maven e dependencias)

Crie o banco uma vez no PostgreSQL:

```sql
CREATE DATABASE banco_digital;
```

## Executar no PowerShell

Configure as variaveis de ambiente na mesma janela do PowerShell:

```powershell
$env:BANK_DB_URL = "jdbc:postgresql://localhost:5432/banco_digital"
$env:BANK_DB_USER = "seu_usuario"
$env:BANK_DB_PASSWORD = "sua_senha"
.\mvnw.cmd compile exec:java
```

Na primeira inicializacao, a aplicacao cria as tabelas `clientes`, `contas` e
`movimentacoes`. Abra `http://127.0.0.1:8080` se o navegador nao abrir sozinho.
As credenciais ficam fora do codigo, nas variaveis de ambiente.

O servidor escuta apenas em `127.0.0.1`. Esta aplicacao didatica nao implementa
login e nao deve ser exposta a uma rede publica.
