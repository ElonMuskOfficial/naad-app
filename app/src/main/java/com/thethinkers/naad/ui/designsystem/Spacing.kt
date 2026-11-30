package com.thethinkers.naad.ui.designsystem

import androidx.compose.ui.unit.dp

/*
 * The app's vertical rhythm, from Material's spacing guidance: spacing is set once by the parent container (list
 * padding and gaps), not added by each child, so gaps are deliberate values instead of sums of paddings.
 */

/** Between the blocks of a page: the heading and each section, a header and the list under it. */
val SectionGap = 16.dp

/** Between a section's title and its content. Half the section gap, so a title reads as part of what follows it. */
val TitleGap = 8.dp

/** Above a page's first block, below the status bar or the top bar. */
val PageTopPadding = 8.dp

/** Below a page's last block, above the mini player or the bottom bar. Same as the section gap. */
val PageBottomPadding = 16.dp
