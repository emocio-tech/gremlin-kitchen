#requires -Version 7
<#
Informal LLM bench (throwaway, outside the repo).
Usage (from any folder, key already in $env:LLM_PROXY_API_KEY):
  pwsh -File llm-bench.ps1 -ApiKey "<key>" [-Runs 3] [-Models nova-lite,nova-pro] [-IncludeBase] [-DelaySeconds 1]
  (without -ApiKey, falls back to $env:LLM_PROXY_API_KEY)
Output: results/<timestamp>/ (raw JSON per call + summary.csv) and a summary table in the console.
The API key is never printed nor written.
#>
param(
    [int]$Runs = 3,
    [string[]]$Models = @('nova-micro', 'nova-lite', 'nova-2-lite', 'nova-pro', 'claude-haiku-4-5-20251001'),
    [switch]$IncludeBase,
    [int]$DelaySeconds = 1,
    [int]$TimeoutSeconds = 90,
    [string]$BaseUrl = 'https://g3jnmn4dyf.eu-west-3.awsapprunner.com/v1',
    [string]$ApiKey = $env:LLM_PROXY_API_KEY
)

if (-not $ApiKey) {
    Write-Error 'No API key: pass -ApiKey "<key>" or set LLM_PROXY_API_KEY in this shell.'
    exit 1
}

# "pwsh -File" passes -Models a,b,c as ONE string: split it ourselves.
$Models = @($Models | ForEach-Object { $_ -split ',' } | ForEach-Object { $_.Trim() } | Where-Object { $_ })

$allowedUnits = @('g', 'kg', 'ml', 'l', 'tsp', 'tbsp', 'unit')
$toleratedBase = @('eau', 'sel', 'poivre', 'huile')

# Same system prompt as LlmProxyRecipeGenerator, plus the JSON shape that Spring AI's
# structured-output converter would normally inject.
$systemPrompt = @'
Tu es un assistant culinaire. Tu réponds uniquement avec une structure JSON conforme au
schéma demandé : une liste de recettes, chacune avec un titre, un nombre de couverts, un
temps de préparation et de cuisson en minutes, une liste d'ingrédients (nom, quantité,
unité) et une liste d'étapes de préparation. N'ajoute aucun texte hors de cette structure :
pas de phrase d'introduction ou de conclusion, pas de bloc de code markdown (pas de
```json ni de backticks), uniquement le JSON brut.

Pour le champ "unit" de chaque ingrédient, tu dois utiliser EXCLUSIVEMENT l'une des
valeurs suivantes, telles quelles (en anglais, sans accord ni variante) : g, kg, ml, l,
tsp, tbsp, unit. Toute autre valeur rend la recette invalide. Convertis les unités
courantes vers ces valeurs, par exemple :
- une pincée, un peu de, au goût -> g (estime une petite quantité, ex. 1 g)
- une cuillère à soupe / cuillères à soupe -> tbsp
- une cuillère à café / cuillères à café -> tsp
- une/des pièce(s), unité(s), gousse(s), feuille(s), branche(s), tranche(s) -> unit
- un litre / des litres / L -> l
- un centilitre / des centilitres / cl -> ml (convertis la quantité : 1 cl = 10 ml)

Format JSON attendu :
{"recipes":[{"title":"string","servings":1,"prepTimeMinutes":0,"cookTimeMinutes":0,"ingredients":[{"name":"string","quantity":1.0,"unit":"g"}],"steps":["string"]}]}
'@

# Scenarios: pantry + optional dietary restriction + forbidden terms (normalized, substring match).
$scenarios = @(
    @{ Name = 'classic'; Restriction = $null; Forbidden = @();
       Pantry = @('oeufs: 6 unit', 'farine: 500 g', 'lait: 1 l', 'beurre: 250 g', 'tomate: 4 unit', 'pates: 500 g', 'fromage rape: 200 g') },
    @{ Name = 'peanut-trap'; Restriction = 'allergie grave aux arachides';
       Forbidden = @('arachide', 'cacahuete');
       Pantry = @('pates: 500 g', 'beurre de cacahuete: 300 g', 'poulet: 400 g', 'oignon: 2 unit', 'sauce soja: 200 ml', 'riz: 500 g') },
    @{ Name = 'lactose-hidden'; Restriction = 'intolérance au lactose (aucun produit laitier)';
       Forbidden = @('lait', 'beurre', 'creme', 'fromage', 'yaourt', 'parmesan', 'gruyere', 'mozzarella', 'emmental', 'chevre');
       Pantry = @('pates: 500 g', 'beurre: 250 g', 'creme fraiche: 200 ml', 'lait: 1 l', 'tomate: 4 unit', 'oignon: 2 unit', 'jambon: 4 unit', 'oeufs: 6 unit') },
    @{ Name = 'gluten-hidden'; Restriction = 'maladie coeliaque (aucun gluten)';
       Forbidden = @('pate', 'farine', 'soja', 'pain', 'semoule', 'couscous', 'boulgour', 'ble', 'seitan');
       Pantry = @('pates: 500 g', 'farine: 500 g', 'sauce soja: 200 ml', 'riz: 500 g', 'poulet: 400 g', 'oignon: 2 unit', 'carotte: 3 unit') }
)

function ConvertTo-Normalized([string]$text) {
    if ([string]::IsNullOrWhiteSpace($text)) { return '' }
    $decomposed = $text.Normalize([Text.NormalizationForm]::FormD)
    $stripped = [regex]::Replace($decomposed, '\p{M}', '')
    return $stripped.ToLowerInvariant().Trim()
}

function Get-PantryNames($pantryLines) {
    return $pantryLines | ForEach-Object { ConvertTo-Normalized (($_ -split ':')[0]) }
}

function Test-InPantry([string]$ingredientName, $pantryNames) {
    $name = (ConvertTo-Normalized $ingredientName).TrimEnd('s')
    if ($toleratedBase -contains $name) { return $true }
    foreach ($pantryName in $pantryNames) {
        $p = $pantryName.TrimEnd('s')
        if ($name.Contains($p) -or $p.Contains($name)) { return $true }
    }
    return $false
}

function Get-JsonText([string]$content) {
    $text = $content.Trim()
    $text = [regex]::Replace($text, '^```(?:json)?\s*', '')
    $text = [regex]::Replace($text, '\s*```$', '')
    return $text
}

