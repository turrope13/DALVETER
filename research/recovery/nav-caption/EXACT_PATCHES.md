# Navigation caption draft — UNVERIFIED / not app source

Base: `e34984a91d7f9ac7c0f9df7256d3c1f3d991bf1b`. Inert, exact recovery archive. Do not merge as a verified accessibility fix. Run the entire shell with 320 dp/200% in both themes, ensure remaining space for urgent notices and actions, and verify behavior above 200% in addition to the narrower fixture. No Compose test or TalkBack result is asserted here.

## Tests — SHA-256 `e09375e4c2175cf2c9cc08a560ed22e7696438591ee15216631c3da8dcb46530`
```diff
diff --git a/app/src/test/java/ru/dikora/app/ui/DikoraBottomNavigationTest.kt b/app/src/test/java/ru/dikora/app/ui/DikoraBottomNavigationTest.kt
index 14fbead..885ba46 100644
--- a/app/src/test/java/ru/dikora/app/ui/DikoraBottomNavigationTest.kt
+++ b/app/src/test/java/ru/dikora/app/ui/DikoraBottomNavigationTest.kt
@@ -1,21 +1,41 @@
 package ru.dikora.app.ui
 
 import android.content.res.Configuration
+import androidx.compose.foundation.layout.Box
+import androidx.compose.foundation.layout.fillMaxSize
 import androidx.compose.runtime.CompositionLocalProvider
+import androidx.compose.runtime.mutableStateOf
+import androidx.compose.ui.Alignment
+import androidx.compose.ui.Modifier
+import androidx.compose.ui.geometry.Rect
 import androidx.compose.ui.platform.LocalConfiguration
 import androidx.compose.ui.platform.LocalDensity
+import androidx.compose.ui.platform.testTag
 import androidx.compose.ui.semantics.Role
+import androidx.compose.ui.semantics.SemanticsActions
 import androidx.compose.ui.semantics.SemanticsProperties
+import androidx.compose.ui.semantics.getOrNull
 import androidx.compose.ui.test.SemanticsMatcher
 import androidx.compose.ui.test.assertCountEquals
+import androidx.compose.ui.test.assertHeightIsAtLeast
+import androidx.compose.ui.test.assertIsDisplayed
+import androidx.compose.ui.test.assertWidthIsAtLeast
+import androidx.compose.ui.test.assertWidthIsEqualTo
 import androidx.compose.ui.test.hasClickAction
+import androidx.compose.ui.test.hasContentDescription
+import androidx.compose.ui.test.hasText
+import androidx.compose.ui.text.TextLayoutResult
 import androidx.compose.ui.unit.Density
 import androidx.compose.ui.test.onNodeWithContentDescription
+import androidx.compose.ui.test.onNodeWithTag
 import androidx.compose.ui.test.assertIsSelected
 import androidx.compose.ui.test.junit4.createComposeRule
 import androidx.compose.ui.test.onNodeWithText
 import androidx.compose.ui.test.performClick
+import androidx.compose.ui.unit.dp
 import org.junit.Assert.assertEquals
+import org.junit.Assert.assertFalse
+import org.junit.Assert.assertTrue
 import org.junit.Rule
 import org.junit.Test
 import org.junit.runner.RunWith
@@ -89,4 +109,110 @@ class DikoraBottomNavigationTest {
         assertEquals(AppTab.PLACES, selected)
     }
 
+    @Test
+    @Config(qualifiers = "w320dp-h640dp-mdpi")
+    fun iconOnlyActiveCaptionInLightTheme() = largeTextCaption(dark = false)
+
+    @Test
+    @Config(qualifiers = "w320dp-h640dp-mdpi")
+    fun iconOnlyActiveCaptionInDarkTheme() = largeTextCaption(dark = true)
+
+    private fun largeTextCaption(dark: Boolean) {
+        val selected = mutableStateOf(AppTab.HOME)
+        val knowledge = mutableStateOf(false)
+        val ai = mutableStateOf(false)
+        var plannerOpens = 0
+        compose.setContent {
+            val configuration = Configuration(LocalConfiguration.current).apply { fontScale = 2f }
+            val density = Density(LocalDensity.current.density, fontScale = 2f)
+            CompositionLocalProvider(LocalConfiguration provides configuration, LocalDensity provides density) {
+                DikoraTheme(darkTheme = dark) {
+                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
+                        DikoraBottomNavigation(
+                            selectedTab = selected.value,
+                            onSelectTab = {
+                                selected.value = it
+                                knowledge.value = false
+                            },
+                            onOpenKnowledge = { knowledge.value = true },
+                            knowledgeSelected = knowledge.value,
+                            onOpenPlanner = { plannerOpens++ },
+                            aiSelected = ai.value,
+                            modifier = Modifier.testTag("caption-fixture-navigation"),
+                        )
+                    }
+                }
+            }
+        }
+        val tab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and hasClickAction()
+        val isSelected = SemanticsMatcher.expectValue(SemanticsProperties.Selected, true)
+        val hidden = SemanticsMatcher.keyIsDefined(SemanticsProperties.InvisibleToUser)
+
+        fun assertGeometry(captionBounds: Rect?) {
+            // Measure the actual navigation surface; resource qualifiers alone can be misleading.
+            val bar = compose.onNodeWithTag("caption-fixture-navigation")
+                .assertIsDisplayed().assertWidthIsEqualTo(320.dp).fetchSemanticsNode()
+            val barBounds = bar.boundsInRoot
+            assertEquals(bar.size.width.toFloat(), barBounds.width, 1f)
+
+            fun assertContained(rect: Rect) {
+                assertTrue("Child must fit inside the navigation surface: $rect in $barBounds",
+                    rect.left >= barBounds.left && rect.right <= barBounds.right &&
+                        rect.top >= barBounds.top && rect.bottom <= barBounds.bottom)
+            }
+            captionBounds?.let(::assertContained)
+
+            compose.onAllNodes(tab).assertCountEquals(5)
+            val targets = listOf("Главная", "Карта", "Знания", "План", "Профиль").map { label ->
+                val target = compose.onNode(tab and hasContentDescription(label))
+                target.assertIsDisplayed().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
+                val node = target.fetchSemanticsNode()
+                val rect = node.boundsInRoot
+                assertContained(rect)
+                captionBounds?.let { assertTrue("Caption must not overlap a tab", it.bottom <= rect.top) }
+                assertEquals(node.size.width.toFloat(), rect.width, 1f)
+                assertEquals(node.size.height.toFloat(), rect.height, 1f)
+                val name = hasText(label) or hasContentDescription(label)
+                compose.onAllNodes(name and !hidden, useUnmergedTree = true).assertCountEquals(1)
+                rect
+            }.sortedBy { it.left }
+            assertTrue("Tab targets must not overlap: $targets",
+                targets.zipWithNext().all { (left, right) -> left.right <= right.left })
+        }
+
+        fun assertCaption(title: String) {
+            val caption = compose.onNode(hasText(title) and hidden, useUnmergedTree = true).fetchSemanticsNode()
+            val bounds = caption.boundsInRoot
+            assertTrue("Caption must use at most one readable row at this size", bounds.height in 1f..38f)
+            assertEquals(caption.size.width.toFloat(), bounds.width, 1f)
+            assertEquals(caption.size.height.toFloat(), bounds.height, 1f)
+            val layoutResults = mutableListOf<TextLayoutResult>()
+            compose.runOnIdle {
+                assertTrue(caption.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layoutResults) == true)
+            }
+            val layout = layoutResults.single()
+            assertFalse(layout.hasVisualOverflow)
+            assertEquals(1, layout.lineCount)
+            assertFalse(layout.isLineEllipsized(0))
+            compose.onAllNodes(tab and isSelected).assertCountEquals(1)
+            compose.onNodeWithContentDescription(title).assertIsSelected()
+            assertGeometry(captionBounds = bounds)
+        }
+
+        assertCaption("Главная")
+        compose.onNodeWithContentDescription("Карта").performClick()
+        assertCaption("Карта")
+        compose.onNodeWithContentDescription("Знания").performClick()
+        assertCaption("Знания")
+        compose.onNodeWithContentDescription("План").performClick()
+        assertEquals(1, plannerOpens)
+        compose.onNodeWithContentDescription("Профиль").performClick()
+        assertCaption("Профиль")
+
+        // An auxiliary overlay can leave all root tabs unselected; don't show a false location.
+        compose.runOnIdle { ai.value = true }
+        compose.onAllNodes(tab and isSelected).assertCountEquals(0)
+        compose.onAllNodes(hidden, useUnmergedTree = true).assertCountEquals(0)
+        assertGeometry(captionBounds = null)
+    }
 }
```

