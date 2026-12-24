<#
    Chat Notebook - companheiro Windows do aplicativo Chat (Android).

    Servidor HTTP local em PowerShell puro (Windows PowerShell 5.1,
    o que já vem no Windows 10/11). Não instala nada.

    Como funciona, em resumo:
    - Escuta na rede local (padrão: porta 8765).
    - Mostra nesta janela um código de pareamento de 6 dígitos
      (vale por 10 minutos; aperte R para gerar outro).
    - No aplicativo Chat, a pessoa digita o IP, a porta e o código.
    - Aqui no notebook aparece um pedido de aceite: aperte S para
      aceitar ou N para recusar (60 segundos; sem resposta, recusa).
    - Depois do aceite, o aplicativo recebe um token uma única vez.
      Aqui guardamos só o hash (SHA-256) do token, nunca o token.
    - Com o token, o aplicativo pode: executar comandos, listar/ler/
      escrever arquivos, mover/clicar o mouse, digitar teclas e
      capturar a tela. Ou seja: só aceite pareamento que você mesmo
      começou, na sua rede de casa.

    Segurança:
    - Só aceita conexões de IP privado/localhost (rede local).
    - Corpo da requisição limitado a 2 MB. Sem CORS.
    - Nada é gravado em log em arquivo; esta janela mostra só o
      horário e o tipo da ação, sem o conteúdo dos comandos.

    Limitação conhecida: as requisições são tratadas uma de cada vez
    (em sequência). Um comando longo, ou o pedido de aceite esperando
    resposta, segura as outras requisições até terminar/timeout.

    Uso: chat-notebook.bat   (ou: powershell -File chat-notebook.ps1)
         Opção: -Porta 8765  (troca a porta)
#>

param(
    [int]$Porta = 8765
)

$ErrorActionPreference = 'Continue'

# ------------------------------------------------------------------
# Constantes e estado
# ------------------------------------------------------------------
$script:NomeServico     = 'Chat Notebook'
$script:VersaoServico   = '2'
$script:LimiteCorpo     = 2 * 1024 * 1024   # 2 MB
$script:MaxTentativas   = 5
$script:ValidadeCodigoMin = 10
$script:TimeoutAceiteSeg  = 60

$script:CodigoPareamento = $null
$script:CodigoExpiraEm   = $null
$script:CodigoExpiradoAvisado = $false
$script:TentativasErradas = 0

$script:TokenHash        = $null   # hash SHA-256 (hex) do token, nunca o token
$script:AparelhoPareado  = $null
$script:SistemaCache     = $null
$script:TecladoDisponivel = $true
$script:EscutandoNaRede  = $false

$pastaAppData = $env:APPDATA
if ([string]::IsNullOrEmpty($pastaAppData)) {
    $pastaAppData = Join-Path $env:USERPROFILE 'AppData\Roaming'
}
$script:PastaEstado   = Join-Path $pastaAppData 'ChatNotebook'
$script:ArquivoEstado = Join-Path $script:PastaEstado 'estado.json'

try { [Console]::OutputEncoding = [System.Text.Encoding]::UTF8 } catch { }
try { $host.UI.RawUI.WindowTitle = 'Chat Notebook' } catch { }

# ------------------------------------------------------------------
# Utilidades gerais
# ------------------------------------------------------------------
function Registrar {
    param([string]$Mensagem)
    $hora = (Get-Date).ToString('HH:mm:ss')
    Write-Host ("[" + $hora + "] " + $Mensagem)
}

function Limpar-TextoParaJanela {
    # Remove caracteres de controle (um nome vindo da rede não pode
    # fingir linhas novas nesta janela) e limita o tamanho.
    param([string]$Texto, [int]$Maximo = 60)
    if ($null -eq $Texto) { return '' }
    $limpo = $Texto -replace '[\x00-\x1F\x7F]', ' '
    $limpo = $limpo.Trim()
    if ($limpo.Length -gt $Maximo) { $limpo = $limpo.Substring(0, $Maximo) }
    return $limpo
}

function Obter-Valor {
    param($Objeto, [string]$Nome)
    if ($null -eq $Objeto) { return $null }
    $propriedade = $Objeto.PSObject.Properties[$Nome]
    if ($null -eq $propriedade) { return $null }
    return $propriedade.Value
}

function Obter-Texto {
    param($Objeto, [string]$Nome, [string]$Padrao = '')
    $valor = Obter-Valor $Objeto $Nome
    if ($null -eq $valor) { return $Padrao }
    return [string]$valor
}

function Obter-Inteiro {
    param($Objeto, [string]$Nome, [int]$Padrao)
    $valor = Obter-Valor $Objeto $Nome
    if ($null -eq $valor) { return $Padrao }
    try { return [int]$valor } catch { return $Padrao }
}

function Obter-Booleano {
    param($Objeto, [string]$Nome, [bool]$Padrao = $false)
    $valor = Obter-Valor $Objeto $Nome
    if ($null -eq $valor) { return $Padrao }
    if ($valor -is [bool]) { return $valor }
    if ($valor -is [string]) {
        if ($valor -eq 'true' -or $valor -eq '1') { return $true }
        if ($valor -eq 'false' -or $valor -eq '0' -or $valor -eq '') { return $false }
        return $Padrao
    }
    try { return [bool]$valor } catch { return $Padrao }
}

function Comparar-Seguro {
    # Comparação em tempo constante (não vaza quantos caracteres bateram).
    param([string]$A, [string]$B)
    if ($null -eq $A -or $null -eq $B) { return $false }
    if ($A.Length -ne $B.Length) { return $false }
    $diferenca = 0
    for ($i = 0; $i -lt $A.Length; $i++) {
        $diferenca = $diferenca -bor ([int]$A[$i] -bxor [int]$B[$i])
    }
    return ($diferenca -eq 0)
}

function Gerar-BytesAleatorios {
    param([int]$Quantidade)
    $bytes = New-Object byte[] $Quantidade
    $gerador = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $gerador.GetBytes($bytes) } finally { $gerador.Dispose() }
    return ,$bytes
}

function Converter-ParaHex {
    param([byte[]]$Bytes)
    return ([System.BitConverter]::ToString($Bytes)).Replace('-', '').ToLowerInvariant()
}

function Calcular-HashToken {
    param([string]$Token)
    $sha = [System.Security.Cryptography.SHA256]::Create()
    try {
        $hash = $sha.ComputeHash([System.Text.Encoding]::UTF8.GetBytes($Token))
    } finally {
        $sha.Dispose()
    }
    return (Converter-ParaHex $hash)
}

# ------------------------------------------------------------------
# Estado guardado (hash do token, aparelho, data)
# ------------------------------------------------------------------
function Salvar-Estado {
    try {
        if (-not (Test-Path -LiteralPath $script:PastaEstado)) {
            [void][System.IO.Directory]::CreateDirectory($script:PastaEstado)
        }
        $estado = [ordered]@{
            tokenHash = $script:TokenHash
            aparelho  = $script:AparelhoPareado
            data      = (Get-Date).ToString('yyyy-MM-ddTHH:mm:ss')
        }
        $json = ConvertTo-Json -InputObject $estado -Depth 4
        $utf8SemBom = New-Object System.Text.UTF8Encoding($false)
        [System.IO.File]::WriteAllText($script:ArquivoEstado, $json, $utf8SemBom)
    } catch {
        Registrar ("Aviso: não consegui guardar o estado do pareamento: " + $_.Exception.Message)
    }
}

