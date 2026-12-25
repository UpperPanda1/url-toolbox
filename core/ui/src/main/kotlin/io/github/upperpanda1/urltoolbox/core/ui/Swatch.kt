package io.github.upperpanda1.urltoolbox.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing

/** A small square of one colour, next to its name. Plain, because stepped corners this small look like a plus sign. */
@Composable
fun Swatch(color: Color) = Spacer(Modifier.size(Spacing.l).background(color))
