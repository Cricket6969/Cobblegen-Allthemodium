$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$jdk = Get-ChildItem "$HOME\.gradle\jdks" -Directory -Filter 'eclipse*21-*' -ErrorAction SilentlyContinue | Select-Object -First 1
if ($jdk) { $env:JAVA_HOME = $jdk.FullName }

function Get-ModDependency($file, $url, $hash) {
    if (!(Test-Path $file)) {
        New-Item -ItemType Directory -Force libs | Out-Null
        Invoke-WebRequest $url -OutFile $file
    }
    if ((Get-FileHash $file).Hash -ne $hash) { throw "Unexpected checksum for $file" }
}

Get-ModDependency libs/geckolib.jar 'https://cdn.modrinth.com/data/8BmcQJ2H/versions/k7D9pAsm/geckolib-neoforge-1.21.1-4.9.6.jar' 'F1D8BB6BEB736D566E1EF5F9CF53FFE32D820668C79CA4599C856C61F4AED9EE'
Get-ModDependency libs/jei.jar 'https://cdn.modrinth.com/data/u6dRKJwZ/versions/Eynzc0hl/jei-1.21.1-neoforge-19.76.1.484.jar' '792672A26E6F301916D2E234CA90311A3D9BC4CA2681FB2E4B967B07A97F0554'

Get-ModDependency libs/mezz_config.jar 'https://cdn.modrinth.com/data/7tEfOcA7/versions/SRjy4ICI/mezz_config-1.21.1-neoforge-0.7.6-standalone.jar' 'F84CC83E968E7B7AFD024EFF0D2281249A81C0D7940554F3499188648F92D5B5'

if ($args -contains 'runGameTestServer' -or $args -contains 'smokeClient') {
    & .\gradlew.bat build
    if ($LASTEXITCODE) { exit $LASTEXITCODE }
    $passed = $false
    if ($args -contains 'smokeClient') {
        $tasks = @('-Psmoke','-Pjei','runClient')
        $marker = 'Generator client models passed'
    } else {
        $tasks = @('-PgameTests') + $args
        $marker = 'All \d+ required tests passed'
    }
    & .\gradlew.bat @tasks | ForEach-Object {
        if ($_ -match $marker) { $passed = $true }
        $_
    }
    if (!$passed) { throw 'Test harness did not report success' }
} else {
    & .\gradlew.bat @args
}
exit $LASTEXITCODE

