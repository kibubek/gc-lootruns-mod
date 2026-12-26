param(
    [string]$MinecraftHome = "$env:USERPROFILE\curseforge\minecraft",
    [string]$Instance = 'GateCraft',
    [string]$Ecj = ''
)
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
$install = "$MinecraftHome\Install"
$profile = "$MinecraftHome\Instances\$Instance"
$version = '26.3'
$loader = 'fabric-loader-0.20.1-26.3'
$mc = Get-Content "$install\versions\$version\$version.json" -Raw | ConvertFrom-Json
$fab = Get-Content "$install\versions\$loader\$loader.json" -Raw | ConvertFrom-Json
$deps = @()
foreach($lib in $fab.libraries){
    $g,$a,$v = $lib.name.Split(':')
    $deps += "$install\libraries\$($g.Replace('.','\'))\$a\$v\$a-$v.jar"
}
foreach($lib in $mc.libraries){
    $path = "$install\libraries\$($lib.downloads.artifact.path)"
    if ((Test-Path -LiteralPath $path -PathType Leaf) -and ($lib.name -notmatch 'natives-(linux|macos|windows-arm64|windows-x86)')) { $deps += $path }
}
$deps += "$install\versions\$version\$version.jar"
$build = New-Item -ItemType Directory -Force -Path 'build'
$stage = New-Item -ItemType Directory -Path "$build\$([guid]::NewGuid())"
$classes = New-Item -ItemType Directory -Path "$stage\classes"
$api = Get-Item -LiteralPath "$profile\mods\fabric-api-0.170.0-26.3.jar"
Add-Type -AssemblyName System.IO.Compression.FileSystem
[IO.Compression.ZipFile]::ExtractToDirectory($api.FullName, "$stage\api")
$cp = ($deps + @(Get-ChildItem "$stage\api" -Recurse -Filter *.jar | ForEach-Object { $_.FullName })) -join ';'
$java = "$install\java\java-runtime-epsilon\bin\java.exe"
$compiler = 'javac'
$flags = @('--release','25')
if ($Ecj) {
    $compiler = $java
    $flags = @('-jar',(Resolve-Path $Ecj).Path,'-25')
}
function Build-JavaFiles($folder,$dest,$classpath) {
    $files = @(Get-ChildItem -LiteralPath $folder -Recurse -Filter *.java | ForEach-Object { $_.FullName })
    & $compiler @flags -encoding UTF-8 -proc:none -classpath $classpath -d $dest @files
    if ($LASTEXITCODE) {throw "Compilation failed in $folder"}
}
Build-JavaFiles 'src' $classes.FullName $cp
Copy-Item 'resources\*' -Destination $classes.FullName -Recurse
Build-JavaFiles 'test' "$stage\test" "$classes;$cp"
& $java -ea -cp "$stage\test;$classes;$cp" cz.lootcompass.Checks
if ($LASTEXITCODE) { throw 'Tests failed' }
$modVersion=(Get-Content 'resources\fabric.mod.json' -Raw | ConvertFrom-Json).version
$out = "$build\lootcompass-$modVersion.jar"
if (Test-Path -LiteralPath $out) {Remove-Item -LiteralPath $out}
[IO.Compression.ZipFile]::CreateFromDirectory($classes.FullName,$out)
Write-Output $out
