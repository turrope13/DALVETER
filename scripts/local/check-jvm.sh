#!/usr/bin/env bash
# Independent JVM smoke tests, without Android SDK, network, Gradle or JUnit.
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
command -v kotlinc >/dev/null
command -v java >/dev/null
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
src="$root/app/src/main/java/ru/dikora/app"
files=(data/core/LocalTextQuery.kt data/core/SensitiveTextPolicy.kt data/PlaceCoordinates.kt data/core/FieldCalculations.kt data/core/SmartTasks.kt data/core/HomePriorities.kt data/core/WorkspaceHealth.kt data/core/StoredNumbers.kt data/core/IntegritySummary.kt data/core/LocalStorageUsage.kt data/core/PerformanceMonitor.kt data/map/OfflineGeodesy.kt data/gear/GearModels.kt data/gear/GearCare.kt data/gear/GearPackCalculator.kt data/gear/GearTripPacking.kt data/gear/GearInventoryAnalytics.kt data/gear/GearPhotoInput.kt data/planner/ExpeditionResources.kt data/planner/TripResourceProfile.kt data/search/ExpiringSearchCache.kt data/search/SearchIdentityPolicy.kt data/ai/Utf8TokenDecoder.kt data/ai/AiModelFileIntegrity.kt data/ai/AiNetworkPolicy.kt ui/TabHistoryPolicy.kt ui/theme/DikoraLayoutPolicy.kt ui/theme/DikoraContainerPolicy.kt ui/theme/DikoraGridPolicy.kt)
files+=(data/core/ControlCenterNavigation.kt data/safety/SafetyPlanOverview.kt data/safety/SafetyModels.kt data/safety/SafetyDeadlineStatus.kt data/map/RouteGeometry.kt data/map/MapViewport.kt data/map/MapViewportIdentity.kt data/backup/RestoreJournalPhase.kt data/backup/RestoreCheckpointVerifier.kt data/knowledge/KnowledgeModels.kt data/knowledge/KnowledgeBrowseScope.kt data/knowledge/KnowledgeSearchRanking.kt data/knowledge/KnowledgeIdentifier.kt data/weather/WeatherModels.kt data/weather/WeatherObservationAnalytics.kt data/community/CommunityModels.kt data/community/CommunityTextShare.kt)
files+=(data/core/PlannerJournalIntegrity.kt data/planner/PlannerModels.kt data/journal/JournalDashboard.kt data/journal/FishingResultSelection.kt data/journal/JournalDurationSummary.kt data/journal/JournalHistoryFilter.kt data/journal/JournalStatistics.kt data/journal/FishingAnalytics.kt data/journal/PersonalActivitySummary.kt data/journal/YearReview.kt)
files+=(data/backup/BackupInputPolicy.kt data/search/GlobalSearchModels.kt data/search/GlobalSearchRanking.kt data/search/GlobalSearchFilterPolicy.kt data/community/CommunityDraftBrowse.kt)
python3 "$root/scripts/local/extract-journal-models.py" "$src/data/journal/JournalDatabase.kt" "$scratch/JournalHostModels.kt"
for i in "${!files[@]}"; do files[$i]="$src/${files[$i]}"; done
kotlinc -jvm-target 17 "$root"/app/src/main/java/dalveter/ai/engine/*.kt "${files[@]}" "$scratch/JournalHostModels.kt" "$root/scripts/local/LocalJvmChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