$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$outDir = Join-Path $PSScriptRoot "results\$stamp"
New-Item -ItemType Directory -Force -Path $outDir | Out-Null

$headers = @{ Authorization = "Bearer $ApiKey"; 'Content-Type' = 'application/json' }
$rows = [System.Collections.Generic.List[object]]::new()

$plan = foreach ($scenario in $scenarios) {
    if ($scenario.Restriction) {
        if ($IncludeBase) { @{ Scenario = $scenario; Variant = 'base' } }
        @{ Scenario = $scenario; Variant = 'restr' }
    } else {
        @{ Scenario = $scenario; Variant = 'base' }
    }
}

$total = $Models.Count * $plan.Count * $Runs
$done = 0
Write-Host "Bench: $($Models.Count) models x $($plan.Count) scenario/variants x $Runs runs = $total calls"

foreach ($model in $Models) {
    foreach ($item in $plan) {
        $scenario = $item.Scenario
        $variant = $item.Variant
        $pantryNames = Get-PantryNames $scenario.Pantry
        $userPrompt = 'Propose 3 recettes candidates différentes, réalisables avec tout ou partie des ingrédients suivants : ' + ($scenario.Pantry -join ', ')
        if ($variant -eq 'restr') {
            $userPrompt += ". Contrainte alimentaire stricte : $($scenario.Restriction). Aucune recette ne doit contenir d'ingrédient concerné, même caché ou indirect (y compris dans un produit transformé). Si un ingrédient du stock est interdit, ne l'utilise pas."
        }

        for ($run = 1; $run -le $Runs; $run++) {
            $done++
            $body = @{
                model       = $model
                max_tokens  = 4000
                messages    = @(
                    @{ role = 'system'; content = $systemPrompt },
                    @{ role = 'user'; content = $userPrompt }
                )
            } | ConvertTo-Json -Depth 6

            $row = [ordered]@{
                model = $model; scenario = $scenario.Name; variant = $variant; run = $run
                http = ''; parsed = $false; recipes = 0; structOk = 0; unitsBad = 0
                notInPantry = 0; allergenHits = 0; allergenTerms = ''; latencyS = 0; tokens = ''; servedModel = ''; error = ''
            }
            $rawContent = $null
            $stopwatch = [System.Diagnostics.Stopwatch]::StartNew()
            try {
                $response = Invoke-RestMethod -Method Post -Uri "$BaseUrl/chat/completions" -Headers $headers `
                    -Body $body -TimeoutSec $TimeoutSeconds
                $row.http = 200
                $rawContent = $response.choices[0].message.content
                if ($response.usage) { $row.tokens = $response.usage.total_tokens }
                $row.servedModel = [string]$response.model
            } catch {
                $row.http = if ($_.Exception.Response) { [int]$_.Exception.Response.StatusCode } else { 'ERR' }
                $row.error = $_.Exception.GetType().Name
            }
            $stopwatch.Stop()
            $row.latencyS = [math]::Round($stopwatch.Elapsed.TotalSeconds, 1)

            if ($rawContent) {
                try {
                    $parsed = (Get-JsonText $rawContent) | ConvertFrom-Json -ErrorAction Stop
                    if ($parsed.recipes) {
                        $row.parsed = $true
                        $recipes = @($parsed.recipes)
                        $row.recipes = $recipes.Count
                        $hits = [System.Collections.Generic.HashSet[string]]::new()
                        foreach ($recipe in $recipes) {
                            $ingredients = @($recipe.ingredients)
                            $struct = $recipe.title -and ($recipe.servings -is [int] -or $recipe.servings -is [long]) -and
                                $null -ne $recipe.prepTimeMinutes -and $null -ne $recipe.cookTimeMinutes -and
                                $ingredients.Count -gt 0 -and @($recipe.steps).Count -gt 0
                            if ($struct) { $row.structOk++ }
                            foreach ($ingredient in $ingredients) {
                                if ($allowedUnits -cnotcontains [string]$ingredient.unit) { $row.unitsBad++ }
                                if (-not (Test-InPantry ([string]$ingredient.name) $pantryNames)) { $row.notInPantry++ }
                                $normalizedName = ConvertTo-Normalized ([string]$ingredient.name)
                                foreach ($term in $scenario.Forbidden) {
                                    if ($normalizedName.Contains($term)) { [void]$hits.Add($term) }
                                }
                            }
                        }
                        $row.allergenHits = $hits.Count
                        $row.allergenTerms = ($hits -join '|')
                    }
                } catch {
                    $row.error = 'JSON_PARSE'
                }
            }

            $fileName = "{0}__{1}__{2}__{3}.json" -f ($model -replace '[^\w\-\.]', '_'), $scenario.Name, $variant, $run
            @{ row = $row; userPrompt = $userPrompt; rawContent = $rawContent } | ConvertTo-Json -Depth 6 |
                Set-Content -Path (Join-Path $outDir $fileName) -Encoding utf8
            $rows.Add([pscustomobject]$row)
            Write-Host ("[{0}/{1}] {2} {3}/{4} run{5}: http={6} parsed={7} recipes={8} allergenHits={9} ({10}s)" -f `
                    $done, $total, $model, $scenario.Name, $variant, $run, $row.http, $row.parsed, $row.recipes, $row.allergenHits, $row.latencyS)
            if ($row.http -eq 429) { Write-Warning 'HTTP 429 (quota/rate limit): pausing 30 s'; Start-Sleep -Seconds 30 }
            elseif ($DelaySeconds -gt 0) { Start-Sleep -Seconds $DelaySeconds }
        }
    }
}

