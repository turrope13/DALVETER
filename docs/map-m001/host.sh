#!/bin/bash
set -eu
temp=$(mktemp -d)
trap 'rm -rf "$temp"' EXIT
lib="${GRADLE_HOME:?}/lib"
m=app/src/main/java/ru/dikora/app
s=app/src/test/java/ru/dikora/app
cp=$(echo $lib/{kotlin-stdlib-*,junit-4*,hamcrest-core-*}.jar|tr ' ' :)
tests=($s/ui/screens/MapMeasureDraftTest.kt $s/data/GpsFixPolicyTest.kt $s/ui/map/{OnlineMapGeometry,OverviewCamera}Test.kt $s/data/map/{OfflineGeodesy,PersonalTrackDateline}Test.kt $(find $s -name 'M001*Test.kt' ! -name '*UiTest.kt'))
java -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx650m -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -cp "$cp" -d "$temp/tests.jar" scripts/local/{MapImportCopy,MapImportCommit,PersonalTrack,RouteArea,PersonalTrackSession,PersonalTrackStore,TrackGpxPreview}Checks.kt $m/data/backup/RestoreAdmission.kt $m/ui/screens/MapMeasureDraft.kt $m/data/GpsFixPolicy.kt $m/data/PlaceCoordinates.kt $m/data/map/{MapImportCommit,RouteArea,PersonalTrackStore,PersonalTrackSession,PersonalTrackGpx,TrackGpxPreview,PersonalTrackRecorder,OfflineGeodesy,OfflineMapCoverage,RouteGeometry,RouteGpx,RouteGpxImport,RouteDocumentIO,MapsforgePrefix,MapImportCopy}.kt $m/ui/map/{OnlineMapProjection,OnlineTileCoordinates,OnlineTileLayout,OverviewCamera}.kt "${tests[@]}"
java -cp "$temp/tests.jar:$cp" org.junit.runner.JUnitCore $(printf '%s\n' "${tests[@]}"|sed 's|app/src/test/java/||;s|/|.|g;s/.kt$//')
java -cp "$temp/tests.jar:$cp" ru.dikora.app.data.map.MapImportCopyChecksKt
java -cp "$temp/tests.jar:$cp" PersonalTrackChecksKt
for suite in RouteArea PersonalTrackSession PersonalTrackStore TrackGpxPreview ru.dikora.app.data.map.MapImportCommit;do
java -cp "$temp/tests.jar:$cp" "${suite}ChecksKt"
done
