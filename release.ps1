#requires -Version 7.0
# Run from a clean, pushed main with Git and authenticated GitHub CLI: ./release.ps1 -Instance GateCraft [-NotesFile CHANGELOG.md]
param(
    [string]$MinecraftHome = "$env:USERPROFILE\curseforge\minecraft",
    [string]$Instance = 'GateCraft',
    [string]$Ecj = '',
    [string]$NotesFile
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
Push-Location -LiteralPath $PSScriptRoot
try {
    $null = Get-Command gh -CommandType Application
    $head = Invoke-ReleaseGit rev-parse --verify HEAD
    $meta = Get-Content -LiteralPath resources/fabric.mod.json -Raw | ConvertFrom-Json
    $version = $meta.version
    if ($meta.id -cne 'lootcompass' -or $version -cnotmatch '^(\d+\.\d+\.\d+)\+mc(\d+(?:\.\d+)+)$') {
        throw 'Expected a stable Loot Compass version such as 1.6.1+mc26.3.'
    }
    $tag = "v$($Matches[1])"
    $title = "Loot Compass $tag for Minecraft $($Matches[2]) (Fabric)"
    Assert-ReleaseHead
    & ./build.ps1 -MinecraftHome $MinecraftHome -Instance $Instance -Ecj $Ecj
    if ($LASTEXITCODE) { throw 'Build or tests failed.' }
    $jar = (Resolve-Path -LiteralPath "build/lootcompass-$version.jar").Path
    $zip = [IO.Compression.ZipFile]::OpenRead($jar)
    try {
        foreach ($name in 'fabric.mod.json','lootcompass.mixins.json','cz/lootcompass/LootCompass.class',
            'cz/lootcompass/ExitInstaller.class','cz/lootcompass/JarUpdate.class','cz/lootcompass/UpdateChecker.class',
            'assets/lootcompass/gatecraft-routes.json','assets/lootcompass/gatecraft-chaos.json','assets/lootcompass/icon.png','LICENSE') {
            if ($zip.GetEntry($name).Length -le 0) { throw "Missing or empty JAR entry $name" }
        }
        if ($zip.Entries.FullName -match '(^config/|\.java$|\.bak$|lootcompass\.json$|Checks\.class$|Probe\.class$)') {
            throw 'Unexpected local or test files in the release JAR.'
        }
        $reader = [IO.StreamReader]::new($zip.GetEntry('fabric.mod.json').Open())
        try { $built = $reader.ReadToEnd() | ConvertFrom-Json } finally { $reader.Dispose() }
        if ($built.id -cne $meta.id -or $built.version -cne $version) { throw 'JAR metadata mismatch.' }
    } finally { $zip.Dispose() }
    Assert-ReleaseHead
    $notes = @('--generate-notes')
    if ($NotesFile) { $notes = @('--notes-file', $NotesFile) }
    & gh release create $tag --target $head --repo $repo --title $title @notes $jar
    if ($LASTEXITCODE) { throw 'Release failed. Inspect GitHub Releases before retrying.' }
} finally { Pop-Location }
