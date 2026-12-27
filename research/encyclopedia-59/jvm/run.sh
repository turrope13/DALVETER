#!/usr/bin/env bash
# Run at repository root with R59_JARS pointing to the jars listed in deps.
set -euo pipefail
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
here=research/encyclopedia-59/jvm
export R58_FILE="$work/r58.json"
git show 215acaef1c10db232616cfc58e604525bf1ddd1f:app/src/main/assets/knowledge/catalog-v1.json >"$R58_FILE"
cp=""
while read -r group artifact version; do
    jar="${R59_JARS:?}/$artifact.jar"
    test -s "$jar"
    cp="${cp:+$cp:}$jar"
done <"$here/deps"
d=app/src/main/java/ru/dikora/app/data
t=app/src/test/java/ru/dikora/app/data/knowledge
tests=$(grep -L -E 'android|robolectric|mockito' $t/*Test.kt)
java -Xmx1g -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -cp "$cp" -d $work/classes $here/*.kt $d/core/{StoredNumbers,LocalTextQuery}.kt $d/backup/{BackupJsonGuard,RestoreAdmission}.kt $(ls $d/knowledge/*.kt|grep -vE 'ReaderPreferences') $tests
java -cp "$work/classes:$cp" org.junit.runner.JUnitCore $(for f in $tests;do echo ru.dikora.app.data.knowledge.$(basename $f .kt);done) ru.dikora.app.data.knowledge.UpgradeTest
