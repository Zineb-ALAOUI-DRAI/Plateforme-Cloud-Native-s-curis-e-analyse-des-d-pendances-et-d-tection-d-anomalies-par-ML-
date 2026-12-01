# =====================================================================
#  VulnShop - test rapide de tous les endpoints (smoke test)
#  Lance l'appli (mvn spring-boot:run) PUIS ce script dans PowerShell :
#      powershell -ExecutionPolicy Bypass -File .\test-endpoints.ps1
#  Si tu utilises vulnshop.local, change $base ci-dessous.
#  Lecture : 200/302 = OK, 500 = CASSE (a corriger), 404 = route absente.
# =====================================================================
param([string]$base = "http://localhost:8080")

$ErrorActionPreference = "SilentlyContinue"

function Hit($method, $path, $body, $contentType) {
    $url = "$base$path"
    try {
        $p = @{ Uri = $url; Method = $method; WebSession = $sess; MaximumRedirection = 0; UseBasicParsing = $true }
        if ($body)        { $p.Body = $body }
        if ($contentType) { $p.ContentType = $contentType }
        $r = Invoke-WebRequest @p
        return [pscustomobject]@{ Code = [int]$r.StatusCode; Where = "$method $path" }
    } catch {
        $resp = $_.Exception.Response
        if ($resp) { return [pscustomobject]@{ Code = [int]$resp.StatusCode.value__; Where = "$method $path" } }
        return [pscustomobject]@{ Code = 0; Where = "$method $path (injoignable)" }
    }
}

Write-Host "`n== Connexion admin ==" -ForegroundColor Cyan
Invoke-WebRequest -Uri "$base/login" -Method Post -UseBasicParsing `
    -Body @{ username = "admin"; password = "admin123" } `
    -SessionVariable sess -MaximumRedirection 0 | Out-Null

$results = @()

Write-Host "== Pages GET ==" -ForegroundColor Cyan
$getPages = @(
    "/", "/about", "/contact", "/login", "/register",
    "/category/TELEPHONES", "/product/1", "/cart", "/search?q=nova",
    "/account", "/account/orders", "/account/order/1", "/account/profile", "/account/mobile-sync",
    "/checkout", "/payment",
    "/admin", "/admin/customers", "/admin/customer/1", "/admin/messages",
    "/admin/promotions", "/admin/catalog", "/admin/communications",
    "/admin/reports", "/admin/integrations", "/admin/orders/transfer",
    "/api/orders/xml/export"
)
foreach ($p in $getPages) { $results += (Hit "GET" $p $null $null) }

Write-Host "== Endpoints POST (preuves benignes) ==" -ForegroundColor Cyan
$results += (Hit "POST" "/admin/promotions/preview" @{ discountRule = "7*7"; subtotal = "1200" } $null)
$results += (Hit "POST" "/admin/shipping/preview"   @{ feeRule = "7*7"; weight = "2" } $null)
$results += (Hit "POST" "/admin/reports/compute"    @{ metric = "7*7"; name = "Test" } $null)
$results += (Hit "POST" "/admin/email/preview"      @{ template = 'Bonjour $customer' } $null)
$results += (Hit "POST" "/admin/settings/import"    @{ config = "store_announcement: Test" } $null)
$results += (Hit "POST" "/admin/catalog/import"     @{ data = '{"products":[]}' } $null)
$results += (Hit "POST" "/admin/datasource/test"    @{ jdbcUrl = "jdbc:mysql://127.0.0.1:3307/x" } $null)
$results += (Hit "GET"  "/search/advanced?filter=7" $null $null)
$results += (Hit "POST" "/api/cart/sync" '{"product-1":2}' "application/json")
$results += (Hit "POST" "/api/orders/xml/parse" "<order><id>1</id></order>" "text/plain")
$results += (Hit "POST" "/account/card/tokenize" @{ card = "4111111111111111" } $null)
$results += (Hit "POST" "/reviews" @{ productId = "1"; author = "test"; content = "ok"; rating = "5" } $null)

Write-Host "`n================ RESULTATS ================" -ForegroundColor White
foreach ($r in $results) {
    $color = switch ($r.Code) {
        { $_ -ge 200 -and $_ -lt 400 } { "Green" }
        500 { "Red" }
        0   { "DarkGray" }
        default { "Yellow" }
    }
    Write-Host ("{0,4}  {1}" -f $r.Code, $r.Where) -ForegroundColor $color
}

$broken = $results | Where-Object { $_.Code -eq 500 -or $_.Code -eq 0 -or $_.Code -eq 404 }
Write-Host "`n== A CORRIGER ($($broken.Count)) ==" -ForegroundColor Red
$broken | ForEach-Object { Write-Host ("{0,4}  {1}" -f $_.Code, $_.Where) -ForegroundColor Red }
Write-Host ""
