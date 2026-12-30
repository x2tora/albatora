param(
    [string[]]$Repos = @(
        'E:\Projects\project_8',
        'E:\Projects\project_9',
        'E:\Projects\project_11'
    )
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$sha256 = [System.Security.Cryptography.SHA256]::Create()
$utf8NoBom = New-Object System.Text.UTF8Encoding($false)

function Get-LfSha256 {
    param([string]$FilePath)
    $raw = [System.IO.File]::ReadAllText($FilePath, $utf8NoBom)
    $hasCr = $raw.Contains("`r")
    $normalized = $raw.Replace("`r`n", "`n").Replace("`r", "`n")
    $bytes = $utf8NoBom.GetBytes($normalized)
    $hash = ([System.BitConverter]::ToString($sha256.ComputeHash($bytes))).Replace('-', '').ToLowerInvariant()
    return [pscustomobject]@{
        Hash = $hash
        HasCr = $hasCr
    }
}

$entries = @{}
foreach ($repo in $Repos) {
    if (-not (Test-Path -LiteralPath $repo)) {
        Write-Error "Repository path not found: $repo"
        exit 1
    }
    $rootFull = (Resolve-Path -LiteralPath $repo).Path.TrimEnd('\', '/')
    $irisDirs = Get-ChildItem -LiteralPath $rootFull -Directory -Filter 'iris-*'
    foreach ($dir in $irisDirs) {
        $ktFiles = Get-ChildItem -LiteralPath $dir.FullName -Recurse -File -Filter '*.kt'
        foreach ($file in $ktFiles) {
            $rel = $file.FullName.Substring($rootFull.Length + 1).Replace('\', '/')
            if (-not $entries.ContainsKey($rel)) {
                $entries[$rel] = @{}
            }
            $entries[$rel][$repo] = Get-LfSha256 -FilePath $file.FullName
        }
    }
}

$mismatches = New-Object System.Collections.Generic.List[string]
$crlfFiles = New-Object System.Collections.Generic.List[string]
$sortedKeys = $entries.Keys | Sort-Object

foreach ($rel in $sortedKeys) {
    $hashes = @{}
    $details = New-Object System.Collections.Generic.List[string]
    foreach ($repo in $Repos) {
        $tag = Split-Path -Leaf $repo
        if (-not $entries[$rel].ContainsKey($repo)) {
            $hashes['MISSING'] = $true
            $details.Add("${tag}=MISSING")
        } else {
            $info = $entries[$rel][$repo]
            $hashes[$info.Hash] = $true
            $details.Add("${tag}=$($info.Hash.Substring(0, 12))")
            if ($info.HasCr) {
                $crlfFiles.Add("${tag}/${rel}")
            }
        }
    }
    if ($hashes.Count -ne 1 -or $hashes.ContainsKey('MISSING')) {
        $mismatches.Add("MISMATCH  $rel  [$($details -join ', ')]")
    }
}

$total = $sortedKeys.Count
$matched = $total - $mismatches.Count
Write-Output "Checked $total unique iris-* .kt files across $($Repos.Count) repos: $matched matched, $($mismatches.Count) mismatched, $($crlfFiles.Count) with CR/CRLF."

if ($crlfFiles.Count -gt 0) {
    Write-Output "Files containing CR/CRLF:"
    foreach ($f in $crlfFiles) {
        Write-Output "  CRLF  $f"
    }
}

if ($mismatches.Count -gt 0) {
    foreach ($m in $mismatches) {
        Write-Output $m
    }
    exit 1
}

Write-Output "OK: 100% LF-normalized SHA-256 match across all repos."
exit 0
