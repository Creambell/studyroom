$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
try {
    if (!(Get-Command java -ErrorAction SilentlyContinue)) {
        throw 'Java 17 이상이 필요합니다. JDK를 설치한 뒤 다시 실행해 주세요.'
    }
    $jar = Join-Path $PSScriptRoot 'build/libs/studyroom.jar'
    if (!(Test-Path -LiteralPath $jar)) {
        Write-Host '첫 실행을 준비하고 있어요. 인터넷 연결이 필요합니다.'
        & "$PSScriptRoot/gradlew.bat" bootJar
        if ($LASTEXITCODE -ne 0) { throw '빌드에 실패했습니다. 위 오류를 확인해 주세요.' }
    }
    $port = if ($env:PORT) { $env:PORT } else { '8080' }
    $url = "http://localhost:$port"
    $browserJob = Start-Job -ArgumentList $url -ScriptBlock {
        param($address)
        for ($attempt = 0; $attempt -lt 90; $attempt++) {
            try {
                $health = Invoke-WebRequest "$address/health" -UseBasicParsing -TimeoutSec 1
                if ($health.Content.Trim() -eq 'ok') {
                    Start-Process $address
                    break
                }
            } catch {}
            Start-Sleep -Seconds 1
        }
    }
    Write-Host "스터디룸을 시작합니다. $url"
    Write-Host '종료할 때는 이 창에서 Ctrl+C를 누르세요.'
    try {
        & java -jar $jar
        $appExitCode = $LASTEXITCODE
    } finally {
        Stop-Job $browserJob -ErrorAction SilentlyContinue
        Remove-Job $browserJob -Force -ErrorAction SilentlyContinue
    }
    exit $appExitCode
} catch {
    Write-Host $_.Exception.Message -ForegroundColor Red
    exit 1
}

