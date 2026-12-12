package com.example.pitchvision.data.local

import com.example.pitchvision.domain.model.AuthProvider
import com.example.pitchvision.domain.model.User

fun UserEntity.toDomain(): User = User(
    id = id,
    displayName = displayName,
    email = email,
    provider = AuthProvider.entries.firstOrNull { it.name == provider } ?: AuthProvider.LOCAL,
    avatarUrl = avatarUrl,
    createdAt = createdAt,
)
