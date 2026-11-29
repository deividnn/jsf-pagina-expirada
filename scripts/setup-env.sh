#!/usr/bin/env bash
# Instala e verifica JDK 25 e Kiri (https://runkiri.com/) no Linux (Debian/Ubuntu, Fedora/RHEL, openSUSE).
#
# Uso:
#   chmod +x ./scripts/setup-env.sh
#   ./scripts/setup-env.sh
#   ./scripts/setup-env.sh --skip-install

# -e: aborta em erro; -u: erro em variáveis não definidas; -o pipefail: propaga falhas em pipes
set -euo pipefail

# Flag de controle: quando true, pula instalações e executa somente a validação do ambiente
SKIP_INSTALL=false

# Faz o parse dos argumentos de linha de comando (--skip-install ou -h/--help)
for arg in "$@"; do
  case "$arg" in
    --skip-install) SKIP_INSTALL=true ;;
    -h|--help)
      echo "Uso: $0 [--skip-install]"
      exit 0
      ;;
    *)
      echo "Argumento desconhecido: $arg" >&2
      exit 1
      ;;
  esac
done

# Funções auxiliares de log formatado no terminal
step() { printf "\n==> %s\n" "$1"; }
ok()   { printf "  [OK] %s\n" "$1"; }
warn() { printf "  [AVISO] %s\n" "$1"; }
fail() { printf "  [ERRO] %s\n" "$1"; }

# Função detect_arch: normaliza a arquitetura retornada por uname -m para x86_64 ou arm64
detect_arch() {
  case "$(uname -m)" in
    x86_64|amd64)  echo "x86_64" ;;
    aarch64|arm64) echo "arm64" ;;
    *)
      fail "Arquitetura não suportada: $(uname -m)"
      exit 1
      ;;
  esac
}

# Função detect_pkg_manager: identifica o gerenciador de pacotes disponível na distribuição Linux
detect_pkg_manager() {
  if command -v apt-get >/dev/null 2>&1; then
    echo "deb"
  elif command -v dnf >/dev/null 2>&1; then
    echo "dnf"
  elif command -v yum >/dev/null 2>&1; then
    echo "yum"
  elif command -v zypper >/dev/null 2>&1; then
    echo "zypper"
  else
    echo "unknown"
  fi
}

# Função find_jdk25: verifica se o java ativo já é versão 25 ou procura em /usr/lib/jvm/*25*
find_jdk25() {
  if command -v java >/dev/null 2>&1 && java -version 2>&1 | grep -qE 'version "25\.'; then
    dirname "$(dirname "$(readlink -f "$(command -v java)")")"
    return 0
  fi

  for dir in /usr/lib/jvm/*25*; do
    if [ -x "$dir/bin/javac" ]; then
      echo "$dir"
      return 0
    fi
  done

  return 1
}

# Variáveis globais de ambiente detectado e resultado final da verificação
ARCH="$(detect_arch)"
PKG_MGR="$(detect_pkg_manager)"
ALL_OK=true

# ---------------------------------------------------------------------------
# 1. JDK 25
# ---------------------------------------------------------------------------
step "Verificando JDK 25..."
JDK25_HOME="$(find_jdk25 || true)"

# Instala o OpenJDK 25 conforme o gerenciador de pacotes caso ainda não exista e --skip-install não esteja ativo
if [ -z "$JDK25_HOME" ] && [ "$SKIP_INSTALL" = false ]; then
  echo "  Instalando OpenJDK 25 via gerenciador de pacotes ($PKG_MGR)..."
  case "$PKG_MGR" in
    deb)
      sudo apt-get update -qq
      sudo apt-get install -y openjdk-25-jdk
      ;;
    dnf)
      sudo dnf install -y java-25-openjdk-devel
      ;;
    yum)
      sudo yum install -y java-25-openjdk-devel
      ;;
    zypper)
      sudo zypper --non-interactive install java-25-openjdk-devel
      ;;
    *)
      fail "Gerenciador de pacotes não suportado. Instale o JDK 25 manualmente (https://adoptium.net/)."
      ;;
  esac
  JDK25_HOME="$(find_jdk25 || true)"
fi

# Exporta JAVA_HOME e PATH na sessão atual caso o JDK 25 tenha sido encontrado
if [ -n "$JDK25_HOME" ]; then
  export JAVA_HOME="$JDK25_HOME"
  export PATH="$JAVA_HOME/bin:$PATH"
  ok "JDK 25 encontrado em: $JDK25_HOME"
else
  fail "JDK 25 não encontrado."
  ALL_OK=false
fi

# ---------------------------------------------------------------------------
# 2. Kiri (https://runkiri.com/)
# ---------------------------------------------------------------------------
step "Verificando Kiri (https://runkiri.com/)..."

# Se o comando kiri não existir, resolve a chave do manifesto (.deb ou .rpm), baixa e instala o pacote
if ! command -v kiri >/dev/null 2>&1 && [ "$SKIP_INSTALL" = false ]; then
  case "$PKG_MGR" in
    deb)              MANIFEST_KEY="linux-deb-${ARCH}" ;;
    dnf|yum|zypper)   MANIFEST_KEY="linux-rpm-${ARCH}" ;;
    *)                MANIFEST_KEY="" ;;
  esac

  if [ -z "$MANIFEST_KEY" ]; then
    warn "Distro sem suporte automático a .deb/.rpm. Baixe o pacote em https://runkiri.com/download/."
  else
    echo "  Alvo detectado: $MANIFEST_KEY"
    echo "  Consultando manifesto oficial em https://runkiri.com/downloads.js ..."

    # Extrai o campo "url" correspondente à chave MANIFEST_KEY do manifesto oficial usando awk
    MANIFEST_RAW="$(curl -fsSL https://runkiri.com/downloads.js)"
    PKG_URL="$(printf "%s" "$MANIFEST_RAW" | awk -v key="\"$MANIFEST_KEY\"" '
      $0 ~ key { found=1 }
      found && /"url":/ {
        gsub(/.*"url":[[:space:]]*"/, "")
        gsub(/".*/, "")
        print
        exit
      }
    ')"

    # Baixa o pacote para /tmp e instala com o gerenciador apropriado
    if [ -n "$PKG_URL" ]; then
      PKG_FILE="/tmp/$(basename "$PKG_URL")"
      echo "  Baixando $PKG_URL ..."
      curl -fsSL -o "$PKG_FILE" "$PKG_URL"

      echo "  Instalando pacote Kiri ($PKG_FILE)..."
      case "$PKG_MGR" in
        deb)
          sudo apt-get install -y "$PKG_FILE"
          ;;
        dnf)
          sudo dnf install -y "$PKG_FILE"
          ;;
        yum)
          sudo yum localinstall -y "$PKG_FILE"
          ;;
        zypper)
          sudo zypper --non-interactive install --allow-unsigned-rpm "$PKG_FILE"
          ;;
      esac
      ok "Pacote do Kiri instalado com sucesso."
    else
      fail "Não foi possível obter a URL do pacote '$MANIFEST_KEY' em https://runkiri.com/downloads.js."
    fi
  fi
