# Banquinho Manu — protótipo didático

Painel web local com backend Java 17 e persistência no Cloud Firestore. A interface tem quatro rotas: Visão geral, Usuários, Contas correntes e Saldos. O titular pode ser cadastrado junto com uma conta; depósitos e saques atualizam o saldo e registram uma movimentação.

> **Importante:** este projeto é uma demonstração educacional, não é um banco. Use somente dados fictícios. Ele não tem login nem autorização de usuários e não deve ser publicado na internet, usado para dinheiro real ou para guardar dados pessoais reais.

## Requisitos

- Java 17 ou superior
- Projeto Firebase com Cloud Firestore habilitado
- Internet na primeira compilação, para baixar as dependências Maven

## Configurar o Firebase

1. No Firebase Console, crie um projeto e habilite o Cloud Firestore no modo nativo.
2. Crie uma conta de serviço com as permissões mínimas necessárias e baixe a chave JSON.
3. Guarde essa chave fora da pasta do projeto. Nunca a inclua no Git, em `web/`, em capturas de tela ou em um aplicativo frontend.
4. No PowerShell, configure as variáveis de ambiente da sessão, substituindo os valores:

```powershell
$env:FIREBASE_PROJECT_ID = "id-do-seu-projeto"
$env:GOOGLE_APPLICATION_CREDENTIALS = "C:\caminho\seguro\firebase-service-account.json"
```

O SDK Admin do Firebase usa `GOOGLE_APPLICATION_CREDENTIALS` apenas no backend Java. Como o Admin SDK ignora as regras de acesso do cliente Firestore, a proteção depende das permissões IAM da conta de serviço e de um backend corretamente autenticado.

## Executar

No PowerShell:

```powershell
Set-Location "C:\caminho\para\GuardioesDaReliquia (1)\BackendJavaBanco"
.\mvnw.cmd compile exec:java
```

Abra `http://127.0.0.1:8080`. O servidor limita-se ao computador local. Para compilar sem iniciar o servidor:

```powershell
.\mvnw.cmd compile
```

## O que cada parte faz

- `Main.java`: lê as configurações do ambiente, inicia o Firestore e o servidor.
- `ServidorBanco.java`: publica a interface e as rotas HTTP `/api/accounts`; valida as entradas e envia JSON. Também aplica cabeçalhos de segurança básicos.
- `ContaRepositorio.java`: contrato de persistência usado pelo servidor.
- `persistence/FirestoreContaRepositorio.java`: implementa leitura, criação e movimentações no Firestore. Depósito/saque e gravação do histórico são feitos em uma transação do Firestore.
- `model/Conta.java`, `ContaCorrente.java` e `Cliente.java`: representam os dados e as regras básicas de conta/titular.
- `web/index.html`: estrutura das telas e formulários.
- `web/app.js`: roteador do navegador (rotas `#/overview`, `#/users`, `#/accounts` e `#/balances`), renderização, busca e chamadas à API. Os dados vindos do usuário são inseridos como texto, sem HTML executável.
- `web/styles.css`: layout adaptável para computador e celular.

O Java é usado no servidor porque pode validar as operações e falar com Firestore sem expor a credencial administrativa ao navegador. O JavaScript/HTML/CSS são usados apenas para apresentar e navegar pelas telas. A lista de usuários é derivada dos titulares das contas existentes; cadastrar um novo usuário cria também uma conta.

## API disponível

- `GET /api/accounts` — lista as contas.
- `POST /api/accounts` — cria titular e conta. Formulário: `name`, `cpf`, `phone`, `email`, `age`, `number`.
- `POST /api/accounts/{numero}/deposit` — deposita `amount`.
- `POST /api/accounts/{numero}/withdraw` — saca `amount`.

Os valores monetários são processados no Java com `BigDecimal`, evitando usar ponto flutuante binário para calcular saldos. O Firestore guarda contas em `accounts`, titulares em `clients` e o histórico de operações na subcoleção `accounts/{numero}/movimentacoes`.

## Segurança: o que falta antes de qualquer publicação

Os cabeçalhos HTTP desta demonstração ajudam a reduzir alguns riscos do navegador, mas **não substituem autenticação ou autorização**. Antes de disponibilizar o sistema a outras pessoas:

1. Integre Firebase Authentication e valide no backend o token de identidade em **todas** as rotas privadas.
2. Faça autorização no servidor por função e por titular; nunca confie em identificadores enviados pela tela.
3. Use uma conta de serviço dedicada, com IAM mínimo, proteja/rotacione a chave e prefira credenciais gerenciadas em produção.
4. Use HTTPS, gestão de segredos, logs sem CPF/senha/token, limites de requisições e alertas.
5. Valide formato e limites dos dados no servidor; proteja contra CSRF conforme o mecanismo de sessão escolhido.
6. Implemente auditoria, política de retenção, backup e recuperação; avalie requisitos legais (incluindo LGPD) antes de processar dados pessoais.
7. Para um banco de verdade, não implemente movimentação de dinheiro com este protótipo: são necessários controles, infraestrutura, processos regulatórios e revisão especializada.

Não há senha armazenada neste sistema. A classe `TelaLogin.java` é uma tela de terminal independente, não uma autenticação do site, e não deve ser considerada proteção.
