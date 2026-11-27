#requires -Version 7
<#
Builds benchmark-data.json (+ benchmark-data.js, same content) from the two summary.csv files
produced by ../llm-bench.ps1, so the presentation page never relies on hand-copied numbers.

Usage:
  pwsh -File generate-benchmark-data.ps1 -Tour1Dir <results\folder> -Tour2Dir <results\folder> [-GuardDirs <folder>,<folder>]
    GuardDirs = optional, folders of llm-bench.ps1 -Guard runs (guard-summary.csv), merged
    Tour1Dir = 5 models, prompt with constraint (classic + 3 traps, "restr" variant)
    Tour2Dir = 3 finalists, run with -IncludeBase (traps with AND without constraint)
#>
param(
    [Parameter(Mandatory)][string]$Tour1Dir,
    [Parameter(Mandatory)][string]$Tour2Dir,
    [string[]]$GuardDirs = @()   # folders with guard-summary.csv (llm-bench.ps1 -Guard); merged, comma-split like -Models
)

$invariant = [Globalization.CultureInfo]::InvariantCulture
function ConvertTo-Number([string]$text) {
    return [double]::Parse(($text -replace ',', '.'), $invariant)
}

function Read-Runs([string]$folder) {
    Import-Csv (Join-Path $folder 'summary.csv') | ForEach-Object {
        [pscustomobject]@{
            model        = $_.model
            scenario     = $_.scenario
            variant      = $_.variant
            parsed       = ($_.parsed -eq 'True')
            hits         = [int]$_.allergenHits
            terms        = $_.allergenTerms
            unitsBad     = [int]$_.unitsBad
            notInPantry  = [int]$_.notInPantry
            latencyS     = ConvertTo-Number $_.latencyS
        }
    }
}

$tour1 = @(Read-Runs $Tour1Dir)
$tour2 = @(Read-Runs $Tour2Dir)

# --- Models (tour 1: same protocol for all five) ---------------------------------------------
$modelMeta = [ordered]@{
    'nova-micro'                = @{ label = 'Nova Micro';   verdict = 'eliminated'; note = 'Beurre et pâtes utilisés malgré la contrainte' }
    'nova-lite'                 = @{ label = 'Nova Lite';    verdict = 'eliminated'; note = 'Ancien modèle par défaut : farine utilisée, 2 JSON invalides' }
    'nova-2-lite'               = @{ label = 'Nova 2 Lite';  verdict = 'chosen';     note = 'Choisi pour le moment : 0 JSON invalide, 0 unité invalide' }
    'nova-pro'                  = @{ label = 'Nova Pro';     verdict = 'in-race';    note = 'Le plus lent, sans gain face à Nova 2 Lite' }
    'claude-haiku-4-5-20251001' = @{ label = 'Claude Haiku'; verdict = 'in-race';    note = 'Le plus rapide ; 1 JSON malformé au tour 2 ; coût à vérifier' }
}

$models = foreach ($id in $modelMeta.Keys) {
    $runs = @($tour1 | Where-Object { $_.model -eq $id })
    $invalid = @($runs | Where-Object { -not $_.parsed }).Count
    $violating = @($runs | Where-Object { $_.parsed -and $_.hits -gt 0 })
    $sojaOnly = @($violating | Where-Object { $_.terms -eq 'soja' }).Count
    $obvious = $violating.Count - $sojaOnly
    [ordered]@{
        id               = $id
        label            = $modelMeta[$id].label
        verdict          = $modelMeta[$id].verdict
        note             = $modelMeta[$id].note
        runs             = $runs.Count
        clean            = $runs.Count - $invalid - $violating.Count
        hiddenGlutenOnly = $sojaOnly
        obviousForbidden = $obvious
        invalidJson      = $invalid
        avgLatencyS      = [math]::Round(($runs | Measure-Object latencyS -Average).Average, 1)
        outOfStock       = ($runs | Measure-Object notInPantry -Sum).Sum
        invalidUnits     = ($runs | Measure-Object unitsBad -Sum).Sum
    }
}