fi

# ---------------------------------------------------------------------------
# 3. Verificação Final
# ---------------------------------------------------------------------------
step "Executando verificação final do ambiente..."

# Valida executáveis java e javac do JDK 25
if [ -n "$JDK25_HOME" ]; then
  ok "Java:  $("$JDK25_HOME/bin/java" -version 2>&1 | head -n 1)"
  ok "Javac: $("$JDK25_HOME/bin/javac" -version 2>&1 | head -n 1)"
else
  fail "Java 25 indisponível."
  ALL_OK=false
fi

# Valida Maven (opcional caso o build seja feito somente via container)
if command -v mvn >/dev/null 2>&1; then
  ok "Maven: $(mvn -version 2>&1 | head -n 1)"
else
  warn "Maven não encontrado no PATH (o build em container via Kiri não depende de Maven local)."
fi

# Valida binário kiri no PATH
if command -v kiri >/dev/null 2>&1; then
  ok "Kiri CLI: $(kiri --version 2>&1 | head -n 1 || echo "$(command -v kiri)")"
else
  fail "Kiri não encontrado no PATH."
  ALL_OK=false
fi

# Valida Docker CLI, contexto 'kiri' e resposta do daemon Kiri
if command -v docker >/dev/null 2>&1; then
  ok "Docker CLI: $(docker --version 2>&1)"
  if docker context ls --format '{{.Name}}' 2>/dev/null | grep -qx "kiri"; then
    ok "Contexto Docker 'kiri' encontrado."
    docker context use kiri >/dev/null 2>&1 || true
    if SERVER_VER="$(docker info --format '{{.ServerVersion}}' 2>/dev/null)" && [ -n "$SERVER_VER" ]; then
      ok "Engine Kiri ativo e respondendo (ServerVersion: $SERVER_VER)."
    else
      warn "Kiri instalado, mas o daemon ainda não está respondendo. Verifique o serviço systemd do Kiri."
      ALL_OK=false
    fi
  else
    warn "Contexto 'kiri' ainda não registrado. Inicie o Kiri e execute novamente com --skip-install."
    ALL_OK=false
  fi
else
  fail "Docker CLI não disponível."
  ALL_OK=false
fi

# Imprime resumo final e retorna exit code 0 (pronto) ou 1 (pendências)
echo ""
if [ "$ALL_OK" = true ]; then
  echo "Ambiente pronto! Você já pode executar:"
  echo "  1) mvn clean verify"
  echo "  2) docker context use kiri && docker compose up -d --build"
  exit 0
else
  echo "Verificação finalizada com pendências. Revise os avisos/erros acima e execute novamente com --skip-install."
  exit 1
fi