function Carregar-Estado {
    if (-not (Test-Path -LiteralPath $script:ArquivoEstado)) { return }
    try {
        $texto = [System.IO.File]::ReadAllText($script:ArquivoEstado, [System.Text.Encoding]::UTF8)
        $estado = ConvertFrom-Json -InputObject $texto -ErrorAction Stop
        $hash = Obter-Texto $estado 'tokenHash' ''
        if (-not [string]::IsNullOrEmpty($hash)) {
            $script:TokenHash = $hash
            $script:AparelhoPareado = Obter-Texto $estado 'aparelho' ''
        }
    } catch {
        Registrar 'Aviso: o arquivo de estado estava ilegível e foi ignorado.'
        $script:TokenHash = $null
        $script:AparelhoPareado = $null
    }
}

function Apagar-Estado {
    $script:TokenHash = $null
    $script:AparelhoPareado = $null
    try {
        if (Test-Path -LiteralPath $script:ArquivoEstado) {
            Remove-Item -LiteralPath $script:ArquivoEstado -Force -ErrorAction Stop
        }
    } catch {
        Registrar ("Aviso: não consegui apagar o arquivo de estado: " + $_.Exception.Message)
    }
}

# ------------------------------------------------------------------
# Código de pareamento
# ------------------------------------------------------------------
function Gerar-NovoCodigo {
    $bytes = Gerar-BytesAleatorios 4
    $numero = [int]([System.BitConverter]::ToUInt32($bytes, 0) % 1000000)
    $script:CodigoPareamento = $numero.ToString('D6')
    $script:CodigoExpiraEm = (Get-Date).AddMinutes($script:ValidadeCodigoMin)
    $script:CodigoExpiradoAvisado = $false
    $script:TentativasErradas = 0
}

function Mostrar-Codigo {
    Write-Host ''
    Write-Host '  ============================================' -ForegroundColor DarkGray
    Write-Host ("  CÓDIGO DE PAREAMENTO:   " + $script:CodigoPareamento) -ForegroundColor Green
    Write-Host ("  (vale até " + $script:CodigoExpiraEm.ToString('HH:mm') + "; aperte R para gerar outro)") -ForegroundColor DarkGray
    Write-Host '  ============================================' -ForegroundColor DarkGray
    Write-Host ''
}

function Codigo-Expirado {
    if ($null -eq $script:CodigoPareamento) { return $true }
    if ($null -eq $script:CodigoExpiraEm) { return $true }
    return ((Get-Date) -gt $script:CodigoExpiraEm)
}

# ------------------------------------------------------------------
# Rede: IPs locais e conferência de IP privado
# ------------------------------------------------------------------
function Prioridade-Ip {
    param([string]$Ip)
    if ($Ip -like '192.168.*') { return 0 }
    if ($Ip -like '10.*') { return 1 }
    if ($Ip -like '172.*') { return 2 }
    return 3
}

function Obter-IpsLocais {
    $lista = New-Object System.Collections.ArrayList
    try {
        $enderecos = Get-NetIPAddress -AddressFamily IPv4 -ErrorAction Stop |
            Where-Object {
                $_.IPAddress -notlike '127.*' -and
                $_.IPAddress -notlike '169.254.*' -and
                $_.IPAddress -ne '0.0.0.0'
            } |
            Sort-Object { Prioridade-Ip $_.IPAddress }, IPAddress
        foreach ($endereco in $enderecos) {
            if (-not $lista.Contains($endereco.IPAddress)) {
                [void]$lista.Add($endereco.IPAddress)
            }
        }
    } catch {
        try {
            $nomeHost = [System.Net.Dns]::GetHostName()
            foreach ($endereco in [System.Net.Dns]::GetHostAddresses($nomeHost)) {
                if ($endereco.AddressFamily -eq [System.Net.Sockets.AddressFamily]::InterNetwork) {
                    $texto = $endereco.ToString()
                    if ($texto -notlike '127.*' -and -not $lista.Contains($texto)) {
                        [void]$lista.Add($texto)
                    }
                }
            }
        } catch { }
    }
    return @($lista)
}

function Testar-IpPrivado {
    # Só rede local: 10/8, 172.16/12, 192.168/16, 127/8,
    # link-local 169.254/16, ::1 e fe80::/10.
    param([System.Net.IPAddress]$Endereco)
    if ($null -eq $Endereco) { return $false }
    $bytes = $Endereco.GetAddressBytes()

    # IPv4 mapeado em IPv6 (::ffff:192.168.0.1) vira IPv4 comum.
    if ($bytes.Length -eq 16) {
        $mapeado = $true
        for ($i = 0; $i -lt 10; $i++) {
            if ($bytes[$i] -ne 0) { $mapeado = $false }
        }
        if ($bytes[10] -ne 255 -or $bytes[11] -ne 255) { $mapeado = $false }
        if ($mapeado) {
            $bytes = @($bytes[12], $bytes[13], $bytes[14], $bytes[15])
        }
    }

    if ($bytes.Length -eq 4) {
        $a = [int]$bytes[0]
        $b = [int]$bytes[1]
        if ($a -eq 10) { return $true }
        if ($a -eq 127) { return $true }
        if ($a -eq 192 -and $b -eq 168) { return $true }
        if ($a -eq 172 -and $b -ge 16 -and $b -le 31) { return $true }
        if ($a -eq 169 -and $b -eq 254) { return $true }
        return $false
    }

    if ($bytes.Length -eq 16) {
        # ::1 (localhost IPv6)
        $ehLocalhost = $true
        for ($i = 0; $i -lt 15; $i++) {
            if ($bytes[$i] -ne 0) { $ehLocalhost = $false }
        }
        if ($ehLocalhost -and $bytes[15] -eq 1) { return $true }
        # fe80::/10 (link-local IPv6)
        if ($bytes[0] -eq 254 -and ($bytes[1] -band 192) -eq 128) { return $true }
        return $false
    }

    return $false
}

# ------------------------------------------------------------------
# Respostas HTTP
# ------------------------------------------------------------------
function Enviar-Bytes {
    param($Resposta, [int]$Status, [byte[]]$Bytes, [string]$TipoConteudo)
    try {
        $Resposta.StatusCode = $Status
        $Resposta.ContentType = $TipoConteudo
        $Resposta.ContentLength64 = $Bytes.Length
        if ($Bytes.Length -gt 0) {
            $Resposta.OutputStream.Write($Bytes, 0, $Bytes.Length)
        }
    } catch {
        # Cliente pode ter desistido no meio; nada a fazer.
    } finally {
        try { $Resposta.OutputStream.Close() } catch { }
        try { $Resposta.Close() } catch { }
    }
}

function Enviar-Json {
    param($Resposta, [int]$Status, $Objeto)
    $json = ConvertTo-Json -InputObject $Objeto -Depth 6 -Compress
    $bytes = [System.Text.Encoding]::UTF8.GetBytes($json)
    Enviar-Bytes $Resposta $Status $bytes 'application/json; charset=utf-8'
}

function Enviar-Erro {
    param($Resposta, [int]$Status, [string]$Mensagem)
    Enviar-Json $Resposta $Status ([ordered]@{ ok = $false; erro = $Mensagem })
}

function Ler-Corpo {
    # Devolve o texto do corpo, ou $null se passar do limite / der erro.
    # Quem chama distingue pelo conteúdo: corpo vazio devolve ''.
    param($Requisicao)
    if ($Requisicao.ContentLength64 -gt $script:LimiteCorpo) { return $null }
    $memoria = New-Object System.IO.MemoryStream
    try {
        $buffer = New-Object byte[] 8192
        while ($true) {
            $lidos = $Requisicao.InputStream.Read($buffer, 0, $buffer.Length)
            if ($lidos -le 0) { break }
            $memoria.Write($buffer, 0, $lidos)
            if ($memoria.Length -gt $script:LimiteCorpo) { return $null }
        }
        return [System.Text.Encoding]::UTF8.GetString($memoria.ToArray())
    } catch {
        return $null
    } finally {
        $memoria.Dispose()
    }
}

