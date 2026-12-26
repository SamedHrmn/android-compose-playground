package com.samedhrmn.mentesebank.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.samedhrmn.mentesebank.R
import com.samedhrmn.mentesebank.model.Money
import com.samedhrmn.mentesebank.model.MovementKind
import com.samedhrmn.mentesebank.model.Recipient
import com.samedhrmn.mentesebank.ui.theme.Brand

/**
 * The two leaves of the logo at full size. The accounts sit on the dark one and an account on the
 * brass one, so an open phone shows the whole hinge.
 */
enum class Leaf(val color: Color, val onColor: Color) {
    DARK(Brand.Aubergine, Color.White),
    BRASS(Brand.Brass, Brand.OnBrass),
}

@Composable
fun LeafCard(leaf: Leaf, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = leaf.color,
        contentColor = leaf.onColor,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), content = content)
    }
}

/** A round button with its name underneath. */
@Composable
fun QuickAction(
    @DrawableRes icon: Int,
    label: String,
    container: Color,
    content: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = Color.Transparent,
        contentColor = Color.White,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.alpha(if (enabled) 1f else 0.5f),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.widthIn(min = 88.dp).padding(8.dp),
        ) {
            Surface(color = container, contentColor = content, shape = CircleShape, modifier = Modifier.size(52.dp)) {
                Box(contentAlignment = Alignment.Center) { AppIcon(icon, description = null) }
            }
            Spacer(Modifier.height(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        }
    }
}

/** The amount with a smaller fraction, so that the part people read first stands out. */
fun Money.styled(): AnnotatedString {
    val text = text()
    val split = text.length - 3
    if (split <= 0 || text[split].isDigit()) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text.take(split))
        withStyle(SpanStyle(fontSize = 0.62.em, fontWeight = FontWeight.Medium)) { append(text.drop(split)) }
    }
}

private val avatarColors = listOf(
    Color(0xFF6B3A64), Color(0xFF7A5600), Color(0xFF2F5D62), Color(0xFF4A4E8C), Color(0xFF8C3B3B), Color(0xFF3F6B3A),
)

/** Initials on a colour that stays the same for a person. Decoration: the name is always next to it. */
@Composable
fun Avatar(recipient: Recipient, index: Int) {
    Surface(
        color = avatarColors[index % avatarColors.size],
        contentColor = Color.White,
        shape = CircleShape,
        modifier = Modifier.size(44.dp).clearAndSetSemantics { },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(recipient.initials, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
fun MovementIcon(kind: MovementKind) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = CircleShape,
        modifier = Modifier.size(44.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            AppIcon(
                when (kind) {
                    MovementKind.SHOPPING -> R.drawable.ic_shopping
                    MovementKind.FOOD -> R.drawable.ic_food
                    MovementKind.TRAVEL -> R.drawable.ic_travel
                    MovementKind.HEALTH -> R.drawable.ic_health
                    MovementKind.LEISURE -> R.drawable.ic_leisure
                    MovementKind.HOME -> R.drawable.ic_home
                    MovementKind.SALARY -> R.drawable.ic_salary
                    MovementKind.SAVINGS -> R.drawable.ic_savings
                    MovementKind.TRANSFER -> R.drawable.ic_send
                },
                description = null,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
