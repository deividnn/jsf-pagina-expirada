<#
.SYNOPSIS
    Instala e verifica Eclipse Temurin JDK 25 e Kiri (https://runkiri.com/) no Windows.

.DESCRIPTION
    1. Verifica se o JDK 25 está instalado; caso contrário, instala via winget (EclipseAdoptium.Temurin.25.JDK)
       e configura JAVA_HOME para o usuário.
    2. Verifica se o Kiri está instalado em %LOCALAPPDATA%\Kiri; caso contrário, busca e baixa o instalador .msi
       mais recente em https://runkiri.com/download/ compatível com a arquitetura (x86_64 ou arm64) e executa a instalação.
    3. Executa uma verificação final de JDK 25, Maven, Kiri e contexto Docker 'kiri'.

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File .\scripts\setup-env.ps1
#>

[CmdletBinding()]
param(
    [switch]$SkipInstall
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

function Write-Step([string]$Message) {
    Write-Host "`n==> $Message" -ForegroundColor Cyan
}

function Write-Ok([string]$Message) {
    Write-Host "  [OK] $Message" -ForegroundColor Green
}

function Write-Warn([string]$Message) {
    Write-Host "  [AVISO] $Message" -ForegroundColor Yellow
}

function Write-Fail([string]$Message) {
    Write-Host "  [ERRO] $Message" -ForegroundColor Red
}

function Invoke-NativeOutput([string]$FilePath, [string[]]$Arguments) {
    $prev = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    try {
        return (& $FilePath @Arguments 2>&1 | Out-String).Trim()
    } finally {
        $ErrorActionPreference = $prev
    }
}

function Find-Jdk25Home {
    $candidates = @(
        "C:\Program Files\Eclipse Adoptium\jdk-25*",
        "C:\Program Files\Java\jdk-25*",
        "C:\Program Files\Microsoft\jdk-25*",
        "$env:USERPROFILE\.jdks\*25*"
    )

    foreach ($pattern in $candidates) {
        $dir = Get-ChildItem -Path $pattern -Directory -ErrorAction SilentlyContinue |
            Sort-Object Name -Descending |
            Select-Object -First 1
        if ($dir -and (Test-Path (Join-Path $dir.FullName "bin\javac.exe"))) {
            return $dir.FullName
        }
    }

    if ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME "bin\javac.exe"))) {
        $ver = Invoke-NativeOutput (Join-Path $env:JAVA_HOME "bin\java.exe") @("-version")
        if ($ver -match 'version "25\.') {
            return $env:JAVA_HOME
        }
    }

    return $null
}

function Find-KiriDir {
    $candidates = @(
        (Join-Path $env:LOCALAPPDATA "Kiri"),
        (Join-Path $env:LOCALAPPDATA "Programs\Kiri"),
        "C:\Program Files\Kiri"
    )
    foreach ($dir in $candidates) {
        if (Test-Path $dir) {
            return $dir
        }
    }
    return $null
}

function Refresh-SessionPath {
    $machinePath = [Environment]::GetEnvironmentVariable("Path", "Machine")
    $userPath = [Environment]::GetEnvironmentVariable("Path", "User")
    $env:Path = "$userPath;$machinePath"
}

# ---------------------------------------------------------------------------
# 1. JDK 25 (Eclipse Temurin)
# ---------------------------------------------------------------------------
Write-Step "Verificando Eclipse Temurin JDK 25..."
$jdk25Home = Find-Jdk25Home

if (-not $jdk25Home -and -not $SkipInstall) {
    if (-not (Get-Command winget -ErrorAction SilentlyContinue)) {
        Write-Fail "winget não encontrado. Instale o Eclipse Temurin JDK 25 manualmente em https://adoptium.net/."
    } else {
        Write-Host "  Instalando EclipseAdoptium.Temurin.25.JDK via winget..."
        winget install --id EclipseAdoptium.Temurin.25.JDK --exact --silent --accept-source-agreements --accept-package-agreements
        Refresh-SessionPath
        $jdk25Home = Find-Jdk25Home
    }
}

if ($jdk25Home) {
    Write-Ok "JDK 25 encontrado em: $jdk25Home"
    $env:JAVA_HOME = $jdk25Home
    $jdkBin = Join-Path $jdk25Home "bin"
    if ($env:Path -notlike "*$jdkBin*") {
        $env:Path = "$jdkBin;$env:Path"
    }

    # Persiste JAVA_HOME no escopo do usuário se ainda não apontar para o JDK 25
    $currentUserJavaHome = [Environment]::GetEnvironmentVariable("JAVA_HOME", "User")
    if ($currentUserJavaHome -ne $jdk25Home) {
        [Environment]::SetEnvironmentVariable("JAVA_HOME", $jdk25Home, "User")
        Write-Ok "Variável de ambiente de usuário JAVA_HOME atualizada para: $jdk25Home"
    }
} else {
    Write-Fail "JDK 25 não encontrado."
}

# ---------------------------------------------------------------------------
# 2. Kiri (https://runkiri.com/)
# ---------------------------------------------------------------------------
Write-Step "Verificando Kiri (https://runkiri.com/)..."
$kiriDir = Find-KiriDir

