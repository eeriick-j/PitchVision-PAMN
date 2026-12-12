package com.example.pitchvision.data.auth

import android.database.sqlite.SQLiteConstraintException
import com.example.pitchvision.data.local.UserDao
import com.example.pitchvision.data.local.UserEntity
import com.example.pitchvision.data.local.toDomain
import com.example.pitchvision.domain.auth.AuthException
import com.example.pitchvision.domain.auth.AuthRepository
import com.example.pitchvision.domain.auth.AuthValidator
import com.example.pitchvision.domain.model.AuthProvider
import com.example.pitchvision.domain.model.SocialProfile
import com.example.pitchvision.domain.model.User
import java.util.UUID
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class AuthRepositoryImpl(
    private val userDao: UserDao,
    private val sessionStore: SessionStore,
    private val passwordHasher: PasswordHasher,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : AuthRepository {

    @OptIn(ExperimentalCoroutinesApi::class)
    override val currentUser: Flow<User?> = sessionStore.userId
        .flatMapLatest { userId ->
            if (userId == null) {
                flowOf(null)
            } else {
                userDao.observeById(userId).map { entity -> entity?.toDomain() }
            }
        }
        .flowOn(ioDispatcher)

    override suspend fun register(
        displayName: String,
        email: String,
        password: String,
    ): User = withContext(ioDispatcher) {
        val name = displayName.trim()
        val normalizedEmail = AuthValidator.normalizeEmail(email)
        if (AuthValidator.validateName(name) != null ||
            AuthValidator.validateEmail(normalizedEmail) != null ||
            AuthValidator.validatePassword(password) != null
        ) {
            throw AuthException.Unexpected("Registration payload is not valid.")
        }

        if (userDao.findByEmail(normalizedEmail) != null) {
            throw AuthException.EmailAlreadyRegistered
        }

        val passwordHash = passwordHasher.hash(password)
        val entity = UserEntity(
            id = UUID.randomUUID().toString(),
            displayName = name,
            email = normalizedEmail,
            provider = AuthProvider.LOCAL.name,
            providerId = null,
            avatarUrl = null,
            passwordHash = passwordHash.hash,
            passwordSalt = passwordHash.salt,
            createdAt = System.currentTimeMillis(),
        )

        try {
            userDao.insert(entity)
        } catch (exception: SQLiteConstraintException) {
            // The unique email index is the only realistic conflict here.
            throw AuthException.EmailAlreadyRegistered
        }

        sessionStore.save(entity.id)
        entity.toDomain()
    }

    override suspend fun login(email: String, password: String): User = withContext(ioDispatcher) {
        val normalizedEmail = AuthValidator.normalizeEmail(email)
        val entity = userDao.findByEmail(normalizedEmail)
            ?: throw AuthException.InvalidCredentials

        val hash = entity.passwordHash
        val salt = entity.passwordSalt
        if (entity.provider != AuthProvider.LOCAL.name || hash == null || salt == null) {
            throw AuthException.InvalidCredentials
        }

        if (!passwordHasher.verify(password, hash, salt)) {
            throw AuthException.InvalidCredentials
        }

        sessionStore.save(entity.id)
        entity.toDomain()
    }

    override suspend fun signInWith(profile: SocialProfile): User = withContext(ioDispatcher) {
        val normalizedEmail = AuthValidator.normalizeEmail(profile.email)
        if (AuthValidator.validateEmail(normalizedEmail) != null || profile.providerId.isBlank()) {
            throw AuthException.SocialSignInFailed(
                provider = profile.provider,
                detail = "The provider did not return a valid identity.",
            )
        }

        val existing = userDao.findByProvider(profile.provider.name, profile.providerId)
            ?: userDao.findByEmail(normalizedEmail)

        val entity = if (existing == null) {
            insertSocialUser(profile, normalizedEmail)
        } else {
            val isSameProvider = existing.provider == profile.provider.name
            val updated = existing.copy(
                displayName = if (isSameProvider) {
                    profile.displayName.trim().ifBlank { existing.displayName }
                } else {
                    existing.displayName
                },
                avatarUrl = profile.avatarUrl ?: existing.avatarUrl,
            )
            if (updated != existing) userDao.update(updated)
            updated
        }

        sessionStore.save(entity.id)
        entity.toDomain()
    }

    override suspend fun signOut() = withContext(ioDispatcher) {
        sessionStore.clear()
    }

    private suspend fun insertSocialUser(
        profile: SocialProfile,
        normalizedEmail: String,
    ): UserEntity {
        val entity = UserEntity(
            id = UUID.randomUUID().toString(),
            displayName = profile.displayName.trim().ifBlank { normalizedEmail.substringBefore('@') },
            email = normalizedEmail,
            provider = profile.provider.name,
            providerId = profile.providerId,
            avatarUrl = profile.avatarUrl,
            passwordHash = null,
            passwordSalt = null,
            createdAt = System.currentTimeMillis(),
        )

        try {
            userDao.insert(entity)
        } catch (exception: SQLiteConstraintException) {
            throw AuthException.SocialSignInFailed(
                provider = profile.provider,
                detail = "The account could not be linked. Please try again.",
            )
        }
        return entity
    }
}
