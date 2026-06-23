param(
  [string]$BaseUrl = "http://localhost:8080/api"
)

$ErrorActionPreference = "Stop"
$failed = New-Object System.Collections.Generic.List[string]

function Invoke-SmokeRequest {
  param(
    [string]$Method,
    [string]$Path,
    [object]$Body = $null
  )

  $url = "$BaseUrl$Path"
  try {
    $options = @{
      Uri = $url
      Method = $Method
      UseBasicParsing = $true
      TimeoutSec = 20
    }
    if ($null -ne $Body) {
      $options.ContentType = "application/json"
      $options.Body = ($Body | ConvertTo-Json -Depth 8)
    }
    $response = Invoke-WebRequest @options
    $length = if ($null -eq $response.Content) { 0 } else { $response.Content.Length }
    Write-Host ("{0,-4} {1,-38} status={2} success=True bytes={3}" -f $Method, $Path, $response.StatusCode, $length)
  } catch {
    $message = $_.Exception.Message
    if ($_.Exception.Response -and $_.Exception.Response.StatusCode) {
      $message = "HTTP " + [int]$_.Exception.Response.StatusCode + " " + $_.Exception.Response.StatusCode
    }
    Write-Host ("{0,-4} {1,-38} status=FAIL success=False error={2}" -f $Method, $Path, $message) -ForegroundColor Red
    $failed.Add("$Method $Path - $message")
  }
}

Write-Host "API smoke base: $BaseUrl"

Invoke-SmokeRequest -Method "POST" -Path "/auth/login" -Body @{ username = "admin"; password = "123456" }

$getPaths = @(
  "/dashboard",
  "/customers",
  "/buildings",
  "/enterprises",
  "/devices",
  "/measure-points",
  "/analysis/monthly",
  "/analysis/hourly",
  "/analysis/summary",
  "/analysis/trend",
  "/analysis/top",
  "/analysis/night-weekend",
  "/rules",
  "/check-tasks",
  "/alerts",
  "/reports",
  "/project-suggestions",
  "/import-records",
  "/data-quality/checks",
  "/data-quality/issues",
  "/profiles/buildings",
  "/profiles/enterprises",
  "/carbon-factors",
  "/users",
  "/roles",
  "/dictionaries"
)

foreach ($path in $getPaths) {
  Invoke-SmokeRequest -Method "GET" -Path $path
}

if ($failed.Count -gt 0) {
  Write-Host ""
  Write-Host "Failed API smoke tests:" -ForegroundColor Red
  foreach ($item in $failed) {
    Write-Host " - $item" -ForegroundColor Red
  }
  exit 1
}

Write-Host ""
Write-Host "All API smoke tests passed."
