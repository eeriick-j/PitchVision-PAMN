package com.example.pitchvision.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pitchvision.R
import com.example.pitchvision.domain.model.AuthProvider
import com.example.pitchvision.ui.theme.Emerald
import com.example.pitchvision.ui.theme.EmeraldDeep

@Composable
fun ProviderLogo(
    provider: AuthProvider,
    modifier: Modifier = Modifier.size(20.dp),
) {
    when (provider) {
        AuthProvider.GOOGLE -> Image(
            painter = painterResource(R.drawable.ic_google),
            contentDescription = null,
            modifier = modifier,
        )

        AuthProvider.MICROSOFT -> Image(
            painter = painterResource(R.drawable.ic_microsoft),
            contentDescription = null,
            modifier = modifier,
        )

        AuthProvider.LOCAL -> Icon(
            imageVector = Icons.Outlined.Person,
            contentDescription = null,
            modifier = modifier,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun AuthProvider.displayName(): String = stringResource(
    when (this) {
        AuthProvider.LOCAL -> R.string.provider_local
        AuthProvider.GOOGLE -> R.string.provider_google
        AuthProvider.MICROSOFT -> R.string.provider_microsoft
    },
)

@Composable
fun InitialsAvatar(
    initials: String,
    size: Dp,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = (size.value * 0.36f).sp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Emerald, EmeraldDeep),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials.ifBlank { "PV" },
            color = Color(0xFF062B1C),
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.sp,
        )
    }
}
