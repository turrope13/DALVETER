#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data/weather"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlin_home=$(cd "$(dirname "$(readlink -f "$(command -v kotlinc)")")/.." && pwd)
coroutines="$kotlin_home/lib/kotlinx-coroutines-core-jvm.jar"
python3 - "$src/WeatherStorage.kt" "$scratch/Storage.kt" <<'PY'
import re,sys
from pathlib import Path
m=re.search(r'(?m)^interface WeatherStorage \{\n[\s\S]*?^\}',Path(sys.argv[1]).read_text()); assert m
normalizer=re.search(r'(?m)^internal fun normalizeWeatherObservationZeros\([\s\S]*?^\}',Path(sys.argv[1]).read_text()); assert normalizer
Path(sys.argv[2]).write_text('package ru.dikora.app.data.weather\n'+m.group()+'\n'+normalizer.group())
PY
cat > "$scratch/Uri.kt" <<'KT'
package android.net
class Uri private constructor()
KT
cat > "$scratch/Photo.kt" <<'KT'
package ru.dikora.app.data.weather
import android.net.Uri
import java.io.File
// Test double only; Android image storage is not tested here.
class WeatherPhotoStore {
    val deleted=mutableListOf<String>()
    var beforeDelete: () -> Unit = {}
    fun copyFrom(uri:Uri):String=error("unused")
    fun file(name:String)=File(requireNotNull(System.getProperty("weather.fixture.dir")),name)
    fun delete(name:String):Boolean {beforeDelete();deleted.add(name);return true}
}
KT
kotlinc -jvm-target 17 -cp "$coroutines" "$src/../backup/RestoreAdmission.kt" "$src/"{WeatherModels,WeatherCachePolicy,WeatherMutationGuard,WeatherRepository,MetForecastAdapter,MetCacheTransaction,MetCacheWarning,MetResponsePolicy,MetRefreshPipeline,MetRequestSession,MetRetryStore,MetHttpsTransport,MetJsonDocument}.kt "$scratch/"*.kt "$root/scripts/local/Cycle035RepositoryChecks.kt" -include-runtime -d "$scratch/checks.jar"
printf '%s\n' 'synthetic weather photo fixture' > "$scratch/new.jpg"
java -Dweather.fixture.dir="$scratch" -cp "$scratch/checks.jar:$coroutines" cycle035repository.Cycle035RepositoryChecksKt