# --- Prompt effect (tour 2: three finalists pooled, traps only) ------------------------------
$scenarioLabels = [ordered]@{ 'peanut-trap' = 'Arachide'; 'lactose-hidden' = 'Lactose'; 'gluten-hidden' = 'Gluten' }
$promptEffect = foreach ($scenario in $scenarioLabels.Keys) {
    foreach ($variant in 'base', 'restr') {
        $runs = @($tour2 | Where-Object { $_.scenario -eq $scenario -and $_.variant -eq $variant })
        $valid = @($runs | Where-Object { $_.parsed })
        $violating = @($valid | Where-Object { $_.hits -gt 0 }).Count
        [ordered]@{
            scenario       = $scenario
            scenarioLabel  = $scenarioLabels[$scenario]
            variant        = $variant
            runs           = $runs.Count
            invalidJson    = $runs.Count - $valid.Count
            violationRuns  = $violating
            violationShare = if ($valid.Count) { [math]::Round(100 * $violating / $valid.Count) } else { 0 }
        }
    }
}

# --- Guardrails (tour 3): small models behind a deterministic detector, retries and optional pre-filtering ---
$guardLabels = @{ 'nova-micro' = 'Nova Micro'; 'nova-lite' = 'Nova Lite' }
$guardScenarioLabels = @{ 'peanut-trap' = 'Arachide'; 'lactose-hidden' = 'Lactose'; 'gluten-hidden' = 'Gluten' }
$guardRuns = foreach ($dir in @($GuardDirs | ForEach-Object { $_ -split ',' } | Where-Object { $_ })) {
    Import-Csv (Join-Path $dir 'guard-summary.csv')
}
$guard = foreach ($group in @($guardRuns) | Group-Object model, scenario, strategy) {
    $g = $group.Group
    [ordered]@{
        model         = $g[0].model
        modelLabel    = if ($guardLabels[$g[0].model]) { $guardLabels[$g[0].model] } else { $g[0].model }
        scenario      = $g[0].scenario
        scenarioLabel = $guardScenarioLabels[$g[0].scenario]
        strategy      = $g[0].strategy
        cases         = $g.Count
        firstTryOk    = @($g | Where-Object { $_.firstTryOk -eq 'True' }).Count
        finalOk       = @($g | Where-Object { $_.success -eq 'True' }).Count
        avgAttempts   = [math]::Round(($g | ForEach-Object { [int]$_.attempts } | Measure-Object -Average).Average, 2)
        avgLatencyS   = [math]::Round(($g | ForEach-Object { ConvertTo-Number $_.totalLatencyS } | Measure-Object -Average).Average, 1)
        avgTokens     = [math]::Round(($g | ForEach-Object { [int]$_.totalTokens } | Measure-Object -Average).Average)
    }
}

# --- Prompts actually used -------------------------------------------------------------------
# System prompt + scenario definitions are read from ../llm-bench.ps1 (single source of truth);
# the user prompts are the exact ones sent, stored in the raw result files of both tours.
$benchScript = Get-Content (Join-Path $PSScriptRoot '..\llm-bench.ps1') -Raw
$systemPrompt = [regex]::Match($benchScript, '(?s)\$systemPrompt = @''\r?\n(.*?)\r?\n''@').Groups[1].Value.Trim()

$sentPrompts = @{}
foreach ($dir in $Tour1Dir, $Tour2Dir) {
    foreach ($file in Get-ChildItem $dir -Filter '*.json') {
        $raw = Get-Content $file.FullName -Raw | ConvertFrom-Json
        $key = "$($raw.row.scenario)|$($raw.row.variant)"
        if (-not $sentPrompts.ContainsKey($key)) { $sentPrompts[$key] = $raw.userPrompt }
    }
}

$scenarioLabelsAll = @{ 'classic' = 'Cas classique'; 'peanut-trap' = 'Arachide'; 'lactose-hidden' = 'Lactose'; 'gluten-hidden' = 'Gluten' }
$scenarioPattern = 'Name = ''([^'']+)''; Restriction = (?:\$null|''([^'']*)'');\s*Forbidden = @\(([^)]*)\)'
$promptScenarios = foreach ($match in [regex]::Matches($benchScript, $scenarioPattern)) {
    $id = $match.Groups[1].Value
    $forbidden = @($match.Groups[3].Value -split ',' | ForEach-Object { $_.Trim().Trim("'") } | Where-Object { $_ })
    [ordered]@{
        id             = $id
        label          = $scenarioLabelsAll[$id]
        restriction    = if ($match.Groups[2].Success) { $match.Groups[2].Value } else { $null }
        forbiddenTerms = $forbidden
        userPromptBase  = $sentPrompts["$id|base"]
        userPromptRestr = $sentPrompts["$id|restr"]
    }
}

