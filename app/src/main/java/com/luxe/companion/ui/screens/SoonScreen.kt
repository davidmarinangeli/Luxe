package com.luxe.companion.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.R
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.theme.LocalLuxe

/** Placeholder for the sections that are designed but not built yet. */
@Composable
fun SoonScreen(title: String, onBack: () -> Unit) {
    val c = LocalLuxe.current
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .width(360.dp)
                .glass(24.dp)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Lab(stringResource(R.string.soon), color = c.acc)
            H(title, 24.sp)
            Txt(stringResource(R.string.soon_body), size = 16.sp, color = c.soft, lineHeight = 22.sp)
            Ghost(stringResource(R.string.back_to_drinks), Modifier.padding(top = 8.dp).width(220.dp), icon = Icons.Back, onClick = onBack)
        }
    }
}
