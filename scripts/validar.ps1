param()

$ErrorActionPreference = 'Stop'
$raizProjeto = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
if ($env:JAVA_HOME) {
    $env:Path = "$env:JAVA_HOME\bin;$env:Path"
}
$pastaGerada = [System.IO.Path]::GetFullPath((Join-Path $raizProjeto 'target'))
if ($pastaGerada -ne (Join-Path $raizProjeto 'target')) {
    throw 'O caminho de build deve permanecer dentro do projeto.'
}
if (Test-Path -LiteralPath $pastaGerada) {
    $itensGerados = @(Get-Item -LiteralPath $pastaGerada -Force) +
        @(Get-ChildItem -LiteralPath $pastaGerada -Recurse -Force)
    foreach ($itemGerado in $itensGerados) {
        if ($itemGerado.Attributes -band [System.IO.FileAttributes]::ReadOnly) {
            $itemGerado.Attributes = $itemGerado.Attributes -band (-bnot [System.IO.FileAttributes]::ReadOnly)
        }
    }
}

Push-Location $raizProjeto
try {
    & '.\mvnw.cmd' clean package
    $resultadoBuild = $LASTEXITCODE
} finally {
    Pop-Location
}
exit $resultadoBuild
