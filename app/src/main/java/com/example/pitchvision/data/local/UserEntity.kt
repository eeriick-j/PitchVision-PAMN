package com.example.pitchvision.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "users",
    indices = [
        Index(value = ["email"], unique = true),
        Index(value = ["provider", "provider_id"], unique = true),
    ],
)
data class UserEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "display_name") val displayName: String,
    val email: String,
    val provider: String,
    @ColumnInfo(name = "provider_id") val providerId: String?,
    @ColumnInfo(name = "avatar_url") val avatarUrl: String?,
    @ColumnInfo(name = "password_hash") val passwordHash: String?,
    @ColumnInfo(name = "password_salt") val passwordSalt: String?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)
