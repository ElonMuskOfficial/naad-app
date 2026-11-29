package com.sahaj.naad.ui.theme

import androidx.compose.ui.graphics.Color

/*
 * YouTube Music's palette, measured pixel by pixel from the app (see docs/colour-scheme.md for what each
 * colour does there). Names are the hex values; Theme.kt gives them their roles.
 *
 * The one rule worth remembering: the brand red (#FF0033) is the LOGO's colour and nothing else's. The
 * interface itself is black, greys and white, with white as the primary colour.
 */

// Surfaces
val Black = Color(0xFF000000)
val Grey1A = Color(0xFF1A1A1A)   // search bar, browse tiles
val Grey1D = Color(0xFF1D1D1D)   // navigation bar, chips, pills, menus, the full player's seek track
val Grey21 = Color(0xFF212121)   // queue sheet, cards, the mini player card (measured #232323, indistinguishable)
val Grey2B = Color(0xFF2B2B2B)   // the current row in the queue
val Grey34 = Color(0xFF343434)   // dividers, tile buttons
val Grey39 = Color(0xFF393939)   // secondary button
val Grey4A = Color(0xFF4A4A4A)   // the mini player's progress track, a selected switch segment

// Text and icons
val White = Color(0xFFFFFFFF)
val Grey_F1 = Color(0xFFF1F1F1)  // titles, body text, icons (white at about 95%)
val GreyAA = Color(0xFFAAAAAA)   // secondary text
val Grey90 = Color(0xFF909090)   // tertiary text (empty-state messages)
val Ink = Color(0xFF0F0F0F)      // text and icons on a white surface

// Accent
val Blue = Color(0xFF3EA6FF)     // links and calls to action
