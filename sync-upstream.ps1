# sync-upstream.ps1
# Подтягивает обновления из breezy-weather/breezy-weather в локальную ветку main.
# Использование:
#   powershell -ExecutionPolicy Bypass -File .\sync-upstream.ps1
#   powershell -ExecutionPolicy Bypass -File .\sync-upstream.ps1 -Rebase -Push
[CmdletBinding()]
param(
    [switch]$Rebase,   # переставить свои коммиты поверх upstream (git rebase) вместо merge
    [switch]$Push      # после успешного обновления запушить ветку в origin
)

$ErrorActionPreference = 'Stop'
$branch = 'main'
$stamp  = Get-Date -Format 'yyyyMMdd-HHmm'

# Чтобы русские сообщения не превращались в кракозябры в консоли Windows
try {
    & chcp 65001 | Out-Null
    [Console]::OutputEncoding = [System.Text.Encoding]::UTF8
} catch { }

Set-Location -Path $PSScriptRoot

function Invoke-Git {
    param([Parameter(ValueFromRemainingArguments = $true)][string[]]$Args)
    & git @Args
    if ($LASTEXITCODE -ne 0) { throw "git $($Args -join ' ') завершился с кодом $LASTEXITCODE" }
}

if (-not (git remote | Select-String -SimpleMatch 'upstream')) {
    Write-Host "Добавляю remote upstream..." -ForegroundColor Cyan
    Invoke-Git remote add upstream https://github.com/breezy-weather/breezy-weather.git
    git remote set-url --push upstream "PUSH-DISABLED-use-origin"
}

$dirty = git status --porcelain
if ($dirty) {
    Write-Host "В рабочей копии есть незакоммиченные изменения. Закоммитьте или спрячьте их (git stash) и повторите." -ForegroundColor Yellow
    exit 1
}

Write-Host "Переключаюсь на ветку $branch..." -ForegroundColor Cyan
Invoke-Git checkout $branch

$backup = "backup-$stamp"
Write-Host "Создаю резервную ветку $backup..." -ForegroundColor Cyan
Invoke-Git branch $backup

Write-Host "Забираю изменения из upstream..." -ForegroundColor Cyan
Invoke-Git fetch upstream --tags

$behind = (git rev-list --count "$branch..upstream/$branch")
$ahead  = (git rev-list --count "upstream/$branch..$branch")
Write-Host "Новых коммитов в оригинале: $behind; ваших коммитов: $ahead"

if ($behind -eq 0) {
    git branch -D $backup | Out-Null
    Write-Host "Обновлений нет, всё актуально." -ForegroundColor Green
    exit 0
}

if ($Rebase) {
    Write-Host "Запускаю git rebase upstream/$branch ..." -ForegroundColor Cyan
    & git rebase "upstream/$branch"
    $code = $LASTEXITCODE
} else {
    Write-Host "Запускаю git merge upstream/$branch ..." -ForegroundColor Cyan
    & git merge --no-edit "upstream/$branch"
    $code = $LASTEXITCODE
}

if ($code -ne 0) {
    Write-Host ""
    Write-Host "ОБНОВЛЕНИЕ ОСТАНОВЛЕНО: конфликты." -ForegroundColor Yellow
    Write-Host "1) Откройте конфликтные файлы (git status покажет список), исправьте их."
    Write-Host "2) git add -A"
    if ($Rebase) { Write-Host "3) git rebase --continue" } else { Write-Host "3) git commit" }
    Write-Host "Отменить всё и вернуться назад:"
    if ($Rebase) { Write-Host "   git rebase --abort" } else { Write-Host "   git merge --abort" }
    Write-Host "   git branch -D $backup"
    exit 1
}

Write-Host "Готово: локальная ветка обновлена." -ForegroundColor Green

if ($Push) {
    Write-Host "Отправляю в origin/$branch ..." -ForegroundColor Cyan
    Invoke-Git push origin $branch
    Write-Host "Отправлено. Резервная ветка $backup осталась локально." -ForegroundColor Green
} else {
    Write-Host "Чтобы опубликовать: git push origin $branch (или запустите скрипт с -Push)."
}
