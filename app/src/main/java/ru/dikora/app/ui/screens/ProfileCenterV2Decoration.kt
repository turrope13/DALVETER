package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.theme.DalveterV2DecorativeMotif
import ru.dikora.app.ui.theme.DikoraAssetImage

/** Approved original 64×36 winter board crop: decorative, not a profile photo,
 * current weather or personal data. Only the passive Profile/Help header calls it. */
@Composable
internal fun ProfileCenterV2Decoration(
    scope: String,
    appearance: AppearanceSettings,
    colors: ColorScheme
) {
    Row(horizontalArrangement=Arrangement.spacedBy(4.dp),verticalAlignment=Alignment.CenterVertically) {
        DikoraAssetImage(assetPath="images/dalveter/season_winter.webp",contentDescription=null,
            modifier=Modifier.size(64.dp,36.dp).testTag("$scope-v2-art"),
            contentScale=ContentScale.Crop,shape=RoundedCornerShape(8.dp),maxEdge=128)
        DalveterV2DecorativeMotif(Modifier.size(12.dp,36.dp).testTag("$scope-v2-motif"),appearance,colors)
    }
}