if (-not $kiriDir -and -not $SkipInstall) {
    $archKey = if ([System.Runtime.InteropServices.RuntimeInformation]::OSArchitecture -eq [System.Runtime.InteropServices.Architecture]::Arm64) {
        "windows-arm64"
    } else {
        "windows-x86_64"
    }
    Write-Host "  Alvo detectado: $archKey"
    Write-Host "  Consultando manifesto oficial em https://runkiri.com/downloads.js ..."

    $msiUrl = $null
    try {
        $resp = Invoke-WebRequest -Uri "https://runkiri.com/downloads.js" -UseBasicParsing -TimeoutSec 20
        $jsonText = [regex]::Match($resp.Content, '\{[\s\S]*\}').Value
        if ($jsonText) {
            $manifest = $jsonText | ConvertFrom-Json
            if ($manifest.$archKey -and $manifest.$archKey.url) {
                $msiUrl = $manifest.$archKey.url
                Write-Ok "Versão mais recente encontrada: Kiri $($manifest.$archKey.version) ($($manifest.$archKey.file))"
            }
        }
    } catch {
        Write-Warn "Não foi possível consultar https://runkiri.com/downloads.js : $($_.Exception.Message)"
    }

    if ($msiUrl) {
        $msiPath = Join-Path $env:TEMP (Split-Path $msiUrl -Leaf)
        Write-Host "  Baixando $msiUrl ..."
        Invoke-WebRequest -Uri $msiUrl -OutFile $msiPath -UseBasicParsing
        Write-Host "  Instalando Kiri ($msiPath)..."
        $proc = Start-Process -FilePath "msiexec.exe" -ArgumentList "/i `"$msiPath`" /passive /norestart" -Wait -PassThru
        if ($proc.ExitCode -eq 0) {
            Write-Ok "Instalador do Kiri concluído com sucesso."
            Refresh-SessionPath
            $kiriDir = Find-KiriDir
        } else {
            Write-Fail "msiexec retornou código de saída $($proc.ExitCode)."
        }
    } else {
        Write-Warn "Não foi possível localizar o link direto do .msi automaticamente."
        Write-Host "  Abra https://runkiri.com/download/ no navegador, baixe o instalador Windows ($archKey .msi) e execute-o."
    }
}

if ($kiriDir) {
    Write-Ok "Kiri instalado em: $kiriDir"
} else {
    Write-Fail "Diretório do Kiri não encontrado."
}

# ---------------------------------------------------------------------------
# 3. Verificação Final
# ---------------------------------------------------------------------------
Write-Step "Executando verificação final do ambiente..."

$allOk = $true

# Verifica Java 25
if ($jdk25Home) {
    $javaVer = ((Invoke-NativeOutput (Join-Path $jdk25Home "bin\java.exe") @("-version")) -split "`r?`n")[0]
    $javacVer = ((Invoke-NativeOutput (Join-Path $jdk25Home "bin\javac.exe") @("-version")) -split "`r?`n")[0]
    Write-Ok "Java:  $javaVer"
    Write-Ok "Javac: $javacVer"
} else {
    Write-Fail "Java 25 indisponível."
    $allOk = $false
}

# Verifica Maven
$mvnCmd = Get-Command mvn -ErrorAction SilentlyContinue
if (-not $mvnCmd) {
    $fallbackMvn = Get-ChildItem "$env:USERPROFILE\Downloads\apache-maven-*\bin\mvn.cmd" -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($fallbackMvn) { $mvnCmd = $fallbackMvn.FullName }
} else {
    $mvnCmd = $mvnCmd.Source
}

if ($mvnCmd) {
    $mvnVer = ((Invoke-NativeOutput $mvnCmd @("-version")) -split "`r?`n")[0]
    Write-Ok "Maven: $mvnVer ($mvnCmd)"
} else {
    Write-Warn "Maven não encontrado no PATH (o build em container via Kiri não depende de Maven local)."
}

# Verifica Kiri + Docker CLI + contexto 'kiri'
$dockerCmd = Get-Command docker -ErrorAction SilentlyContinue
if (-not $dockerCmd -and $kiriDir) {
    $kiriDocker = Get-ChildItem -Path $kiriDir -Recurse -Filter "docker.exe" -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($kiriDocker) {
        $dockerCmd = $kiriDocker.FullName
        $env:Path = "$($kiriDocker.DirectoryName);$env:Path"
    }
} elseif ($dockerCmd) {
    $dockerCmd = $dockerCmd.Source
}

if ($kiriDir -and $dockerCmd) {
    $dockerVer = Invoke-NativeOutput $dockerCmd @("--version")
    Write-Ok "Docker CLI (Kiri): $dockerVer"

    $contextsRaw = Invoke-NativeOutput $dockerCmd @("context", "ls", "--format", "{{.Name}}")
    $contexts = $contextsRaw -split "`r?`n" | ForEach-Object { $_.Trim() }
    if ($contexts -contains "kiri") {
        Write-Ok "Contexto Docker 'kiri' encontrado."
        Invoke-NativeOutput $dockerCmd @("context", "use", "kiri") | Out-Null
        $infoCheck = Invoke-NativeOutput $dockerCmd @("info", "--format", "{{.ServerVersion}}")
        if ($LASTEXITCODE -eq 0 -and $infoCheck) {
            Write-Ok "Engine Kiri ativo e respondendo (ServerVersion: $infoCheck)."
        } else {
            Write-Warn "Kiri instalado, mas o engine ainda não está rodando. Abra o app Kiri pelo Menu Iniciar para concluir o setup inicial (WSL 2)."
            $allOk = $false
        }
    } else {
        Write-Warn "Contexto 'kiri' ainda não registrado. Abra o app Kiri pelo Menu Iniciar para concluir a primeira configuração."
        $allOk = $false
    }
} else {
    Write-Fail "Kiri / Docker CLI não disponível."
    $allOk = $false
}

Write-Host ""
if ($allOk) {
    Write-Host "Ambiente pronto! Você já pode executar:" -ForegroundColor Green
    Write-Host "  1) mvn clean verify"
    Write-Host "  2) docker context use kiri; docker compose up -d --build"
    exit 0
} else {
    Write-Host "Verificação finalizada com pendências. Revise os avisos/erros acima e execute novamente com -SkipInstall para revalidar." -ForegroundColor Yellow
    exit 1
}
