#requires -Version 7.0
# Run from a clean, pushed main with Git and authenticated GitHub CLI: ./release.ps1 -Instance GateCraft [-NotesFile CHANGELOG.md]
param(
    [string]$MinecraftHome = "$env:USERPROFILE\curseforge\minecraft",
    [string]$Instance = 'GateCraft',
    [string]$Ecj = '',
    [string]$NotesFile,
    [string]$ForgeHome = "$MinecraftHome\Install",
    [string]$NeoForgeHome = "$MinecraftHome\Install"
)
$ErrorActionPreference = 'Stop'
$repo = 'kibubek/gc-lootruns-mod'
if ($NotesFile) { $NotesFile = (Resolve-Path -LiteralPath $NotesFile).Path }
function Invoke-ReleaseGit {
    & git @args
    if ($LASTEXITCODE) { throw "Git check failed ($args)" }
}
function Assert-ReleaseHead {
    if ((Invoke-ReleaseGit branch --show-current) -cne 'main' -or
        (Invoke-ReleaseGit rev-parse HEAD) -cne $head -or
        (Invoke-ReleaseGit status --porcelain --untracked-files=all)) {
        throw 'Commit all changes and run on clean main.'
    }
    if ((Invoke-ReleaseGit remote get-url origin) -notmatch '^(https://github\.com/|git@github\.com:|ssh://git@github\.com/)kibubek/gc-lootruns-mod(\.git)?/?$') {
        throw "Expected origin to point to $repo."
    }
    $refs = @(Invoke-ReleaseGit ls-remote --refs origin refs/heads/main "refs/tags/$tag")
    if ($refs -cnotcontains "$head`trefs/heads/main") { throw 'Local HEAD must match main on GitHub.' }
    if ($refs.Count -ne 1) { throw "Tag $tag already exists. Bump the mod version first." }
}
function Assert-ReleaseJar([string]$jar, [string]$loader) {
    $descriptors = @{ fabric='fabric.mod.json'; forge='META-INF/mods.toml'; neoforge='META-INF/neoforge.mods.toml' }
    $descriptor = $descriptors[$loader]
    $zip = [IO.Compression.ZipFile]::OpenRead($jar)
    try {
        $found = @($zip.Entries.FullName | Where-Object { $_ -cin $descriptors.Values })
        if ($found.Count -ne 1 -or $found[0] -cne $descriptor) { throw "Wrong loader metadata in $jar" }
        foreach ($name in $descriptor,'lootcompass.mixins.json','cz/lootcompass/LootCompass.class','cz/lootcompass/Platform.class',
            'cz/lootcompass/ExitInstaller.class','cz/lootcompass/JarUpdate.class','cz/lootcompass/UpdateChecker.class','cz/lootcompass/ModMetadata.class',
            'assets/lootcompass/gatecraft-routes.json','assets/lootcompass/gatecraft-chaos.json',
            'assets/lootcompass/gatecraft-mining.json','assets/lootcompass/gatecraft-frost.json',
            'assets/lootcompass/icon.png','LICENSE') {
            if ($zip.GetEntry($name).Length -le 0) { throw "Missing or empty JAR entry $name" }
        }
        if ($loader -eq 'forge' -and (!$zip.GetEntry('pack.mcmeta') -or !$zip.GetEntry('META-INF/MANIFEST.MF'))) {
            throw 'Missing Forge resource pack or mixin manifest.'
        }
        if ($zip.Entries.FullName -match '(^config/|\.java$|\.bak$|lootcompass\.json$|Checks\.class$|Probe\.class$|TestMixin\.class$)') {
            throw 'Unexpected local or test files in the release JAR.'
        }
        $reader = [IO.StreamReader]::new($zip.GetEntry($descriptor).Open())
        try { $metadata = $reader.ReadToEnd() } finally { $reader.Dispose() }
        if ($loader -eq 'fabric') {
            $built = $metadata | ConvertFrom-Json
            if ($built.id -cne $meta.id -or $built.version -cne $version) { throw "JAR metadata mismatch in $jar" }
        } else {
            $lines = $metadata -split '\r?\n'
            foreach ($line in 'modId="lootcompass"', "version=`"$modVersion`"", "modId=`"$loader`"", "versionRange=`"[$minecraft]`"") {
                if ($lines -cnotcontains $line) { throw "Missing $line in $jar" }
            }
        }
    } finally { $zip.Dispose() }
}
Push-Location -LiteralPath $PSScriptRoot
try {
    $null = Get-Command gh -CommandType Application
    $head = Invoke-ReleaseGit rev-parse --verify HEAD
    $meta = Get-Content -LiteralPath resources/fabric.mod.json -Raw | ConvertFrom-Json
    $version = $meta.version
    if ($meta.id -cne 'lootcompass' -or $version -cnotmatch '^(\d+\.\d+\.\d+)\+mc(\d+(?:\.\d+)+)$') {
        throw 'Expected a stable Loot Compass version such as 1.6.4+mc26.3.'
    }
    $modVersion = $Matches[1]
    $minecraft = $Matches[2]
    $tag = "v$modVersion"
    $title = "Loot Compass $tag for Minecraft $minecraft (Fabric, NeoForge, Forge)"
    Assert-ReleaseHead
    $homes = @{ fabric="$MinecraftHome\Install"; forge=$ForgeHome; neoforge=$NeoForgeHome }
    $jars = @()
    foreach ($loader in 'fabric','neoforge','forge') {
        & ./build.ps1 -MinecraftHome $MinecraftHome -Instance $Instance -Ecj $Ecj -ModLoader $loader -LoaderHome $homes[$loader]
        if ($LASTEXITCODE) { throw "$loader build or tests failed." }
        $jar = (Resolve-Path -LiteralPath "build/lootcompass-$loader-$version.jar").Path
        Assert-ReleaseJar $jar $loader
        $jars += $jar
    }
    Assert-ReleaseHead
    $notes = @('--generate-notes')
    if ($NotesFile) { $notes = @('--notes-file', $NotesFile) }
    & gh release create $tag --target $head --repo $repo --title $title @notes @jars
    if ($LASTEXITCODE) { throw 'Release failed. Inspect GitHub Releases before retrying.' }
} finally { Pop-Location }
