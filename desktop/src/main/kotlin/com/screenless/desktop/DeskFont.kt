package com.screenless.desktop

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font

/** The bundled typeface, for the shared screens. The files are in shared/res/font. */
val Nunito = FontFamily(
    Font("font/nunito_600.ttf", FontWeight.SemiBold),
    Font("font/nunito_700.ttf", FontWeight.Bold),
    Font("font/nunito_800.ttf", FontWeight.ExtraBold),
    Font("font/nunito_900.ttf", FontWeight.Black),
)
