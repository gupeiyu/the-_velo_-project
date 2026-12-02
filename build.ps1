param([switch]$Tests)
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
$javaBin = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin' } else {
    $installed = Get-ChildItem "$env:ProgramFiles/Java" -Directory -Filter 'jdk*' -ErrorAction SilentlyContinue |
        Where-Object { Test-Path (Join-Path $_.FullName 'bin/javac.exe') } | Sort-Object Name -Descending | Select-Object -First 1
    if ($installed) { Join-Path $installed.FullName 'bin' }
    else { Split-Path (Get-Command javac -ErrorAction Stop).Source }
}
$javac = Join-Path $javaBin 'javac.exe'
$jar = Join-Path $javaBin 'jar.exe'
if (!(Test-Path -LiteralPath $javac) -or !(Test-Path -LiteralPath $jar)) { throw 'JDK 17+ required. Set JAVA_HOME to your JDK folder.' }
New-Item -ItemType Directory -Force -Path 'build/classes','build/test-classes' | Out-Null
$sources = @(Get-ChildItem 'src/main/java' -Recurse -Filter '*.java' | ForEach-Object { '"' + $_.FullName.Replace('\','/') + '"' })
[IO.File]::WriteAllLines((Join-Path $PSScriptRoot 'build/sources.txt'), $sources, [Text.UTF8Encoding]::new($false))
& $javac --release 17 -encoding UTF-8 -d build/classes '@build/sources.txt'
if ($LASTEXITCODE -ne 0) { throw 'Java compilation failed.' }
Copy-Item 'src/main/resources/*' 'build/classes/' -Force
& $jar "-J-Djava.io.tmpdir=$PSScriptRoot/build" --create --file (Join-Path $PSScriptRoot 'velo-app.jar') --main-class com.ebike.Main -C build/classes .
if ($LASTEXITCODE -ne 0) { throw 'JAR packaging failed.' }
if ($Tests) {
    $testSources = @(Get-ChildItem 'src/test/java' -Recurse -Filter '*.java' | ForEach-Object { '"' + $_.FullName.Replace('\','/') + '"' })
    [IO.File]::WriteAllLines((Join-Path $PSScriptRoot 'build/test-sources.txt'), $testSources, [Text.UTF8Encoding]::new($false))
    & $javac --release 17 -encoding UTF-8 -cp 'build/classes;lib/*' -d build/test-classes '@build/test-sources.txt'
    if ($LASTEXITCODE -ne 0) { throw 'Test compilation failed.' }
    & (Join-Path $javaBin 'java.exe') '-Dfile.encoding=UTF-8' '-Dstdout.encoding=UTF-8' '-Dstderr.encoding=UTF-8' -cp 'build/classes;build/test-classes;lib/*' com.ebike.UnitTests
    if ($LASTEXITCODE -ne 0) { throw 'Unit tests failed.' }
}
Write-Output 'Build OK: velo-app.jar'
