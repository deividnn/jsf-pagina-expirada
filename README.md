# jsf-pagina-expirada

Aplicação web Java/Jakarta Faces que demonstra o **tratamento global de expiração de sessão/view (`ViewExpiredException`)** durante requisições AJAX.

## O que o projeto faz

No Jakarta Faces (antigo JSF), quando a sessão HTTP do usuário expira e ele interage com um componente AJAX na página, o servidor lança uma `ViewExpiredException`. Sem um manipulador dedicado, o usuário pode ficar sem feedback visual ou receber uma resposta de erro genérica.

Este projeto resolve esse cenário da seguinte forma:

1. O `web.xml` define o tempo de expiração de sessão (`session-timeout`) em **1 minuto** para facilitar a demonstração.
2. A página `index.xhtml` exibe um **cronômetro regressivo de 1 minuto** sincronizado com `#{session.maxInactiveInterval}` e um formulário com o botão `ok` usando `<f:ajax render="@form" execute="@form"/>`. O botão inicia desabilitado enquanto a contagem está ativa e é habilitado automaticamente ao chegar em `00:00`.
3. O `faces-config.xml` registra a fábrica customizada `ViewExpiredExceptionHandlerFactory`, que envolve o `ExceptionHandler` padrão com o `ViewExpiredExceptionHandler`.
4. Quando ocorre uma `ViewExpiredException` (direta ou encapsulada em outra exceção), o `ViewExpiredExceptionHandler`:
   - registra um log informativo;
   - redireciona automaticamente o navegador para `error.jsf` (`error?faces-redirect=true`);
   - remove o evento da fila e finaliza a resposta com `renderResponse()`.
5. Demais exceções **não** são engolidas: permanecem na fila e são delegadas ao handler padrão do Jakarta Faces.
6. A página `error.xhtml` informa que a página expirou e oferece um link (`<h:link outcome="index"/>`) de retorno seguro para `/pagina-expirada/index.jsf`.

## Estrutura do Projeto

```text
jsf-pagina-expirada/
├── src/
│   ├── main/
│   │   ├── java/com/deividnn/paginaexpirada/exception/
│   │   │   ├── ViewExpiredExceptionHandler.java
│   │   │   └── ViewExpiredExceptionHandlerFactory.java
│   │   └── webapp/
│   │       ├── META-INF/context.xml          # Context path /pagina-expirada e BeanManager (Weld)
│   │       ├── WEB-INF/
│   │       │   ├── beans.xml                 # CDI 4.1 (bean-discovery-mode="annotated")
│   │       │   ├── faces-config.xml          # Registro da ExceptionHandlerFactory
│   │       │   └── web.xml                   # FacesServlet (*.jsf) e session-timeout (1 min)
│   │       ├── error.xhtml                   # Página exibida após expiração
│   │       └── index.xhtml                   # Página inicial com cronômetro de 1 min e botão AJAX
│   └── test/java/com/deividnn/paginaexpirada/
│       ├── exception/
│       │   ├── ViewExpiredExceptionHandlerFactoryTest.java
│       │   └── ViewExpiredExceptionHandlerTest.java
│       └── PaginaExpiradaIT.java             # Teste integrado (Tomcat 11 embarcado + HtmlUnit)
├── scripts/
│   ├── setup-env.ps1                         # Script Windows para instalar/verificar JDK 25 e Kiri
│   └── setup-env.sh                          # Script Linux (.deb/.rpm) para instalar/verificar JDK 25 e Kiri
├── .dockerignore
├── Dockerfile                                # Build multi-stage (Maven + Tomcat 11)
├── compose.yaml                              # Orquestração local com Kiri / Docker Compose
└── pom.xml
```

## Tecnologias e Versões

