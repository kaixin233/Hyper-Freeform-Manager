# Push to GitHub using the credential already stored in Windows Credential Manager
# (target: git:https://github.com). The secret never leaves this process and is
# never written to disk or to the console.

$ErrorActionPreference = 'Stop'
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

$src = @"
using System;
using System.Runtime.InteropServices;
[StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
public struct CREDENTIAL {
    public uint Flags; public uint Type; public IntPtr TargetName; public IntPtr Comment;
    public long LastWritten; public uint CredentialBlobSize; public IntPtr CredentialBlob;
    public uint Persist; public uint AttributeCount; public IntPtr Attributes;
    public IntPtr TargetAlias; public IntPtr UserName;
}
public class Cred {
    [DllImport("advapi32.dll", EntryPoint = "CredReadW", CharSet = CharSet.Unicode, SetLastError = true)]
    public static extern bool CredRead(string target, uint type, int reserved, out IntPtr credentialPtr);
    [DllImport("advapi32.dll", SetLastError = true)]
    public static extern void CredFree(IntPtr cred);
}
"@
Add-Type -TypeDefinition $src

$ptr = [IntPtr]::Zero
$target = 'git:https://github.com'
if (-not [Cred]::CredRead($target, 1, 0, [ref]$ptr)) {
    Write-Host "ERROR: no stored credential for $target"
    exit 1
}
$cred = [Runtime.InteropServices.Marshal]::PtrToStructure($ptr, [type][CREDENTIAL])
$size = [int]$cred.CredentialBlobSize
if ($size -le 0) {
    [Cred]::CredFree($ptr)
    Write-Host "ERROR: stored credential has an empty secret"
    exit 1
}
$token = [Runtime.InteropServices.Marshal]::PtrToStringUni($cred.CredentialBlob, [int]($size / 2))
[Cred]::CredFree($ptr)

$kind = if ($token.StartsWith('github_pat_')) { 'fine-grained PAT' }
        elseif ($token.StartsWith('ghp_')) { 'classic PAT' }
        elseif ($token.StartsWith('gho_')) { 'OAuth token (gho_)' }
        elseif ($token.StartsWith('ghu_')) { 'OAuth user token (ghu_)' }
        else { 'unknown format (may be a plain password)' }
Write-Host ("stored credential: kind=$kind length=" + $token.Length)

try {
    $headers = @{
        Authorization  = "Bearer $token"
        Accept         = 'application/vnd.github+json'
        'User-Agent'   = 'Hyper-Freeform-Manager-push'
    }
    $me = Invoke-RestMethod -Method GET -Uri 'https://api.github.com/user' -Headers $headers -TimeoutSec 30
    Write-Host ("authenticated as: " + $me.login)
} catch {
    Write-Host ("ERROR: stored credential is not accepted by the GitHub API: " + $_.Exception.Message)
    exit 2
}

$env:GITHUB_TOKEN = $token
try {
    & powershell -ExecutionPolicy Bypass -File (Join-Path (Split-Path -Parent $PSScriptRoot) 'tools/push-to-github.ps1')
    $code = $LASTEXITCODE
} finally {
    Remove-Item Env:GITHUB_TOKEN -ErrorAction SilentlyContinue
    $token = $null
}
exit $code
