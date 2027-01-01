#!/bin/bash
set -eu
root=app/src/main/java/ru/dikora/app
temp=$(mktemp -d)
trap 'rm -rf "$temp"' EXIT
lib="${GRADLE_HOME:?}/lib"
for rev in cc6233b297e5f8689aee5949610b65cb292bdc95 HEAD; do
    echo "$rev"
    git archive "$rev" "$root/ui/map/OverviewCamera.kt" "$root/data/map/"{MapImportCopy,MapsforgePrefix}.kt | tar -C "$temp" -x
    java -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx420m -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -cp "$(echo "$lib"/kotlin-stdlib-[0-9]*.jar)" -d "$temp/b.jar" "$temp/$root/ui/map/OverviewCamera.kt" "$temp/$root/data/map/"*.kt docs/map-m001/Measure.kt
    /usr/bin/time -f "maxrss_kib=%M" java -Xmx200m -cp "$temp/b.jar:$lib/*" ru.dikora.app.ui.map.MeasureKt
done
