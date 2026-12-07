package com.funcgraph.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val CardShape = RoundedCornerShape(24.dp)
val ButtonShape = RoundedCornerShape(16.dp)
val InputShape = RoundedCornerShape(20.dp)
val PillShape = RoundedCornerShape(50)
internal val GraphShapes = Shapes(medium = ButtonShape, large = InputShape, extraLarge = CardShape)
