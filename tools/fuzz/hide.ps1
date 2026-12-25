# Keeps the test client's windows off screen; stops that client if it ever becomes the foreground window.
# Only processes whose command line carries this run's token are touched.
param($token)
Add-Type @"
using System; using System.Runtime.InteropServices;
public class W { public delegate bool P(IntPtr h, IntPtr l);
[DllImport("user32.dll")] public static extern bool EnumWindows(P p, IntPtr l);
[DllImport("user32.dll")] public static extern uint GetWindowThreadProcessId(IntPtr h, out uint pid);
[DllImport("user32.dll")] public static extern IntPtr GetForegroundWindow();
[DllImport("user32.dll")] public static extern bool IsWindowVisible(IntPtr h);
[DllImport("user32.dll")] public static extern bool SetWindowPos(IntPtr h, IntPtr a, int x, int y, int cx, int cy, uint f); }
"@
$known = @{}
function Test-Ours($procId) {
  if (-not $known.ContainsKey($procId)) {
    $c = (Get-CimInstance Win32_Process -Filter "ProcessId=$procId").CommandLine
    $known[$procId] = [bool]($c -and $c.Contains($token))
  }
  $known[$procId]
}
while ($true) {
  [W]::EnumWindows({ param($h,$l)
    $procId = 0; [W]::GetWindowThreadProcessId($h, [ref]$procId) | Out-Null
    if ([W]::IsWindowVisible($h) -and (Test-Ours $procId)) {
      [W]::SetWindowPos($h, [IntPtr]1, -3000, 0, 0, 0, 0x0011) | Out-Null  # NOSIZE | NOACTIVATE, bottom
    }
    $true }, [IntPtr]::Zero) | Out-Null
  $front = 0; [W]::GetWindowThreadProcessId([W]::GetForegroundWindow(), [ref]$front) | Out-Null
  if ($front -and (Test-Ours $front)) { Stop-Process -Id $front -Force; "FOREGROUND"; break }
  Start-Sleep -Milliseconds 50
}
