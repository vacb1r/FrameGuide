#requires -Version 7.2
param([Parameter(Mandatory)][string]$Jar)
$ErrorActionPreference = 'Stop'
$file = Get-Item -LiteralPath $Jar
if ($file.Name -notmatch '^FrameGuide-Fabric-\d+\.\d+\.\d+\.jar$') {throw 'Expected a versioned FrameGuide-Fabric JAR'}
$keyFile = Join-Path $env:LOCALAPPDATA 'FrameGuide\release-26.2.dpapi'
$protected = [IO.File]::ReadAllBytes($keyFile)
$signer = [Security.Cryptography.ECDsa]::Create()
try {
    $secret = [Security.Cryptography.ProtectedData]::Unprotect($protected, $null, [Security.Cryptography.DataProtectionScope]::CurrentUser)
    $used = 0
    $signer.ImportPkcs8PrivateKey($secret, [ref]$used)
    $key = [Convert]::ToBase64String($signer.ExportSubjectPublicKeyInfo())
    $source = Join-Path $PSScriptRoot '../Mod/src/main/java/dev/frameguide/client/UpdateInstaller.java'
    if (!(Select-String -LiteralPath $source -SimpleMatch $key -Quiet)) {throw 'Signing key does not match the client'}
    $signature = $signer.SignData([IO.File]::ReadAllBytes($file.FullName), [Security.Cryptography.HashAlgorithmName]::SHA256, [Security.Cryptography.DSASignatureFormat]::IeeeP1363FixedFieldConcatenation)
    [IO.File]::WriteAllBytes($file.FullName + '.sig', $signature)
} finally {
    if ($secret) {[Array]::Clear($secret,0,$secret.Length)}
    $signer.Dispose()
}