| Categoria | Tecnologia | Versão |
| :--- | :--- | :--- |
| **Linguagem / Runtime** | Java (Eclipse Temurin LTS) | `25` |
| **Servidor de Aplicação** | Apache Tomcat (`tomcat:11-jre25`) | `11.0.29` |
| **Jakarta Servlet API** | `jakarta.servlet:jakarta.servlet-api` | `6.1.0` |
| **Jakarta Faces API** | `jakarta.faces:jakarta.faces-api` | `4.1.1` |
| **Implementação Faces** | Eclipse Mojarra (`org.glassfish:jakarta.faces`) | `4.1.21` |
| **CDI (Tomcat 11)** | JBoss Weld (`org.jboss.weld.servlet:weld-servlet-shaded`) | `6.0.4.Final` |
| **Build Tool** | Apache Maven | `3.9+` |
| **Plugins Maven** | `compiler` / `war` / `surefire` / `failsafe` | `3.16.0` / `3.5.1` / `3.6.1` / `3.6.1` |
| **Testes Unitários** | JUnit Jupiter (`junit-bom`) + Mockito | `6.1.3` / `5.24.0` |
| **Testes Integrados** | HtmlUnit + Tomcat 11 Embarcado | `5.7.0` / `11.0.29` |
| **Container Runtime** | [Kiri](https://runkiri.com/) (compatível com Docker CLI & Compose) | `0.2.2+` |

## Pré-requisitos

- **Java 25 LTS** (Eclipse Temurin)
- **Apache Maven 3.9+** (para rodar build/testes localmente fora de container)
- **Kiri** ([runkiri.com](https://runkiri.com/)) para executar a aplicação em container

### Setup automático no Windows

Você pode instalar e verificar automaticamente o **JDK 25** e o **Kiri** executando:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\setup-env.ps1
```

> Na primeira instalação do Kiri no Windows, abra o aplicativo **Kiri** pelo Menu Iniciar para concluir a inicialização do engine WSL 2 e registrar o contexto `kiri`. Depois, revalide com:
>
> ```powershell
> powershell -ExecutionPolicy Bypass -File .\scripts\setup-env.ps1 -SkipInstall
> ```

### Setup automático no Linux

Para distribuições baseadas em `.deb` (Debian/Ubuntu) ou `.rpm` (Fedora/RHEL/openSUSE), execute:

```bash
chmod +x ./scripts/setup-env.sh
./scripts/setup-env.sh
```

Para apenas revalidar o ambiente sem reinstalar:

```bash
./scripts/setup-env.sh --skip-install
```

## Como Executar Localmente com Kiri

1. Garanta que o contexto ativo do Docker CLI aponta para o Kiri:

```powershell
docker context use kiri
```

2. Construa e inicie a aplicação em segundo plano:

```powershell
docker compose up -d --build
```

3. Acesse no navegador:

- **URL principal:** [http://localhost:8080/pagina-expirada/](http://localhost:8080/pagina-expirada/)
- **Página de erro direta:** [http://localhost:8080/pagina-expirada/error.jsf](http://localhost:8080/pagina-expirada/error.jsf)

> O `compose.yaml` usa `network_mode: bridge` e bind explícito em `127.0.0.1:8080:8080` para garantir compatibilidade e resposta imediata em `localhost` no Kiri sobre Windows/WSL 2.

4. Comandos úteis:

```powershell
# Verificar status e healthcheck
docker compose ps

# Acompanhar logs do Tomcat e do ViewExpiredExceptionHandler
docker compose logs -f

# Parar e remover o container
docker compose down
```

### Como testar a expiração da página manualmente

1. Abra [http://localhost:8080/pagina-expirada/](http://localhost:8080/pagina-expirada/).
2. Observe o cronômetro regressivo de `01:00` até `00:00` — durante a contagem, o botão **ok** permanece desabilitado.
3. Quando o cronômetro chegar em `00:00`, o botão **ok** será habilitado automaticamente.
4. Clique em **ok**: o `ViewExpiredExceptionHandler` interceptará a `ViewExpiredException` e redirecionará automaticamente para `/pagina-expirada/error.jsf`.
5. Clique no link **index** para retornar à página inicial.

## Como Executar os Testes

### Apenas testes unitários (Surefire)

```powershell
mvn test
```

### Testes unitários + testes integrados ponta a ponta (Surefire + Failsafe)

```powershell
mvn clean verify
```

O teste integrado (`PaginaExpiradaIT`) sobe o WAR empacotado em um **Apache Tomcat 11 embarcado** em porta aleatória e usa **HtmlUnit** (com JavaScript/AJAX habilitado) para validar:
- carregamento da `index.jsf` (HTTP 200), presença do cronômetro (`data-timeout="60"`) e estado inicial desabilitado do botão `ok`;
- clique AJAX com sessão ativa (permanece em `index.jsf`);
- clique AJAX após expiração de sessão (redirecionamento automático para `error.jsf`);
- clique no link de retorno (retorna para `/pagina-expirada/index.jsf`).