## Product — SHA-256 `d5b090a04a223bb49053740227c64f05610d4c7bb28a51f75beb4f4101168ce6`
```diff
diff --git a/app/src/main/java/ru/dikora/app/ui/theme/DikoraDesignSystem.kt b/app/src/main/java/ru/dikora/app/ui/theme/DikoraDesignSystem.kt
index 99701ca..97f4aec 100644
--- a/app/src/main/java/ru/dikora/app/ui/theme/DikoraDesignSystem.kt
+++ b/app/src/main/java/ru/dikora/app/ui/theme/DikoraDesignSystem.kt
@@ -102,6 +102,7 @@ import androidx.compose.ui.platform.LocalFocusManager
 import androidx.compose.ui.text.style.TextAlign
 import androidx.compose.ui.text.style.TextOverflow
 import androidx.compose.ui.semantics.heading
+import androidx.compose.ui.semantics.invisibleToUser
 import androidx.compose.ui.semantics.contentDescription
 import androidx.compose.ui.semantics.semantics
 import androidx.compose.ui.semantics.stateDescription
@@ -1258,27 +1259,42 @@ internal fun DikoraBottomNavigation(
             val labelStyle = if (compactLabels) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium
             val contentWidth = dikoraNavigationContentWidth(widthDp, items.size).dp
             val navigationRow = if (contentWidth > maxWidth) Modifier.horizontalScroll(rememberScrollState()).width(contentWidth) else Modifier.fillMaxWidth()
-            Row(navigationRow.selectableGroup(),
-                verticalAlignment = Alignment.CenterVertically) {
-                items.forEach { item ->
-                    Column(
-                        Modifier.weight(1f).heightIn(min = if (iconsOnly) 48.dp else 56.dp)
-                            .selectable(selected = item.selected, onClick = item.open, role = Role.Tab)
-                            .then(if (iconsOnly) Modifier.semantics { contentDescription = item.title } else Modifier)
-                            .padding(horizontal = 2.dp, vertical = 6.dp),
-                        horizontalAlignment = Alignment.CenterHorizontally,
-                        verticalArrangement = Arrangement.Center
-                    ) {
-                        Box(Modifier.size(width = 40.dp, height = 28.dp)
-                            .background(if (item.selected) colors.primaryContainer else Color.Transparent, DikoraTokens.pillRadius),
-                            contentAlignment = Alignment.Center) {
-                            Icon(androidx.compose.ui.res.painterResource(item.iconRes), contentDescription = null,
-                                tint = if (item.selected) colors.onPrimaryContainer else inactive, modifier = Modifier.size(22.dp))
+            Column {
+                if (iconsOnly && fontScale.isFinite() && fontScale >= 2f && contentWidth <= maxWidth) {
+                    items.singleOrNull { it.selected }?.let { current ->
+                        // The selected tab already has this name for accessibility services.
+                        Text(
+                            current.title,
+                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp)
+                                .semantics { invisibleToUser() },
+                            style = MaterialTheme.typography.labelMedium,
+                            color = colors.onSurface,
+                            textAlign = TextAlign.Center,
+                        )
+                    }
+                }
+                Row(navigationRow.selectableGroup(),
+                    verticalAlignment = Alignment.CenterVertically) {
+                    items.forEach { item ->
+                        Column(
+                            Modifier.weight(1f).heightIn(min = if (iconsOnly) 48.dp else 56.dp)
+                                .selectable(selected = item.selected, onClick = item.open, role = Role.Tab)
+                                .then(if (iconsOnly) Modifier.semantics { contentDescription = item.title } else Modifier)
+                                .padding(horizontal = 2.dp, vertical = 6.dp),
+                            horizontalAlignment = Alignment.CenterHorizontally,
+                            verticalArrangement = Arrangement.Center
+                        ) {
+                            Box(Modifier.size(width = 40.dp, height = 28.dp)
+                                .background(if (item.selected) colors.primaryContainer else Color.Transparent, DikoraTokens.pillRadius),
+                                contentAlignment = Alignment.Center) {
+                                Icon(androidx.compose.ui.res.painterResource(item.iconRes), contentDescription = null,
+                                    tint = if (item.selected) colors.onPrimaryContainer else inactive, modifier = Modifier.size(22.dp))
+                            }
+                            if (!iconsOnly) Text(item.title, style = labelStyle,
+                                color = if (item.selected) active else inactive,
+                                fontWeight = if (item.selected) FontWeight.Bold else FontWeight.Medium,
+                                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                         }
-                        if (!iconsOnly) Text(item.title, style = labelStyle,
-                            color = if (item.selected) active else inactive,
-                            fontWeight = if (item.selected) FontWeight.Bold else FontWeight.Medium,
-                            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                     }
                 }
             }
```
