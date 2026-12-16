# Create the GitHub repo and upload the sources via the GitHub REST API (no local git needed).
# The token is read from the GITHUB_TOKEN environment variable, never hard-coded.
# Usage: powershell -ExecutionPolicy Bypass -File tools/push-to-github.ps1
# ASCII only on purpose: Windows PowerShell 5.1 mis-parses UTF-8 scripts without BOM.

param(
    [string]$RepoName = 'Hyper-Freeform-Manager',
    [string]$Description = 'LSPosed module for HyperOS 4 / Android 17: keeps docked freeform windows running in the foreground.',
    [bool]$Private = $false,
    [switch]$DryRun
)

$ErrorActionPreference = 'Stop'
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

$root = Split-Path -Parent $PSScriptRoot
$resultFile = Join-Path $root '.github-push-result.txt'
$api = 'https://api.github.com'
$sep = [IO.Path]::DirectorySeparatorChar

# Paths excluded from the upload (kept in sync with .gitignore)
$deny = @(
    '^hf-diag-',
    '(^|/)build/',
    '(^|/)\.gradle/',
    '\.apk$',
    '\.class$',
    '(^|/)out\d*/',
    '(^|/)dex\d*/',
    '^source/keystore/',
    '^source/keystore\.properties$',
    '^source/local\.properties$',
    '(^|/)\.idea/',
    '(^|/)\.vscode/',
    '\.DS_Store$',
    '^\.github-push-result\.txt$'
)

function Get-RelPath {
    param([string]$Full)
    return $Full.Substring($root.Length + 1).Replace($sep, [char]47)
}

function Get-UploadFiles {
    $files = Get-ChildItem -Path $root -Recurse -File -Force | Where-Object {
        $rel = Get-RelPath $_.FullName
        $skip = $false
        foreach ($pattern in $deny) {
            if ($rel -match $pattern) { $skip = $true; break }
        }
        -not $skip
    }
    return $files | Sort-Object FullName
}

function Invoke-Gh {
    param([string]$Method, [string]$Url, $Body)
    $params = @{ Method = $Method; Uri = $Url; Headers = $headers }
    if ($null -ne $Body) {
        $params.ContentType = 'application/json; charset=utf-8'
        $params.Body = ($Body | ConvertTo-Json -Depth 8 -Compress)
    }
    Invoke-RestMethod @params
}

if ($DryRun) {
    $files = Get-UploadFiles
    Write-Host ("would upload {0} files" -f $files.Count)
    $files | ForEach-Object {
        Write-Host ("  {0}  ({1} bytes)" -f (Get-RelPath $_.FullName), $_.Length)
    }
    exit 0
}

$token = $env:GITHUB_TOKEN
if ([string]::IsNullOrWhiteSpace($token)) {
    'ERROR: environment variable GITHUB_TOKEN is not set.' | Set-Content -Path $resultFile -Encoding utf8
    Write-Host 'ERROR: environment variable GITHUB_TOKEN is not set.'
    exit 1
}

$headers = @{
    Authorization           = "Bearer $token"
    Accept                  = 'application/vnd.github+json'
    'X-GitHub-Api-Version'  = '2022-11-28'
    'User-Agent'            = 'Hyper-Freeform-Manager-push'
}

try {
    $me = Invoke-Gh 'GET' "$api/user"
    $owner = $me.login
    Write-Host "authenticated as $owner"

    $repoFull = "$owner/$RepoName"
    $existing = $null
    try {
        $existing = Invoke-Gh 'GET' "$api/repos/$repoFull"
    } catch {
        $existing = $null
    }

    if ($null -eq $existing) {
        Invoke-Gh 'POST' "$api/user/repos" @{
            name        = $RepoName
            description = $Description
            private     = $Private
            auto_init   = $false
            has_issues  = $true
        } | Out-Null
        Write-Host "created repository $repoFull"
        Start-Sleep -Seconds 3
    } else {
        Write-Host "repository $repoFull already exists, updating"
    }

    # An empty repository rejects blob creation (409 "Git Repository is empty"),
    # so seed one commit through the Contents API first.
    $hasCommit = $false
    try {
        $branches = Invoke-Gh 'GET' "$api/repos/$repoFull/branches"
        if ($branches -and @($branches).Count -gt 0) { $hasCommit = $true }
    } catch {
        $hasCommit = $false
    }
    if (-not $hasCommit) {
        $seedPath = Join-Path $root 'README.md'
        $seedBytes = [IO.File]::ReadAllBytes($seedPath)
        Invoke-Gh 'PUT' "$api/repos/$repoFull/contents/README.md" @{
            message = 'Initialize repository'
            content = [Convert]::ToBase64String($seedBytes)
            branch  = 'main'
        } | Out-Null
        Write-Host 'seeded initial commit (repository was empty)'
        Start-Sleep -Seconds 2
    }

    $files = Get-UploadFiles
    Write-Host ("uploading {0} files" -f $files.Count)

    $tree = @()
    foreach ($file in $files) {
        $rel = Get-RelPath $file.FullName
        $bytes = [IO.File]::ReadAllBytes($file.FullName)
        $blob = $null
        for ($attempt = 1; $attempt -le 6; $attempt++) {
            try {
                $blob = Invoke-Gh 'POST' "$api/repos/$repoFull/git/blobs" @{
                    content  = [Convert]::ToBase64String($bytes)
                    encoding = 'base64'
                }
                break
            } catch {
                if ($attempt -eq 6) { throw }
                Write-Host ("    retry {0}/5 for {1}: {2}" -f $attempt, $rel, $_.Exception.Message)
                Start-Sleep -Seconds 2
            }
        }
        $tree += @{
            path = $rel
            mode = '100644'
            type = 'blob'
            sha  = $blob.sha
        }
        Write-Host "  + $rel"
    }

    $treeObj = Invoke-Gh 'POST' "$api/repos/$repoFull/git/trees" @{ tree = $tree }

    $parents = @()
    $refSha = $null
    try {
        $ref = Invoke-Gh 'GET' "$api/repos/$repoFull/git/ref/heads/main"
        $refSha = $ref.object.sha
        $parents = @($refSha)
    } catch {
        $refSha = $null
    }

    $commit = Invoke-Gh 'POST' "$api/repos/$repoFull/git/commits" @{
        message = "Hyper Freeform Manager: keep docked freeform windows in the foreground"
        tree    = $treeObj.sha
        parents = $parents
    }

    if ($null -eq $refSha) {
        Invoke-Gh 'POST' "$api/repos/$repoFull/git/refs" @{
            ref = 'refs/heads/main'
            sha = $commit.sha
        } | Out-Null
    } else {
        Invoke-Gh 'PATCH' "$api/repos/$repoFull/git/refs/heads/main" @{
            sha   = $commit.sha
            force = $true
        } | Out-Null
    }

    $summary = @(
        'OK'
        "owner=$owner"
        "repo=$repoFull"
        "url=https://github.com/$repoFull"
        "commit=$($commit.sha)"
        "files=$($files.Count)"
        "visibility=$(if ($Private) { 'private' } else { 'public' })"
    ) -join [Environment]::NewLine
    $summary | Set-Content -Path $resultFile -Encoding utf8
    Write-Host $summary
} catch {
    $msg = "ERROR: $($_.Exception.Message)"
    try {
        if ($_.ErrorDetails.Message) { $msg += [Environment]::NewLine + $_.ErrorDetails.Message }
    } catch { }
    Write-Host $msg
    try { $msg | Set-Content -Path $resultFile -Encoding utf8 } catch { }
    exit 1
}
