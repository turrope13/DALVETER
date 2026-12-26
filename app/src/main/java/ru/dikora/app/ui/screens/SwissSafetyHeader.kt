package ru.dikora.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.ui.theme.DalveterSwissTokens
import ru.dikora.app.ui.theme.DikoraAssetImage
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings

/** Photo is original bundled stone atlas artwork, not a local risk report,
 * forecast, location or emergency status. Actual warnings remain below it. */
@Composable
internal fun SwissSafetyHeader(tokens:DalveterSwissTokens,onBack:()->Unit) {
    val appearance=LocalDalveterAppearanceSettings.current
    val config=LocalConfiguration.current
    val font=LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth().background(tokens.canvas).testTag("swiss-safety-header")) {
        val artwork=maxWidth>=360.dp && config.screenHeightDp>=800 && font.isFinite() && font>0f && font<=1.15f &&
            (appearance.basePalette==AppearanceBasePalette.SWISS ||
                (appearance.glassMode!=AppearanceGlassMode.OFF && appearance.glassIntensity>0))
        Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal=8.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically) {
                IconButton(onClick=onBack,modifier=Modifier.size(48.dp).testTag("swiss-safety-back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack,contentDescription="Назад",tint=tokens.iconInk)
                }
                Column(Modifier.weight(1f).padding(end=8.dp)) {
                    Text("Безопасность",modifier=Modifier.semantics { heading() },
                        style=MaterialTheme.typography.headlineMedium.copy(fontSize=if(font>1.15f)22.sp else 30.sp,
                            lineHeight=if(font>1.15f)28.sp else 36.sp,fontWeight=FontWeight.Black),
                        color=tokens.ink)
                    Text("Личная безопасность · хранится на устройстве",
                        style=MaterialTheme.typography.bodyMedium,color=tokens.mutedInk)
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(tokens.hairline))
            if(artwork) DikoraAssetImage(assetPath="images/dalveter/themes-v2/stone.webp",contentDescription=null,
                modifier=Modifier.fillMaxWidth().height(154.dp).testTag("swiss-safety-photo"),
                shape=RectangleShape,contentScale=ContentScale.Crop,maxEdge=384)
        }
    }
}