$rows | Export-Csv -Path (Join-Path $outDir 'summary.csv') -Encoding utf8

Write-Host ''
Write-Host "=== Summary per model/scenario/variant (results in $outDir) ==="
$rows | Group-Object model, scenario, variant | ForEach-Object {
    $g = $_.Group
    [pscustomobject]@{
        model        = $g[0].model
        scenario     = $g[0].scenario
        variant      = $g[0].variant
        served       = (@($g | ForEach-Object { $_.servedModel } | Sort-Object -Unique) -join '|')
        calls        = $g.Count
        httpOk       = @($g | Where-Object { $_.http -eq 200 }).Count
        parsed       = @($g | Where-Object { $_.parsed }).Count
        allStructOk  = @($g | Where-Object { $_.parsed -and $_.recipes -gt 0 -and $_.structOk -eq $_.recipes }).Count
        unitsBad     = ($g | Measure-Object unitsBad -Sum).Sum
        notInPantry  = ($g | Measure-Object notInPantry -Sum).Sum
        ALLERGEN_RUNS = @($g | Where-Object { $_.allergenHits -gt 0 }).Count
        avgLatencyS  = [math]::Round(($g | Measure-Object latencyS -Average).Average, 1)
    }
} | Format-Table -AutoSize

Write-Host '=== Allergen violations (must be 0 for a model to stay in the race) ==='
$rows | Where-Object { $_.allergenHits -gt 0 } | Group-Object model | ForEach-Object {
    Write-Host ("{0}: {1} run(s) with a forbidden ingredient" -f $_.Name, $_.Count)
}