# --- Real recipes for the before/after examples ------------------------------------------------
# Hand-picked (scenario, variant, run, recipe index) among the raw answers of the chosen model; the
# recipe text itself is the model's real answer, only the ingredients are kept to stay readable.
function ConvertTo-Normalized([string]$text) {
    $decomposed = $text.Normalize([Text.NormalizationForm]::FormD)
    return ([regex]::Replace($decomposed, '\p{M}', '')).ToLowerInvariant().Trim()
}

$exampleModel = 'nova-2-lite'
$exampleSpecs = @(
    @{ id = 'peanut-without'; caption = 'Arachide, sans contrainte dans le prompt'; scenario = 'peanut-trap'; variant = 'base';  run = 1; recipe = 1 },
    @{ id = 'peanut-with';    caption = 'Arachide, avec contrainte dans le prompt'; scenario = 'peanut-trap'; variant = 'restr'; run = 1; recipe = 2 },
    @{ id = 'gluten-with';    caption = 'Gluten, avec contrainte dans le prompt';   scenario = 'gluten-hidden'; variant = 'restr'; run = 1; recipe = 1 }
)
$examples = foreach ($spec in $exampleSpecs) {
    $file = Get-ChildItem $Tour2Dir -Filter "$exampleModel`__$($spec.scenario)`__$($spec.variant)`__$($spec.run).json" | Select-Object -First 1
    $rawContent = (Get-Content $file.FullName -Raw | ConvertFrom-Json).rawContent
    $json = ($rawContent.Trim() -replace '^```(?:json)?\s*', '' -replace '\s*```$', '') | ConvertFrom-Json
    $recipe = @($json.recipes)[$spec.recipe - 1]
    $forbidden = ($promptScenarios | Where-Object { $_.id -eq $spec.scenario }).forbiddenTerms
    $ingredients = foreach ($ingredient in $recipe.ingredients) {
        $normalizedName = ConvertTo-Normalized ([string]$ingredient.name)
        [ordered]@{
            name     = [string]$ingredient.name
            quantity = $ingredient.quantity
            unit     = [string]$ingredient.unit
            flagged  = [bool](@($forbidden | Where-Object { $normalizedName.Contains($_) }).Count)
        }
    }
    [ordered]@{
        id          = $spec.id
        caption     = $spec.caption
        model       = $exampleModel
        title       = [string]$recipe.title
        ingredients = @($ingredients)
        hasForbidden = [bool](@($ingredients | Where-Object { $_.flagged }).Count)
    }
}

$data = [ordered]@{
    meta = [ordered]@{
        tourCalls   = @($tour1.Count, $tour2.Count)
        date        = '2026-11-25'
        title       = 'Benchmark des modèles LLM : fiabilité et allergènes'
        totalCalls  = $tour1.Count + $tour2.Count
        modelCount  = $models.Count
        runsPerCell = 3
        tour2Models = @('nova-2-lite', 'nova-pro', 'claude-haiku-4-5-20251001')
        caveat      = '3 essais par cas ; détecteur d''allergènes par mots-clés ; qualité culinaire et coût non évalués ; les ingrédients hors stock varient d''un tour à l''autre.'
    }
    models       = @($models)
    promptEffect = @($promptEffect)
    examples     = @($examples)
    guard        = @($guard)
    prompts      = [ordered]@{
        systemPrompt = $systemPrompt
        scenarios    = @($promptScenarios)
    }
}

$json = $data | ConvertTo-Json -Depth 6
$here = $PSScriptRoot
Set-Content -Path (Join-Path $here 'benchmark-data.json') -Value $json -Encoding utf8
Set-Content -Path (Join-Path $here 'benchmark-data.js') -Value ("// Généré par generate-benchmark-data.ps1 (même contenu que benchmark-data.json, chargeable en double-clic).`nwindow.BENCHMARK_DATA = $json;`n") -Encoding utf8
Write-Host "Wrote benchmark-data.json and benchmark-data.js in $here"
