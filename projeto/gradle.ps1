# .\gradle.ps1 build (monta o mod)   .\gradle.ps1 runClient (abre o jogo)   .\gradle.ps1 runTestes (testes sem abrir o jogo)
param([string[]]$Tarefas = @('build'))
$env:GRADLE_USER_HOME="$env:USERPROFILE\.mcreator\gradle"; $env:JAVA_HOME='C:\Program Files\Pylo\MCreator\jdk'
Set-Location $PSScriptRoot
# cada pasta tem o seu historico: com um so, montar numa pasta apaga as classes da outra, e o jogo aberto cai
$pasta = $Tarefas | Where-Object { $_ -like '-Ppasta=*' } | Select-Object -First 1
if ($pasta) { $Tarefas += '--project-cache-dir'; $Tarefas += '.gradle_' + $pasta.Substring(8) }
& .\gradlew.bat @Tarefas --console=plain
"SAIDA $LASTEXITCODE"
