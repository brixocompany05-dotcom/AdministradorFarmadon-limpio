$matches = Get-ChildItem -Path 'app\src\main\java\com\app\administradorfarmadon\compras' -Recurse -Filter '*.kt' | Select-String -Pattern 'DialogoSelectorMesAnio|mostrarSelector|mostrarDatePicker|mostrarCalendario|selectorFecha'
foreach ($m in $matches) {
    Write-Output "$($m.Path):$($m.LineNumber): $($m.Line.Trim())"
}