# ------------------------------------------------------------------
# Autenticação (token)
# ------------------------------------------------------------------
function Obter-TokenDaRequisicao {
    param($Requisicao)
    $cabecalho = $Requisicao.Headers['Authorization']
    if ([string]::IsNullOrEmpty($cabecalho)) { return $null }
    $cabecalho = $cabecalho.Trim()
    if ($cabecalho.Length -gt 7 -and $cabecalho.Substring(0, 7) -ieq 'Bearer ') {
        return $cabecalho.Substring(7).Trim()
    }
    return $null
}

function Testar-Token {
    param($Requisicao)
    if ([string]::IsNullOrEmpty($script:TokenHash)) { return $false }
    $token = Obter-TokenDaRequisicao $Requisicao
    if ([string]::IsNullOrEmpty($token)) { return $false }
    $hash = Calcular-HashToken $token
    return (Comparar-Seguro $hash $script:TokenHash)
}

function Obter-Sistema {
    if (-not [string]::IsNullOrEmpty($script:SistemaCache)) {
        return $script:SistemaCache
    }
    $sistema = $null
    try {
        $info = Get-CimInstance -ClassName Win32_OperatingSystem -ErrorAction Stop
        $sistema = [string]$info.Caption
    } catch {
        $sistema = $null
    }
    if ([string]::IsNullOrEmpty($sistema)) {
        $sistema = [System.Environment]::OSVersion.VersionString
    }
    $script:SistemaCache = $sistema.Trim()
    return $script:SistemaCache
}

# ------------------------------------------------------------------
# Pareamento
# ------------------------------------------------------------------
function Limpar-TeclasPendentes {
    if (-not $script:TecladoDisponivel) { return }
    try {
        while ([Console]::KeyAvailable) {
            [void][Console]::ReadKey($true)
        }
    } catch {
        $script:TecladoDisponivel = $false
    }
}

function Pedir-Aceite {
    # Mostra o pedido nesta janela e espera S/N por até 60 segundos.
    # Sem resposta (ou sem teclado interativo) = recusa.
    param([string]$Aparelho)
    $nome = Limpar-TextoParaJanela $Aparelho 60
    if ([string]::IsNullOrEmpty($nome)) { $nome = 'um aparelho' }

    Write-Host ''
    Write-Host '  ************************************************' -ForegroundColor Yellow
    Write-Host '  PEDIDO DE CONEXÃO' -ForegroundColor Yellow
    Write-Host ("  O aplicativo Chat (" + $nome + ") quer conectar") -ForegroundColor Yellow
    Write-Host '  neste notebook. Quem conectar pode ver a tela,' -ForegroundColor Yellow
    Write-Host '  mexer no mouse/teclado, ver arquivos e executar' -ForegroundColor Yellow
    Write-Host '  comandos aqui. Só aceite se foi você que pediu.' -ForegroundColor Yellow
    Write-Host ''
    Write-Host '  Aceitar? Aperte S para aceitar ou N para recusar.' -ForegroundColor Yellow
    Write-Host ("  (você tem " + $script:TimeoutAceiteSeg + " segundos; sem resposta = recusa)") -ForegroundColor DarkGray
    Write-Host '  ************************************************' -ForegroundColor Yellow

    if (-not $script:TecladoDisponivel) {
        Write-Host '  Sem teclado interativo nesta janela: pedido recusado.' -ForegroundColor Red
        return $false
    }

    Limpar-TeclasPendentes
    $limite = (Get-Date).AddSeconds($script:TimeoutAceiteSeg)
    while ((Get-Date) -lt $limite) {
        try {
            if ([Console]::KeyAvailable) {
                $tecla = [Console]::ReadKey($true)
                $caractere = [string]$tecla.KeyChar
                if ($caractere -eq 's' -or $caractere -eq 'S') {
                    Write-Host '  Você aceitou a conexão.' -ForegroundColor Green
                    return $true
                }
                if ($caractere -eq 'n' -or $caractere -eq 'N' -or
                    $tecla.Key -eq [ConsoleKey]::Escape) {
                    Write-Host '  Você recusou a conexão.' -ForegroundColor Red
                    return $false
                }
                # Outra tecla: ignora e continua esperando.
            }
        } catch {
            $script:TecladoDisponivel = $false
            Write-Host '  Não consegui ler o teclado: pedido recusado.' -ForegroundColor Red
            return $false
        }
        Start-Sleep -Milliseconds 100
    }

    Write-Host '  Tempo esgotado sem resposta: pedido recusado.' -ForegroundColor Red
    return $false
}

function Tratar-Parear {
    param($Resposta, $Dados)
    $codigo = (Obter-Texto $Dados 'codigo' '').Trim()
    $aparelho = Limpar-TextoParaJanela (Obter-Texto $Dados 'aparelho' '') 60

    if (Codigo-Expirado) {
        Registrar 'Tentativa de pareamento com código expirado.'
        Enviar-Erro $Resposta 400 'código expirado; aperte R na janela do notebook para gerar outro'
        return
    }

    $codigoCerto = Comparar-Seguro $codigo $script:CodigoPareamento
    if (-not $codigoCerto) {
        $script:TentativasErradas = $script:TentativasErradas + 1
        Registrar ("Tentativa de pareamento com código errado (" +
            $script:TentativasErradas + " de " + $script:MaxTentativas + ").")
        if ($script:TentativasErradas -ge $script:MaxTentativas) {
            # Invalida o código: só um novo (tecla R) volta a valer.
            $script:CodigoPareamento = $null
            $script:CodigoExpiraEm = $null
            Write-Host '  Código invalidado por muitas tentativas erradas.' -ForegroundColor Red
            Write-Host '  Aperte R para gerar um código novo.' -ForegroundColor Yellow
            Enviar-Erro $Resposta 400 'código invalidado por muitas tentativas; gere outro no notebook'
            return
        }
        Enviar-Erro $Resposta 400 'código incorreto'
        return
    }

    Registrar 'Código certo. Pedindo aceite nesta janela...'
    $aceito = Pedir-Aceite $aparelho
    if (-not $aceito) {
        Registrar 'Pareamento recusado ou sem resposta.'
        Enviar-Erro $Resposta 403 'conexão recusada no notebook'
        return
    }

    if (-not [string]::IsNullOrEmpty($script:TokenHash)) {
        $anterior = Limpar-TextoParaJanela $script:AparelhoPareado 60
        if ([string]::IsNullOrEmpty($anterior)) { $anterior = 'aparelho anterior' }
        Registrar ("Novo pareamento substitui o anterior (" + $anterior +
            "); o aparelho antigo perde o acesso.")
    }

    $token = Converter-ParaHex (Gerar-BytesAleatorios 32)
    $script:TokenHash = Calcular-HashToken $token
    $script:AparelhoPareado = $aparelho
    Salvar-Estado

    # Código usado não vale de novo: já gera e mostra o próximo.
    Gerar-NovoCodigo
    Registrar ("Pareamento aceito: " + $aparelho)
    Mostrar-Codigo

    Enviar-Json $Resposta 200 ([ordered]@{
        ok         = $true
        token      = $token
        computador = $env:COMPUTERNAME
    })
}

