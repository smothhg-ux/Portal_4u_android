package com.portalpasazera.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.portalpasazera.R
import com.portalpasazera.data.*
import com.portalpasazera.ui.LocalVision
import kotlinx.coroutines.*
import java.time.*
import kotlin.math.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore

private data class ArchiveImage(val title:String,val image:Int,val credit:String,val page:String,val licence:String)

private val examples=listOf(
    ArchiveImage("2011   ·   ICE 914 Metropolitan", R.drawable.plate_metro, "Bahntech (MyName) · CC BY 3.0",
        "Zuglaufschild_ICE_914_METropolitan_von_2011.jpg","licenses/by/3.0"),
    ArchiveImage("2024   ·   IC 7322 Barbakan", R.drawable.plate_barbakan, "Msz2001 · CC0",
        "PKP_Intercity_tablica_kierunkowa_wagonu.jpg","publicdomain/zero/1.0")
)

@Composable
internal fun HistoricalPlates() {
    var show by remember { mutableStateOf(false) }
    val links=LocalUriHandler.current
    Row(Modifier.fillMaxWidth().clickable { show=!show }.padding(vertical=10.dp),
        verticalAlignment=Alignment.CenterVertically) {
        Text(stringResource(R.string.ex_gallery),Modifier.weight(1f),style=MaterialTheme.typography.titleSmall)
        Icon(Icons.Rounded.ExpandMore,null)
    }
    if(show) examples.forEach { plate ->
        Text(plate.title, style=MaterialTheme.typography.titleSmall)
        Image(painterResource(plate.image),plate.title,Modifier.fillMaxWidth().heightIn(max=195.dp).clickable {
            runCatching { links.openUri("https://commons.wikimedia.org/wiki/File:"+plate.page) }
        })
        Text(plate.credit,Modifier.clickable {
            runCatching { links.openUri("https://creativecommons.org/"+plate.licence+"/") }
        }.padding(vertical=6.dp),color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.labelMedium)
    }
}