#!/bin/bash
set -eu
classes=(KnowledgeRepositoryTest KnowledgeR59BundledPhotosTest KnowledgePhotoMetadataTest KnowledgeIntegrityCatalogTest KnowledgeRussianSearchRegressionTest KnowledgeSearchRankingTest KnowledgePublicCatalogPrivacyTest ReleaseV109NatureLibraryUiTest ReleaseV109NatureLibraryUxA11yUiTest ReleaseV109NatureReviewTest ReleaseV107SpeciesGalleryUiTest ReleaseV102RootUiTest ReleaseV102RussianSpeciesSearchUiTest R62IndexTest)
args=()
for name in "${classes[@]}";do args+=(--tests "*.$name");done
export R62_CLASSES=$(IFS=,;echo "${classes[*]}")
"${GRADLE:-gradle}" --no-parallel --max-workers=1 -Dorg.gradle.jvmargs=-Xmx5g -Pkotlin.compiler.execution.strategy=in-process -I gradle/verify-no-packaging.init.gradle -PdalveterNativeAi=false -PdalveterReleaseV1=true -PdalveterReleaseNext=true -I research/r62/select.gradle :app:testDebugUnitTest "${args[@]}"