# ------------------------------------------------------------------
# Executar comando (PowerShell ou cmd)
# ------------------------------------------------------------------
function Tratar-Executar {
    param($Resposta, $Dados)
    $comando = Obter-Texto $Dados 'comando' ''
    $tipo = (Obter-Texto $Dados 'tipo' 'powershell').Trim().ToLowerInvariant()
    $timeoutSeg = Obter-Inteiro $Dados 'timeoutSeg' 60
    if ($timeoutSeg -lt 1) { $timeoutSeg = 1 }
    if ($timeoutSeg -gt 600) { $timeoutSeg = 600 }

    if ([string]::IsNullOrWhiteSpace($comando)) {
        Enviar-Erro $Resposta 400 'comando vazio'
        return
    }
    if ($tipo -ne 'powershell' -and $tipo -ne 'cmd') {
        Enviar-Erro $Resposta 400 'tipo deve ser powershell ou cmd'
        return
    }

    $inicio = Get-Date
    Registrar ("Executando comando (" + $tipo + ", limite de " + $timeoutSeg + "s)...")

    $info = New-Object System.Diagnostics.ProcessStartInfo
    $info.UseShellExecute = $false
    $info.RedirectStandardOutput = $true
    $info.RedirectStandardError = $true
    $info.CreateNoWindow = $true
    if (-not [string]::IsNullOrEmpty($env:USERPROFILE) -and
        (Test-Path -LiteralPath $env:USERPROFILE)) {
        $info.WorkingDirectory = $env:USERPROFILE
    }

    if ($tipo -eq 'powershell') {
        $exe = Join-Path $env:SystemRoot 'System32\WindowsPowerShell\v1.0\powershell.exe'
        if (-not (Test-Path -LiteralPath $exe)) { $exe = 'powershell.exe' }
        $info.FileName = $exe
        # -EncodedCommand evita qualquer problema de aspas no comando.
        # A primeira parte força a saída em UTF-8 (acentos certos).
        $scriptCompleto = "try { [Console]::OutputEncoding = [System.Text.Encoding]::UTF8 } catch { }; " +
            "try { `$OutputEncoding = [System.Text.Encoding]::UTF8 } catch { }; " + $comando
        $codificado = [System.Convert]::ToBase64String(
            [System.Text.Encoding]::Unicode.GetBytes($scriptCompleto))
        $info.Arguments = '-NoProfile -NonInteractive -ExecutionPolicy Bypass -EncodedCommand ' + $codificado
        $info.StandardOutputEncoding = [System.Text.Encoding]::UTF8
        $info.StandardErrorEncoding = [System.Text.Encoding]::UTF8
    } else {
        $exe = Join-Path $env:SystemRoot 'System32\cmd.exe'
        if (-not (Test-Path -LiteralPath $exe)) { $exe = 'cmd.exe' }
        $info.FileName = $exe
        $info.Arguments = '/c ' + $comando
        # O cmd fala na página de código OEM do Windows (ex.: 850 no
        # Brasil); ler nessa codificação mantém os acentos.
        try {
            $paginaOem = [System.Globalization.CultureInfo]::CurrentCulture.TextInfo.OEMCodePage
            $codificacao = [System.Text.Encoding]::GetEncoding($paginaOem)
        } catch {
            $codificacao = [System.Text.Encoding]::Default
        }
        $info.StandardOutputEncoding = $codificacao
        $info.StandardErrorEncoding = $codificacao
    }

    $processo = New-Object System.Diagnostics.Process
    $processo.StartInfo = $info
    try {
        [void]$processo.Start()
    } catch {
        Registrar 'Não consegui iniciar o comando.'
        Enviar-Erro $Resposta 500 'não consegui iniciar o comando'
        $processo.Dispose()
        return
    }

    # Ler saída e erro ao mesmo tempo (senão um comando que escreve
    # muito pode travar esperando o outro lado ser lido).
    $tarefaSaida = $processo.StandardOutput.ReadToEndAsync()
    $tarefaErro  = $processo.StandardError.ReadToEndAsync()

    $terminou = $processo.WaitForExit($timeoutSeg * 1000)
    $codigoSaida = -1
    if ($terminou) {
        $codigoSaida = $processo.ExitCode
    } else {
        # Mata o processo principal. Processos filhos que ele tenha
        # aberto podem continuar (limitação do .NET Framework).
        try { $processo.Kill() } catch { }
        [void]$processo.WaitForExit(3000)
    }

    $saidaPadrao = ''
    $saidaErro = ''
    try {
        if ($tarefaSaida.Wait(3000)) { $saidaPadrao = [string]$tarefaSaida.Result }
    } catch { }
    try {
        if ($tarefaErro.Wait(3000)) { $saidaErro = [string]$tarefaErro.Result }
    } catch { }
    $processo.Dispose()

    $saida = $saidaPadrao
    if (-not [string]::IsNullOrEmpty($saidaErro)) {
        if (-not [string]::IsNullOrEmpty($saida) -and
            -not $saida.EndsWith("`n")) {
            $saida = $saida + "`r`n"
        }
        $saida = $saida + $saidaErro
    }

    $truncado = $false
    if ($saida.Length -gt 20000) {
        $saida = $saida.Substring(0, 20000)
        $truncado = $true
    }

    $duracao = [int]((Get-Date) - $inicio).TotalSeconds
    if ($terminou) {
        Registrar ("Comando terminou em " + $duracao + "s (código de saída " + $codigoSaida + ").")
        # ok=true mesmo com código de saída diferente de zero: o
        # comando rodou; quem chama olha o codigoSaida.
        Enviar-Json $Resposta 200 ([ordered]@{
            ok          = $true
            saida       = $saida
            codigoSaida = $codigoSaida
            truncado    = $truncado
        })
    } else {
        Registrar ("Comando passou do limite de " + $timeoutSeg + "s e foi encerrado.")
        Enviar-Json $Resposta 200 ([ordered]@{
            ok          = $false
            erro        = 'tempo esgotado; comando encerrado'
            saida       = $saida
            codigoSaida = -1
            truncado    = $truncado
        })
    }
}

