param(
    [string]$MinecraftHome = "$env:USERPROFILE\curseforge\minecraft",
    [string]$Instance = 'GateCraft',
    [string]$Ecj = '',
    [ValidateSet('fabric','forge','neoforge')][string]$ModLoader = 'fabric',
    [string]$LoaderHome = '',
    [ValidateSet('github','curseforge')][string]$Distribution = 'github'
)
$ErrorActionPreference = 'Stop'
if ($Ecj) { $Ecj=(Resolve-Path -LiteralPath $Ecj).Path }
if ($LoaderHome) { $LoaderHome=(Resolve-Path -LiteralPath $LoaderHome).Path }
Set-Location -LiteralPath $PSScriptRoot
$install = "$MinecraftHome\Install"
if (!$LoaderHome) { $LoaderHome=$install }
$ModLoader=$ModLoader.ToLowerInvariant()
$profile = "$MinecraftHome\Instances\$Instance"
$version = '26.3'
$loader = switch ($ModLoader) {
    'fabric'   { 'fabric-loader-0.20.1-26.3' }
    'forge'    { '26.3-forge-66.1.13' }
    'neoforge' { 'neoforge-26.3.0.119' }
}
$mc = Get-Content "$install\versions\$version\$version.json" -Raw | ConvertFrom-Json
$loaderJson = Get-Content "$LoaderHome\versions\$loader\$loader.json" -Raw | ConvertFrom-Json
$deps = @()
$overrides = @{}
if ($ModLoader -eq 'neoforge') {
    $neoVersion=$loader.Substring('neoforge-'.Length)
    $deps += "$LoaderHome\libraries\net\neoforged\minecraft-client-patched\$neoVersion\minecraft-client-patched-$neoVersion.jar"
    $deps += "$LoaderHome\libraries\net\neoforged\neoforge\$neoVersion\neoforge-$neoVersion-universal.jar"
}
foreach($lib in $loaderJson.libraries){
    $g,$a,$v = $lib.name.Split(':')
    $overrides["$g/$a"]=$true
    $relative=$lib.downloads.artifact.path
    if (!$relative) { $relative="$($g.Replace('.','\'))\$a\$v\$a-$v.jar" }
    $deps += "$LoaderHome\libraries\$relative"
}
foreach($lib in $mc.libraries){
    $g,$a,$v = $lib.name.Split(':')
    if ($overrides["$g/$a"]) {continue}
    $path = "$install\libraries\$($lib.downloads.artifact.path)"
    if ((Test-Path -LiteralPath $path -PathType Leaf) -and ($lib.name -notmatch 'natives-(linux|macos|windows-arm64|windows-x86)')) { $deps += $path }
}
if ($ModLoader -eq 'fabric') {
    $deps += "$install\versions\$version\$version.jar"
    $fab=$loaderJson
}
foreach ($lib in $deps) {
    if (!(Test-Path -LiteralPath $lib -PathType Leaf)) { throw "Missing $ModLoader dependency $lib" }
}
$Distribution=$Distribution.ToLowerInvariant()
$buildPath='build'
$exclude=@()
if ($Distribution -eq 'curseforge') {
    $buildPath='build\curseforge'
    $exclude=@('JarUpdate.java','ExitInstaller.java','ModMetadata.java','JarUpdateChecks.java','ExitInstallChecks.java')
}
$build = New-Item -ItemType Directory -Force -Path $buildPath
$stage = New-Item -ItemType Directory -Path "$build\$([guid]::NewGuid())"
$classes = New-Item -ItemType Directory -Path "$stage\classes"
Add-Type -AssemblyName System.IO.Compression.FileSystem
$sources=@('src',"loaders\$ModLoader\src")
$cp=$deps -join ';'
if ($ModLoader -eq 'fabric') {
    $api = Get-Item -LiteralPath "$profile\mods\fabric-api-0.170.0-26.3.jar"
    [IO.Compression.ZipFile]::ExtractToDirectory($api.FullName, "$stage\api")
    $cp = ($deps + @(Get-ChildItem "$stage\api" -Recurse -Filter *.jar | ForEach-Object { $_.FullName })) -join ';'
} else {
    $sources+='loaders\fml\src'
}
$java = "$install\java\java-runtime-epsilon\bin\java.exe"
$compiler = 'javac'
$flags = @('--release','25')
if ($Ecj) {
    $compiler = $java
    $flags = @('-jar',(Resolve-Path $Ecj).Path,'-25')
}
function Build-JavaFiles($folder,$dest,$classpath,$extra) {
    $files = @(Get-ChildItem -LiteralPath $folder -Recurse -Filter *.java |
        Where-Object { $_.Name -notin $exclude } | ForEach-Object { $_.FullName })
    if (Test-Path -LiteralPath $extra) {
        $files += @(Get-ChildItem -LiteralPath $extra -Recurse -Filter *.java | ForEach-Object { $_.FullName })
    }
    & $compiler @flags -encoding UTF-8 -proc:none -classpath $classpath -d $dest @files
    if ($LASTEXITCODE) {throw "Compilation failed in $folder"}
}
Build-JavaFiles $sources $classes.FullName $cp "distributions\$Distribution\src"
Copy-Item 'resources\*' -Destination $classes.FullName -Recurse -Exclude 'fabric.mod.json'
Copy-Item -LiteralPath 'CHANGELOG.md' -Destination "$classes\assets\lootcompass\changelog.md"
if ($ModLoader -eq 'fabric') {
    Copy-Item 'resources\fabric.mod.json' -Destination $classes.FullName
} else {
    Copy-Item "loaders\$ModLoader\resources\*" -Destination $classes.FullName -Recurse
}
Build-JavaFiles 'test' "$stage\test" "$classes;$cp" "distributions\$Distribution\test"
& $java -ea -cp "$stage\test;$classes;$cp" cz.lootcompass.Checks
if ($LASTEXITCODE) { throw 'Tests failed' }
$modVersion=(Get-Content 'resources\fabric.mod.json' -Raw | ConvertFrom-Json).version
$out = "$build\lootcompass-$ModLoader-$modVersion.jar"
if (Test-Path -LiteralPath $out) {Remove-Item -LiteralPath $out}
[IO.Compression.ZipFile]::CreateFromDirectory($classes.FullName,$out)
Write-Output $out
