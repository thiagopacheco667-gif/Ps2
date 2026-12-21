package com.armsx2.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.armsx2.R

/**
 * Nexus2: Inter (SIL OFL 1.1, bundled in res/font) for everything read as information: body
 * text, descriptions, values, labels, hardware names and performance figures. Display, headline
 * and title styles keep the app's own face, so headings keep their character.
 */
val NexusInter = FontFamily(
    // Light and ExtraLight (owner, 15/12): the thin titles (NEXUS2, clock, phrase) were falling back to Regular.
    Font(R.font.inter_extralight, FontWeight.ExtraLight),
    Font(R.font.inter_light, FontWeight.Light),
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

/** Saira (SIL OFL 1.1, res/font): the printed game names on the Home console (owner, editor v57 — the free face
 *  closest to Eurostile). */
val NexusSaira = FontFamily(
    // ExtraLight, Light and Bold (owner, 19/12, the 9 design improvements): the NEXUS logo, the visor's digits and the
    // console's engraved labels are printed in Saira.
    Font(R.font.saira_extralight, FontWeight.ExtraLight),
    Font(R.font.saira_light, FontWeight.Light),
    Font(R.font.saira_medium, FontWeight.Medium),
    Font(R.font.saira_semibold, FontWeight.SemiBold),
    Font(R.font.saira_bold, FontWeight.Bold),
)

/** IBM Plex Sans Condensed (SIL OFL 1.1, res/font): the interface face of the Home (owner, 19/12, the 9 design
 *  improvements: one face for the interface, Saira only for what is printed on the console). */
val NexusPlexCondensed = FontFamily(
    Font(R.font.plex_cond_light, FontWeight.Light),
    Font(R.font.plex_cond_regular, FontWeight.Normal),
    Font(R.font.plex_cond_medium, FontWeight.Medium),
    Font(R.font.plex_cond_semibold, FontWeight.SemiBold),
)

/** Oxanium (SIL OFL 1.1, res/font; license in assets/licenses): only the Home greeting (owner, 21/12, "Fonte 1"). */
val NexusOxanium = FontFamily(Font(R.font.oxanium_regular, FontWeight.Normal))

val ArmsTypography = Typography(
    displayLarge = TextStyle(
        fontSize = 36.sp,
        lineHeight = 43.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.6).sp,
    ),
    headlineLarge = TextStyle(
        fontSize = 30.sp,
        lineHeight = 37.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.35).sp,
    ),
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        lineHeight = 31.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    headlineSmall = TextStyle(
        fontSize = 20.sp,
        lineHeight = 27.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleLarge = TextStyle(
        fontSize = 19.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
    ),
    bodyLarge = TextStyle(
        fontFamily = NexusInter,
        fontSize = 17.sp,
        lineHeight = 25.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = TextStyle(
        fontFamily = NexusInter,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontFamily = NexusInter,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = TextStyle(
        fontFamily = NexusInter,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelMedium = TextStyle(
        fontFamily = NexusInter,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelSmall = TextStyle(
        fontFamily = NexusInter,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Medium,
    ),
)