# ------------------------------------------------------------------
# Arquivos
# ------------------------------------------------------------------
function Resolver-Caminho {
    param([string]$Caminho)
    if ([string]::IsNullOrWhiteSpace($Caminho)) {
        return $env:USERPROFILE
    }
    $resolvido = [System.Environment]::ExpandEnvironmentVariables($Caminho.Trim())
    if ($resolvido -eq '~') {
        return $env:USERPROFILE
    }
    if ($resolvido.StartsWith('~\') -or $resolvido.StartsWith('~/')) {
        $resolvido = Join-Path $env:USERPROFILE $resolvido.Substring(2)
    }
    if (-not [System.IO.Path]::IsPathRooted($resolvido)) {
        $resolvido = Join-Path $env:USERPROFILE $resolvido
    }
    return $resolvido
}

function Tratar-ListarArquivos {
    param($Resposta, $Dados)
    $caminho = Resolver-Caminho (Obter-Texto $Dados 'caminho' '')

    if (-not (Test-Path -LiteralPath $caminho)) {
        Enviar-Erro $Resposta 404 'pasta não encontrada'
        return
    }
    $pasta = Get-Item -LiteralPath $caminho -Force -ErrorAction SilentlyContinue
    if ($null -eq $pasta -or -not $pasta.PSIsContainer) {
        Enviar-Erro $Resposta 400 'o caminho não é uma pasta'
        return
    }

    try {
        $todos = @(Get-ChildItem -LiteralPath $caminho -Force -ErrorAction Stop |
            Sort-Object { -not $_.PSIsContainer }, Name)
    } catch {
        Enviar-Erro $Resposta 403 'não consegui listar esta pasta'
        return
    }

    $truncado = ($todos.Count -gt 500)
    $itens = New-Object System.Collections.ArrayList
    $quantidade = $todos.Count
    if ($quantidade -gt 500) { $quantidade = 500 }
    for ($i = 0; $i -lt $quantidade; $i++) {
        $item = $todos[$i]
        $tipo = 'arquivo'
        $tamanho = [int64]0
        if ($item.PSIsContainer) {
            $tipo = 'pasta'
        } else {
            try { $tamanho = [int64]$item.Length } catch { $tamanho = [int64]0 }
        }
        [void]$itens.Add([ordered]@{
            nome       = $item.Name
            tipo       = $tipo
            tamanho    = $tamanho
            modificado = $item.LastWriteTime.ToString('yyyy-MM-ddTHH:mm:ss')
        })
    }

    Registrar 'Pasta listada.'
    Enviar-Json $Resposta 200 ([ordered]@{
        ok       = $true
        caminho  = $pasta.FullName
        itens    = $itens
        truncado = $truncado
    })
}

function Tratar-LerArquivo {
    param($Resposta, $Dados)
    $caminho = Resolver-Caminho (Obter-Texto $Dados 'caminho' '')

    if (-not (Test-Path -LiteralPath $caminho -PathType Leaf)) {
        Enviar-Erro $Resposta 404 'arquivo não encontrado'
        return
    }
    $arquivo = Get-Item -LiteralPath $caminho -Force -ErrorAction SilentlyContinue
    if ($null -eq $arquivo) {
        Enviar-Erro $Resposta 404 'arquivo não encontrado'
        return
    }
    if ($arquivo.Length -gt 5 * 1024 * 1024) {
        Enviar-Erro $Resposta 413 'arquivo grande demais para ler'
        return
    }

    try {
        $bytes = [System.IO.File]::ReadAllBytes($arquivo.FullName)
    } catch {
        Enviar-Erro $Resposta 403 'não consegui ler este arquivo'
        return
    }

    # Binário? Byte zero no começo é o sinal clássico.
    $trecho = $bytes.Length
    if ($trecho -gt 8192) { $trecho = 8192 }
    for ($i = 0; $i -lt $trecho; $i++) {
        if ($bytes[$i] -eq 0) {
            # UTF-16 tem zeros legítimos; só é binário se não tiver BOM.
            $temBomUtf16 = ($bytes.Length -ge 2 -and
                (($bytes[0] -eq 255 -and $bytes[1] -eq 254) -or
                 ($bytes[0] -eq 254 -and $bytes[1] -eq 255)))
            if (-not $temBomUtf16) {
                Enviar-Erro $Resposta 415 'arquivo binário; não dá para ler como texto'
                return
            }
            break
        }
    }

    if ($bytes.Length -ge 2 -and $bytes[0] -eq 255 -and $bytes[1] -eq 254) {
        $conteudo = [System.Text.Encoding]::Unicode.GetString($bytes)
    } elseif ($bytes.Length -ge 2 -and $bytes[0] -eq 254 -and $bytes[1] -eq 255) {
        $conteudo = [System.Text.Encoding]::BigEndianUnicode.GetString($bytes)
    } else {
        $conteudo = [System.Text.Encoding]::UTF8.GetString($bytes)
    }
    if ($conteudo.Length -gt 0 -and $conteudo[0] -eq [char]0xFEFF) {
        $conteudo = $conteudo.Substring(1)
    }

    $truncado = $false
    if ($conteudo.Length -gt 50000) {
        $conteudo = $conteudo.Substring(0, 50000)
        $truncado = $true
    }

    Registrar 'Arquivo lido.'
    Enviar-Json $Resposta 200 ([ordered]@{
        ok       = $true
        conteudo = $conteudo
        truncado = $truncado
    })
}

function Tratar-EscreverArquivo {
    param($Resposta, $Dados)
    $caminhoBruto = Obter-Texto $Dados 'caminho' ''
    if ([string]::IsNullOrWhiteSpace($caminhoBruto)) {
        Enviar-Erro $Resposta 400 'caminho vazio'
        return
    }
    $caminho = Resolver-Caminho $caminhoBruto
    $conteudo = Obter-Texto $Dados 'conteudo' ''
    $acrescentar = Obter-Booleano $Dados 'acrescentar' $false

    if (Test-Path -LiteralPath $caminho -PathType Container) {
        Enviar-Erro $Resposta 400 'o caminho é uma pasta'
        return
    }

    try {
        $pastaPai = [System.IO.Path]::GetDirectoryName($caminho)
        if (-not [string]::IsNullOrEmpty($pastaPai) -and
            -not (Test-Path -LiteralPath $pastaPai)) {
            [void][System.IO.Directory]::CreateDirectory($pastaPai)
        }
        $utf8SemBom = New-Object System.Text.UTF8Encoding($false)
        if ($acrescentar) {
            [System.IO.File]::AppendAllText($caminho, $conteudo, $utf8SemBom)
        } else {
            [System.IO.File]::WriteAllText($caminho, $conteudo, $utf8SemBom)
        }
    } catch {
        Enviar-Erro $Resposta 403 'não consegui escrever este arquivo'
        return
    }

    Registrar 'Arquivo escrito.'
    Enviar-Json $Resposta 200 ([ordered]@{ ok = $true })
}

# ------------------------------------------------------------------
# Mouse, teclas e tela (System.Windows.Forms / System.Drawing)
# ------------------------------------------------------------------
$script:InterfaceGraficaPronta = $false

function Preparar-InterfaceGrafica {
    if ($script:InterfaceGraficaPronta) { return $true }
    try {
        Add-Type -AssemblyName System.Windows.Forms -ErrorAction Stop
        Add-Type -AssemblyName System.Drawing -ErrorAction Stop

        $tipoNativo = ([System.Management.Automation.PSTypeName]'ChatNotebook.Native').Type
        if ($null -eq $tipoNativo) {
            $definicao = @'
[System.Runtime.InteropServices.DllImport("user32.dll")]
public static extern bool SetProcessDPIAware();
[System.Runtime.InteropServices.DllImport("user32.dll")]
public static extern void mouse_event(uint dwFlags, uint dx, uint dy, uint dwData, System.UIntPtr dwExtraInfo);
'@
            Add-Type -Namespace ChatNotebook -Name Native -MemberDefinition $definicao -ErrorAction Stop
        }
        # Sem isto, em tela com escala (125%, 150%) a captura e o
        # mouse podem ficar deslocados.
        try { [void][ChatNotebook.Native]::SetProcessDPIAware() } catch { }

        $script:InterfaceGraficaPronta = $true
        return $true
    } catch {
        Registrar ("Aviso: mouse/teclas/tela indisponíveis: " + $_.Exception.Message)
        return $false
    }
}

function Enviar-EventoMouse {
    param([uint32]$Bandeiras, [uint32]$DadosExtra = 0)
    [ChatNotebook.Native]::mouse_event(
        $Bandeiras, [uint32]0, [uint32]0, $DadosExtra, [System.UIntPtr]::Zero)
}

function Tratar-Mouse {
    param($Resposta, $Dados)
    $acao = (Obter-Texto $Dados 'acao' '').Trim().ToLowerInvariant()
    $acoesValidas = @('mover', 'clicar', 'clicar_direito', 'clicar_duplo', 'rolar')
    if ($acoesValidas -notcontains $acao) {
        Enviar-Erro $Resposta 400 'ação de mouse desconhecida'
        return
    }
    if (-not (Preparar-InterfaceGrafica)) {
        Enviar-Erro $Resposta 500 'mouse indisponível neste notebook'
        return
    }

    try {
        $limites = [System.Windows.Forms.Screen]::PrimaryScreen.Bounds

        # Coordenadas relativas 0..1000 da tela principal.
        # Se x/y não vierem, mantém a posição atual do cursor.
        $temX = ($null -ne (Obter-Valor $Dados 'x'))
        $temY = ($null -ne (Obter-Valor $Dados 'y'))
        if ($temX -or $temY) {
            $xRelativo = Obter-Inteiro $Dados 'x' 0
            $yRelativo = Obter-Inteiro $Dados 'y' 0
            if ($xRelativo -lt 0) { $xRelativo = 0 }
            if ($xRelativo -gt 1000) { $xRelativo = 1000 }
            if ($yRelativo -lt 0) { $yRelativo = 0 }
            if ($yRelativo -gt 1000) { $yRelativo = 1000 }

            $atual = [System.Windows.Forms.Cursor]::Position
            $pixelX = $atual.X
            $pixelY = $atual.Y
            if ($temX) {
                $pixelX = $limites.X + [int][Math]::Round(
                    $xRelativo / 1000.0 * ($limites.Width - 1))
            }
            if ($temY) {
                $pixelY = $limites.Y + [int][Math]::Round(
                    $yRelativo / 1000.0 * ($limites.Height - 1))
            }
            [System.Windows.Forms.Cursor]::Position =
                New-Object System.Drawing.Point($pixelX, $pixelY)
            Start-Sleep -Milliseconds 30
        }

        # Bandeiras do mouse_event (user32).
        $esquerdoDesce = [uint32]0x0002
        $esquerdoSobe  = [uint32]0x0004
        $direitoDesce  = [uint32]0x0008
        $direitoSobe   = [uint32]0x0010
        $rodinha       = [uint32]0x0800

        switch ($acao) {
            'clicar' {
                Enviar-EventoMouse $esquerdoDesce
                Start-Sleep -Milliseconds 40
                Enviar-EventoMouse $esquerdoSobe
            }
            'clicar_direito' {
                Enviar-EventoMouse $direitoDesce
                Start-Sleep -Milliseconds 40
                Enviar-EventoMouse $direitoSobe
            }
            'clicar_duplo' {
                Enviar-EventoMouse $esquerdoDesce
                Start-Sleep -Milliseconds 40
                Enviar-EventoMouse $esquerdoSobe
                Start-Sleep -Milliseconds 80
                Enviar-EventoMouse $esquerdoDesce
                Start-Sleep -Milliseconds 40
                Enviar-EventoMouse $esquerdoSobe
            }
            'rolar' {
                # rolagem positiva = para cima; negativa = para baixo.
                # Cada unidade vale um "clique" da rodinha (120).
                $rolagem = Obter-Inteiro $Dados 'rolagem' -3
                if ($rolagem -eq 0) { $rolagem = -3 }
                if ($rolagem -gt 50) { $rolagem = 50 }
                if ($rolagem -lt -50) { $rolagem = -50 }
                $valor = [int64]$rolagem * 120
                $dadosRodinha = [uint32]($valor -band [int64]4294967295)
                Enviar-EventoMouse $rodinha $dadosRodinha
            }
        }

        $posicao = [System.Windows.Forms.Cursor]::Position
        Registrar ("Mouse: " + $acao + ".")
        # x1000/y1000: posição relativa 0..1000 (v3.10, o
        # aplicativo desenha a seta grande na prévia).
        $x1000 = 500
        $y1000 = 500
        if ($limites.Width -gt 1) {
            $x1000 = [int][Math]::Round(
                ($posicao.X - $limites.X) * 1000.0 /
                ($limites.Width - 1))
        }
        if ($limites.Height -gt 1) {
            $y1000 = [int][Math]::Round(
                ($posicao.Y - $limites.Y) * 1000.0 /
                ($limites.Height - 1))
        }
        if ($x1000 -lt 0) { $x1000 = 0 }
        if ($x1000 -gt 1000) { $x1000 = 1000 }
        if ($y1000 -lt 0) { $y1000 = 0 }
        if ($y1000 -gt 1000) { $y1000 = 1000 }
        Enviar-Json $Resposta 200 ([ordered]@{
            ok    = $true
            x     = $posicao.X
            y     = $posicao.Y
            x1000 = $x1000
            y1000 = $y1000
        })
    } catch {
        Enviar-Erro $Resposta 500 'não consegui mexer no mouse'
    }
}

function Escapar-ParaSendKeys {
    # No SendKeys, + ^ % ~ ( ) [ ] { } são comandos; para digitar o
    # caractere mesmo, ele vai entre chaves: {+}, {%}, {{} etc.
    param([string]$Texto)
    $montador = New-Object System.Text.StringBuilder
    $especiais = '+^%~()[]{}'
    foreach ($caractere in $Texto.ToCharArray()) {
        if ($caractere -eq "`r") {
            continue
        } elseif ($caractere -eq "`n") {
            [void]$montador.Append('{ENTER}')
        } elseif ($caractere -eq "`t") {
            [void]$montador.Append('{TAB}')
        } elseif ($especiais.IndexOf($caractere) -ge 0) {
            [void]$montador.Append('{')
            [void]$montador.Append($caractere)
            [void]$montador.Append('}')
        } else {
            [void]$montador.Append($caractere)
        }
    }
    return $montador.ToString()
}

function Tratar-Teclas {
    param($Resposta, $Dados)
    $texto = Obter-Texto $Dados 'texto' ''
    $teclas = Obter-Texto $Dados 'teclas' ''

    if ([string]::IsNullOrEmpty($texto) -and [string]::IsNullOrEmpty($teclas)) {
        Enviar-Erro $Resposta 400 'nada para digitar'
        return
    }
    if ($texto.Length -gt 10000 -or $teclas.Length -gt 1000) {
        Enviar-Erro $Resposta 413 'texto longo demais para digitar'
        return
    }
    if (-not (Preparar-InterfaceGrafica)) {
        Enviar-Erro $Resposta 500 'teclado indisponível neste notebook'
        return
    }

    try {
        if (-not [string]::IsNullOrEmpty($texto)) {
            [System.Windows.Forms.SendKeys]::SendWait((Escapar-ParaSendKeys $texto))
            Registrar 'Texto digitado.'
        }
        if (-not [string]::IsNullOrEmpty($teclas)) {
            # Aqui quem chama já manda no formato do SendKeys,
            # por exemplo {ENTER}, {ESC}, ^c (Ctrl+C), %{F4} (Alt+F4).
            [System.Windows.Forms.SendKeys]::SendWait($teclas)
            Registrar 'Teclas especiais enviadas.'
        }
        Enviar-Json $Resposta 200 ([ordered]@{ ok = $true })
    } catch {
        Enviar-Erro $Resposta 500 'não consegui digitar'
    }
}

function Tratar-Tela {
    param($Resposta)
    if (-not (Preparar-InterfaceGrafica)) {
        Enviar-Erro $Resposta 500 'captura de tela indisponível neste notebook'
        return
    }

    $imagem = $null
    $desenho = $null
    $memoria = $null
    try {
        $limites = [System.Windows.Forms.Screen]::PrimaryScreen.Bounds
        $imagem = New-Object System.Drawing.Bitmap($limites.Width, $limites.Height)
        $desenho = [System.Drawing.Graphics]::FromImage($imagem)
        $desenho.CopyFromScreen($limites.X, $limites.Y, 0, 0, $imagem.Size)
        $desenho.Dispose()
        $desenho = $null

        if ($imagem.Width -gt 1280) {
            $novaLargura = 1280
            $novaAltura = [int][Math]::Round($imagem.Height * 1280.0 / $imagem.Width)
            if ($novaAltura -lt 1) { $novaAltura = 1 }
            $reduzida = New-Object System.Drawing.Bitmap($novaLargura, $novaAltura)
            $desenho = [System.Drawing.Graphics]::FromImage($reduzida)
            $desenho.InterpolationMode =
                [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
            $desenho.DrawImage($imagem, 0, 0, $novaLargura, $novaAltura)
            $desenho.Dispose()
            $desenho = $null
            $imagem.Dispose()
            $imagem = $reduzida
        }

        $memoria = New-Object System.IO.MemoryStream
        $imagem.Save($memoria, [System.Drawing.Imaging.ImageFormat]::Png)
        $bytes = $memoria.ToArray()

        # Posição do cursor nos cabeçalhos (v3.10): o
        # aplicativo desenha a seta grande por cima da
        # imagem, no lugar real do cursor.
        try {
            $cursor = [System.Windows.Forms.Cursor]::Position
            $cx = 500
            $cy = 500
            if ($limites.Width -gt 1) {
                $cx = [int][Math]::Round(
                    ($cursor.X - $limites.X) * 1000.0 /
                    ($limites.Width - 1))
            }
            if ($limites.Height -gt 1) {
                $cy = [int][Math]::Round(
                    ($cursor.Y - $limites.Y) * 1000.0 /
                    ($limites.Height - 1))
            }
            if ($cx -lt 0) { $cx = 0 }
            if ($cx -gt 1000) { $cx = 1000 }
            if ($cy -lt 0) { $cy = 0 }
            if ($cy -gt 1000) { $cy = 1000 }
            $Resposta.Headers.Add('X-Cursor-X', "$cx")
            $Resposta.Headers.Add('X-Cursor-Y', "$cy")
        } catch { }
        Registrar 'Tela capturada.'
        Enviar-Bytes $Resposta 200 $bytes 'image/png'
    } catch {
        Enviar-Erro $Resposta 500 'não consegui capturar a tela'
    } finally {
        if ($null -ne $desenho) { $desenho.Dispose() }
        if ($null -ne $imagem) { $imagem.Dispose() }
        if ($null -ne $memoria) { $memoria.Dispose() }
    }
}

# ------------------------------------------------------------------
# Roteamento das requisições
# ------------------------------------------------------------------
function Tratar-Requisicao {
    param($Contexto)
    $requisicao = $Contexto.Request
    $resposta = $Contexto.Response
    $metodo = $requisicao.HttpMethod.ToUpperInvariant()
    $caminho = '/'
    if ($null -ne $requisicao.Url) {
        $caminho = $requisicao.Url.AbsolutePath
    }
    if ($caminho.Length -gt 1 -and $caminho.EndsWith('/')) {
        $caminho = $caminho.Substring(0, $caminho.Length - 1)
    }
    $caminho = $caminho.ToLowerInvariant()

    # Só rede local, sem exceção.
    $enderecoRemoto = $null
    if ($null -ne $requisicao.RemoteEndPoint) {
        $enderecoRemoto = $requisicao.RemoteEndPoint.Address
    }
    if (-not (Testar-IpPrivado $enderecoRemoto)) {
        $origem = 'desconhecida'
        if ($null -ne $enderecoRemoto) { $origem = $enderecoRemoto.ToString() }
        Registrar ("Conexão recusada: origem fora da rede local (" + $origem + ").")
        Enviar-Erro $resposta 403 'só rede local'
        return
    }

    $rotasConhecidas = @(
        '/status', '/parear', '/executar',
        '/arquivos/listar', '/arquivos/ler', '/arquivos/escrever',
        '/mouse', '/teclas', '/tela', '/revogar'
    )
    if ($rotasConhecidas -notcontains $caminho) {
        Enviar-Erro $resposta 404 'não encontrado'
        return
    }

    # Método esperado de cada rota.
    $metodoEsperado = 'POST'
    if ($caminho -eq '/status' -or $caminho -eq '/tela') {
        $metodoEsperado = 'GET'
    }
    if ($metodo -ne $metodoEsperado) {
        Enviar-Erro $resposta 405 'método não permitido'
        return
    }

    # /status é a única rota que responde (o básico) sem token.
    if ($caminho -eq '/status') {
        $pareado = (-not [string]::IsNullOrEmpty($script:TokenHash))
        if (Testar-Token $requisicao) {
            Enviar-Json $resposta 200 ([ordered]@{
                ok         = $true
                pareado    = $pareado
                nome       = $script:NomeServico
                versao     = $script:VersaoServico
                computador = $env:COMPUTERNAME
                usuario    = $env:USERNAME
                sistema    = (Obter-Sistema)
            })
        } else {
            Enviar-Json $resposta 200 ([ordered]@{
                ok      = $true
                pareado = $pareado
                nome    = $script:NomeServico
                versao  = $script:VersaoServico
            })
        }
        return
    }

    # Todas as outras rotas, menos /parear, exigem o token.
    if ($caminho -ne '/parear' -and -not (Testar-Token $requisicao)) {
        Registrar ("Acesso negado sem token válido: " + $caminho)
        Enviar-Erro $resposta 401 'não autorizado'
        return
    }

    if ($caminho -eq '/tela') {
        Tratar-Tela $resposta
        return
    }

    # Daqui em diante é tudo POST com corpo JSON.
    $corpo = Ler-Corpo $requisicao
    if ($null -eq $corpo) {
        Enviar-Erro $resposta 413 'corpo grande demais'
        return
    }
    $dados = $null
    if (-not [string]::IsNullOrWhiteSpace($corpo)) {
        try {
            $dados = ConvertFrom-Json -InputObject $corpo -ErrorAction Stop
        } catch {
            Enviar-Erro $resposta 400 'JSON inválido'
            return
        }
    }
    if ($null -eq $dados -or
        $dados -isnot [System.Management.Automation.PSCustomObject]) {
        $dados = New-Object PSObject
    }

    switch ($caminho) {
        '/parear'           { Tratar-Parear $resposta $dados }
        '/executar'         { Tratar-Executar $resposta $dados }
        '/arquivos/listar'  { Tratar-ListarArquivos $resposta $dados }
        '/arquivos/ler'     { Tratar-LerArquivo $resposta $dados }
        '/arquivos/escrever' { Tratar-EscreverArquivo $resposta $dados }
        '/mouse'            { Tratar-Mouse $resposta $dados }
        '/teclas'           { Tratar-Teclas $resposta $dados }
        '/revogar' {
            Apagar-Estado
            Gerar-NovoCodigo
            Registrar 'Pareamento revogado pelo aplicativo. O token antigo não vale mais.'
            Mostrar-Codigo
            Enviar-Json $resposta 200 ([ordered]@{ ok = $true })
        }
    }
}

# ------------------------------------------------------------------
# Firewall do Windows (melhor esforço; pode pedir administrador)
# ------------------------------------------------------------------
function Tentar-LiberarFirewall {
    try {
        $saidaShow = & netsh advfirewall firewall show rule 'name=Chat Notebook' 2>&1 | Out-String
        if ($saidaShow -like '*Chat Notebook*') {
            Registrar 'Regra do firewall já existe.'
            return
        }
        $null = & netsh advfirewall firewall add rule 'name=Chat Notebook' dir=in action=allow protocol=TCP "localport=$Porta" profile=private 2>&1 | Out-String
        if ($LASTEXITCODE -eq 0) {
            Registrar 'Regra do firewall criada para a rede privada.'
            return
        }
        throw 'sem permissão'
    } catch {
        Write-Host '  Se o Windows perguntar sobre o firewall, clique em' -ForegroundColor Yellow
        Write-Host '  "Permitir acesso" (rede privada/de casa). Sem isso,' -ForegroundColor Yellow
        Write-Host '  o celular não consegue conectar.' -ForegroundColor Yellow
    }
}

# ------------------------------------------------------------------
# Programa principal
# ------------------------------------------------------------------
if ($Porta -lt 1 -or $Porta -gt 65535) {
    Write-Host 'Porta inválida. Use um número entre 1 e 65535 (padrão: 8765).' -ForegroundColor Red
    exit 1
}

Write-Host ''
Write-Host '  ============================================' -ForegroundColor Cyan
Write-Host '  CHAT NOTEBOOK' -ForegroundColor Cyan
Write-Host '  Companheiro Windows do aplicativo Chat' -ForegroundColor Cyan
Write-Host '  ============================================' -ForegroundColor Cyan
Write-Host ''
Write-Host '  Deixe esta janela aberta enquanto usar o aplicativo.'
Write-Host '  Para parar: feche esta janela, aperte Q ou Ctrl+C.'
Write-Host '  Aperte R para gerar um código de pareamento novo.'
Write-Host '  Use só no Wi-Fi da sua casa, nunca em Wi-Fi público.'
Write-Host ''

Carregar-Estado
if (-not [string]::IsNullOrEmpty($script:TokenHash)) {
    $nomePareado = Limpar-TextoParaJanela $script:AparelhoPareado 60
    if ([string]::IsNullOrEmpty($nomePareado)) { $nomePareado = 'um aparelho' }
    Registrar ("Já existe pareamento com: " + $nomePareado +
        " (ele continua valendo; um pareamento novo substitui).")
}

$ouvinte = New-Object System.Net.HttpListener
$prefixoRede = 'http://+:' + $Porta + '/'
$prefixoLocal = 'http://localhost:' + $Porta + '/'

try {
    $ouvinte.Prefixes.Add($prefixoRede)
    $ouvinte.Start()
    $script:EscutandoNaRede = $true
} catch {
    $erroRede = $_.Exception.Message
    try { $ouvinte.Close() } catch { }
    $ouvinte = New-Object System.Net.HttpListener
    try {
        $ouvinte.Prefixes.Add($prefixoLocal)
        $ouvinte.Start()
        $script:EscutandoNaRede = $false
    } catch {
        Write-Host '  Não consegui abrir a porta.' -ForegroundColor Red
        Write-Host ("  Erro: " + $_.Exception.Message) -ForegroundColor Red
        Write-Host '  Talvez outro programa já esteja usando essa porta,' -ForegroundColor Yellow
        Write-Host '  ou outra janela do Chat Notebook já esteja aberta.' -ForegroundColor Yellow
        Write-Host '  Feche a outra janela e tente de novo.' -ForegroundColor Yellow
        exit 1
    }

    # Caiu para localhost: o celular NÃO alcança assim. Explica o conserto.
    Write-Host ''
    Write-Host '  ATENÇÃO: o Windows não deixou escutar na rede.' -ForegroundColor Red
    Write-Host '  Por enquanto só este notebook alcança o programa;' -ForegroundColor Red
    Write-Host '  o celular NÃO vai conseguir conectar assim.' -ForegroundColor Red
    Write-Host ("  (detalhe: " + $erroRede + ")") -ForegroundColor DarkGray
    Write-Host ''
    Write-Host '  Para consertar de uma vez (recomendado):' -ForegroundColor Yellow
    Write-Host '  1) Abra o Prompt de Comando como administrador' -ForegroundColor Yellow
    Write-Host '     (menu Iniciar, digite cmd, clique com o botão' -ForegroundColor Yellow
    Write-Host '     direito em "Prompt de Comando" e escolha' -ForegroundColor Yellow
    Write-Host '     "Executar como administrador").' -ForegroundColor Yellow
    Write-Host '  2) Cole este comando e aperte Enter:' -ForegroundColor Yellow
    Write-Host ''
    Write-Host ('     netsh http add urlacl url=http://+:' + $Porta + '/ user="' + $env:USERNAME + '"') -ForegroundColor Green
    Write-Host ''
    Write-Host '  3) Feche esta janela e abra o chat-notebook.bat de novo.' -ForegroundColor Yellow
    Write-Host ''
    Write-Host '  Alternativa rápida: fechar esta janela e abrir o' -ForegroundColor Yellow
    Write-Host '  chat-notebook.bat com o botão direito > "Executar' -ForegroundColor Yellow
    Write-Host '  como administrador". Funciona, mas aí os comandos' -ForegroundColor Yellow
    Write-Host '  do aplicativo rodam como administrador também;' -ForegroundColor Yellow
    Write-Host '  o comando acima é o jeito mais seguro.' -ForegroundColor Yellow
    Write-Host ''
}

if ($script:EscutandoNaRede) {
    Tentar-LiberarFirewall
    Write-Host ''
    Write-Host ("  Porta: " + $Porta)
    $ips = @(Obter-IpsLocais)
    if ($ips.Count -gt 0) {
        Write-Host '  Endereço(s) deste notebook na rede de casa:'
        foreach ($ip in $ips) {
            Write-Host ("    http://" + $ip + ":" + $Porta) -ForegroundColor Green
        }
        Write-Host '  No aplicativo Chat, digite um desses IPs e a porta.'
    } else {
        Write-Host '  Não achei IP de rede local. Confira se o notebook' -ForegroundColor Yellow
        Write-Host '  está conectado no Wi-Fi (ou no cabo) da casa.' -ForegroundColor Yellow
    }
} else {
    Write-Host ("  Escutando só neste notebook: http://localhost:" + $Porta) -ForegroundColor Yellow
}

Gerar-NovoCodigo
Mostrar-Codigo
Registrar 'Pronto. Esperando o aplicativo conectar...'

# Laço principal: espera requisições, mas acorda a cada meio segundo
# para ouvir as teclas R (novo código) e Q (sair) e avisar quando o
# código expirar. Cada requisição é tratada uma de cada vez.
$assincrono = $null
try {
    $assincrono = $ouvinte.BeginGetContext($null, $null)
    $continuar = $true
    while ($continuar -and $ouvinte.IsListening) {
        $chegou = $false
        try {
            $chegou = $assincrono.AsyncWaitHandle.WaitOne(500)
        } catch {
            break
        }

        if ($chegou) {
            $contexto = $null
            try {
                $contexto = $ouvinte.EndGetContext($assincrono)
            } catch {
                $contexto = $null
            }
            # Já deixa a próxima espera armada antes de tratar esta.
            try {
                $assincrono = $ouvinte.BeginGetContext($null, $null)
            } catch {
                $continuar = $false
            }
            if ($null -ne $contexto) {
                try {
                    Tratar-Requisicao $contexto
                } catch {
                    Registrar ("Erro interno ao tratar requisição: " + $_.Exception.Message)
                    try {
                        Enviar-Erro $contexto.Response 500 'erro interno'
                    } catch { }
                }
            }
            continue
        }

        # Nada chegou: confere expiração do código e teclas R/Q.
        if (-not $script:CodigoExpiradoAvisado -and
            $null -ne $script:CodigoPareamento -and (Codigo-Expirado)) {
            $script:CodigoExpiradoAvisado = $true
            Write-Host ''
            Write-Host '  O código de pareamento expirou.' -ForegroundColor Yellow
            Write-Host '  Aperte R para gerar um código novo.' -ForegroundColor Yellow
            Write-Host ''
        }

        if ($script:TecladoDisponivel) {
            try {
                if ([Console]::KeyAvailable) {
                    $tecla = [Console]::ReadKey($true)
                    $caractere = [string]$tecla.KeyChar
                    if ($caractere -eq 'r' -or $caractere -eq 'R') {
                        Gerar-NovoCodigo
                        Registrar 'Código novo gerado.'
                        Mostrar-Codigo
                    } elseif ($caractere -eq 'q' -or $caractere -eq 'Q') {
                        Registrar 'Encerrando (tecla Q).'
                        $continuar = $false
                    }
                }
            } catch {
                $script:TecladoDisponivel = $false
            }
        }
    }
} finally {
    try { $ouvinte.Stop() } catch { }
    try { $ouvinte.Close() } catch { }
}

Write-Host ''
Registrar 'Chat Notebook parado. Até logo!'
exit 0
