package com.example.ui.camera

// =============================================================================
//  IDENTITÀ FIREBASE SICURA: ACCESSO EMAIL REALE, UPGRADE LEGACY, SYNC PROFILO
//  + AVATAR BASE64 LEGGERO SU FIRESTORE (NESSUN FIREBASE STORAGE).
//  Le password non vengono mai loggate né salvate nelle preferenze.
// =============================================================================

import android.content.Context
import android.util.Base64
import com.example.data.forum.ForumRepository
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest

object ChatIdentity {
    private val signOutScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _authRevision = MutableStateFlow(0)
    val authRevision: StateFlow<Int> = _authRevision.asStateFlow()

    fun isFirebaseConfigured(): Boolean = runCatching {
        FirebaseApp.getApps(FirebaseApp.getInstance().applicationContext).isNotEmpty()
    }.getOrElse {
        runCatching { FirebaseAuth.getInstance(); true }.getOrDefault(false)
    }

    private fun auth(): FirebaseAuth? = runCatching { FirebaseAuth.getInstance() }.getOrNull()
    private fun db(): FirebaseFirestore? = runCatching { FirebaseFirestore.getInstance() }.getOrNull()

    fun currentUid(): String? = runCatching { auth()?.currentUser?.uid }.getOrNull()
    fun currentEmail(): String? = runCatching { auth()?.currentUser?.email }.getOrNull()
    fun isCurrentEmailVerified(): Boolean = runCatching { auth()?.currentUser?.isEmailVerified == true }.getOrDefault(false)
    fun isLegacySyntheticSession(): Boolean =
        currentUid() != null && InputValidation.isLegacySyntheticEmail(currentEmail())

    private fun syntheticEmail(username: String): String =
        "${InputValidation.normalizeUsername(username)}@${InputValidation.LEGACY_EMAIL_DOMAIN}"

    fun displayNameDocId(raw: String): String =
        raw.trim().lowercase().replace(Regex("\\s+"), " ").replace("/", "_")

    private fun deriveLegacyPassword(username: String, rawPassword: String): String {
        val input = "${InputValidation.normalizeUsername(username)}:$rawPassword".toByteArray(Charsets.UTF_8)
        val digest = MessageDigest.getInstance("SHA-256").digest(input)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun resolveAvatarBase64(context: Context, profile: UserProfile): String {
        val file = ProfileAssetStore.file(context, profile.avatarFile)
            ?: profile.avatarPhotoPath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() && it.isFile }
        return SecureImageLoader.compressFileToBase64(file).orEmpty()
    }

    private fun resolveBannerBase64(context: Context, profile: UserProfile): String {
        val file = ProfileAssetStore.file(context, profile.bannerFile) ?: return ""
        return SecureImageLoader.compressFileToBase64(
            file = file,
            maxSidePx = 720,
            maxBase64Chars = 220_000
        ).orEmpty()
    }

    suspend fun signUpWithEmail(
        context: Context,
        profile: UserProfile,
        email: String,
        rawPassword: String
    ): ChatUser? {
        val firebaseAuth = auth() ?: return null
        val firestore = db() ?: return null
        val uname = InputValidation.normalizeUsername(profile.username)
        val cleanEmail = InputValidation.normalizeEmail(email)
        require(InputValidation.isValidUsername(uname)) { "invalid_username" }
        require(InputValidation.isValidRealEmail(cleanEmail)) { "invalid_email" }
        require(InputValidation.isValidPassword(rawPassword, legacyAllowed = false)) { "invalid_password" }

        val existingName = runCatching { firestore.collection("usernames").document(uname).get().await() }.getOrNull()
        if (existingName != null && existingName.exists() && !existingName.getString("uid").isNullOrBlank()) {
            throw IllegalStateException("username_taken")
        }

        val cleanDisplayName = InputValidation.sanitizeDisplayName(profile.displayName, uname)
        val nameKey = displayNameDocId(cleanDisplayName)
        if (nameKey.isNotBlank()) {
            val existingDisplay = runCatching {
                firestore.collection("displayNames").document(nameKey).get().await()
            }.getOrNull()
            if (existingDisplay != null && existingDisplay.exists() && !existingDisplay.getString("uid").isNullOrBlank()) {
                throw IllegalStateException("display_name_taken")
            }
        }

        val avatarB64 = resolveAvatarBase64(context, profile)

        if (firebaseAuth.currentUser != null) {
            runCatching { firebaseAuth.signOut() }
        }

        val firebaseUser = firebaseAuth.createUserWithEmailAndPassword(cleanEmail, rawPassword).await().user
            ?: return null

        val bannerB64 = resolveBannerBase64(context, profile)
        val badgeKey = ProfileBadge.resolve(context, profile).key

        return try {
            if (avatarB64.isNotBlank()) {
                when (val mod = ImageModeration.checkBase64(avatarB64)) {
                    is ModerationResult.Allowed -> Unit
                    is ModerationResult.Blocked -> throw IllegalStateException("content_blocked")
                    is ModerationResult.Error -> throw IllegalStateException(mod.reason)
                }
            }
            val chatUser = reserveUsernameAndWriteProfile(
                firestore = firestore,
                uid = firebaseUser.uid,
                uname = uname,
                profile = profile,
                avatarBase64 = avatarB64,
                bannerBase64 = bannerB64,
                badgeKey = badgeKey
            )
            runCatching { firebaseUser.sendEmailVerification().await() }
            runCatching { ForumRepository(firestore, firebaseAuth).ensureMembership() }
            _authRevision.update { it + 1 }
            chatUser
        } catch (t: Throwable) {
            runCatching { firebaseUser.delete().await() }
            runCatching { firebaseAuth.signOut() }
            throw t
        }
    }

    suspend fun signInWithEmail(
        context: Context,
        email: String,
        rawPassword: String
    ): UserProfile? {
        val firebaseAuth = auth() ?: return null
        val firestore = db() ?: return null
        val cleanEmail = InputValidation.normalizeEmail(email)
        require(InputValidation.isValidRealEmail(cleanEmail)) { "invalid_email" }
        require(rawPassword.isNotEmpty()) { "invalid_password" }

        if (firebaseAuth.currentUser != null) {
            runCatching { firebaseAuth.signOut() }
        }

        val firebaseUser = firebaseAuth.signInWithEmailAndPassword(cleanEmail, rawPassword).await().user
            ?: return null

        val cloudUser = getUser(firebaseUser.uid)
        val fallbackUname = InputValidation.normalizeUsername(
            cloudUser?.username ?: cleanEmail.substringBefore('@')
        ).let { if (InputValidation.isValidUsername(it)) it else "user_${firebaseUser.uid.take(6).lowercase()}" }

        val resolvedUser = cloudUser ?: reserveUsernameAndWriteProfile(
            firestore = firestore,
            uid = firebaseUser.uid,
            uname = fallbackUname,
            profile = UserProfile(
                username = fallbackUname,
                displayName = fallbackUname,
                avatarEmoji = "",
                avatarColorArgb = 0xFF42A5F5,
                createdAtMs = System.currentTimeMillis()
            ),
            avatarBase64 = ""
        )

        val localProfile = reconstructLocalProfileFromCloud(context, resolvedUser, rawPassword)
        runCatching { ForumRepository(firestore, firebaseAuth).ensureMembership() }
        _authRevision.update { it + 1 }
        return localProfile
    }

    suspend fun onLocalSignIn(
        context: Context,
        profile: UserProfile,
        rawPassword: String
    ): ChatUser? {
        val firebaseAuth = auth() ?: return null
        val firestore = db() ?: return null
        val uname = InputValidation.normalizeUsername(profile.username)
        if (!InputValidation.isValidUsername(uname) || rawPassword.isEmpty()) return null

        val avatarB64 = resolveAvatarBase64(context, profile)
        val bannerB64 = resolveBannerBase64(context, profile)
        val badgeKey = ProfileBadge.resolve(context, profile).key
        val current = firebaseAuth.currentUser
        if (current != null) {
            val currentDoc = getUser(current.uid)
            if (currentDoc != null && currentDoc.username == uname) {
                val synced = reserveUsernameAndWriteProfile(firestore, current.uid, uname, profile, avatarB64, bannerB64, badgeKey)
                _authRevision.update { it + 1 }
                return synced
            }
            if (current.email.equals(syntheticEmail(uname), ignoreCase = true)) {
                val synced = reserveUsernameAndWriteProfile(firestore, current.uid, uname, profile, avatarB64, bannerB64, badgeKey)
                _authRevision.update { it + 1 }
                return synced
            }
        }

        // Supporto retrocompatibile per account esistenti username@cameraxp.app e account emulatore
        val email = syntheticEmail(uname)
        val derivedPass = deriveLegacyPassword(uname, rawPassword)
        if (current != null) {
            runCatching { firebaseAuth.signOut() }
        }

        val firebaseUser = try {
            firebaseAuth.signInWithEmailAndPassword(email, derivedPass).await().user
        } catch (e: Exception) {
            val isMissing = e is FirebaseAuthInvalidUserException || e is FirebaseAuthInvalidCredentialsException
            if (!isMissing) {
                if (current != null) _authRevision.update { it + 1 }
                throw e
            }
            val nameTaken = runCatching {
                firestore.collection("usernames").document(uname).get().await().exists()
            }.getOrDefault(false)
            if (nameTaken) {
                if (current != null) _authRevision.update { it + 1 }
                return null
            }
            if (!UserProfiles.isRunningInEmulator()) {   // account nuovi solo con email reale
                if (current != null) _authRevision.update { it + 1 }
                return null
            }
            runCatching {
                firebaseAuth.createUserWithEmailAndPassword(email, derivedPass).await().user
            }.getOrNull()
        }

        if (firebaseUser == null) {
            if (current != null) _authRevision.update { it + 1 }
            return null
        }

        val chatUser = reserveUsernameAndWriteProfile(firestore, firebaseUser.uid, uname, profile, avatarB64, bannerB64, badgeKey)
        runCatching { ForumRepository(firestore, firebaseAuth).ensureMembership() }
        _authRevision.update { it + 1 }
        return chatUser
    }

    suspend fun linkRealEmail(
        username: String,
        newRealEmail: String,
        currentRawPassword: String
    ): Result<Unit> = runCatching {
        val firebaseAuth = auth() ?: throw IllegalStateException("firebase_not_configured")
        val user = firebaseAuth.currentUser ?: throw IllegalStateException("not_signed_in")
        val cleanEmail = InputValidation.normalizeEmail(newRealEmail)
        require(InputValidation.isValidRealEmail(cleanEmail)) { "invalid_email" }
        require(currentRawPassword.isNotEmpty()) { "invalid_password" }

        val currentAuthEmail = user.email ?: syntheticEmail(username)
        val reauthSecrets = if (InputValidation.isLegacySyntheticEmail(currentAuthEmail)) {
            listOf(deriveLegacyPassword(username, currentRawPassword), currentRawPassword)
        } else {
            listOf(currentRawPassword)
        }

        var reauthOk = false
        var lastError: Throwable? = null
        for (secret in reauthSecrets) {
            try {
                user.reauthenticate(EmailAuthProvider.getCredential(currentAuthEmail, secret)).await()
                reauthOk = true
                break
            } catch (t: Throwable) {
                lastError = t
            }
        }
        if (!reauthOk) throw (lastError ?: IllegalStateException("wrong_password"))

        if (InputValidation.isLegacySyntheticEmail(currentAuthEmail) &&
            InputValidation.isValidPassword(currentRawPassword, legacyAllowed = false)
        ) {
            runCatching { user.updatePassword(currentRawPassword).await() }
        }

        user.verifyBeforeUpdateEmail(cleanEmail).await()
        _authRevision.update { it + 1 }
        Unit
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> = runCatching {
        val firebaseAuth = auth() ?: throw IllegalStateException("firebase_not_configured")
        val cleanEmail = InputValidation.normalizeEmail(email)
        require(InputValidation.isValidRealEmail(cleanEmail)) { "invalid_email" }
        firebaseAuth.sendPasswordResetEmail(cleanEmail).await()
        Unit
    }

    suspend fun reloadAuthUser(): Boolean = runCatching {
        val user = auth()?.currentUser ?: return@runCatching false
        user.reload().await()
        _authRevision.update { it + 1 }
        true
    }.getOrDefault(false)

    private suspend fun reserveUsernameAndWriteProfile(
        firestore: FirebaseFirestore,
        uid: String,
        uname: String,
        profile: UserProfile,
        avatarBase64: String,
        bannerBase64: String = "",
        badgeKey: String = profile.badge
    ): ChatUser {
        val now = System.currentTimeMillis()
        val userRef = firestore.collection("users").document(uid)
        val usernameRef = firestore.collection("usernames").document(uname)

        val chatUser = ChatUser(
            uid = uid,
            username = uname,
            displayName = InputValidation.sanitizeDisplayName(profile.displayName, uname),
            avatarEmoji = profile.avatarEmoji.take(8),
            avatarColorArgb = profile.avatarColorArgb,
            avatarBase64 = avatarBase64,
            bannerBase64 = bannerBase64,
            bio = InputValidation.sanitizeBio(profile.bio),
            frame = ProfileFrame.fromKey(profile.frame).key,
            badge = badgeKey.take(24),
            createdAtMs = profile.createdAtMs
        )

        val newDisplayKey = displayNameDocId(chatUser.displayName)
        val displayNameRef = firestore.collection("displayNames").document(newDisplayKey)

        firestore.runTransaction { tx ->
            val currentDoc = tx.get(userRef)
            val oldDisplay = currentDoc.getString("displayName").orEmpty()
            val oldDisplayKey = displayNameDocId(oldDisplay)

            val existingName = tx.get(usernameRef)
            val existingOwner = existingName.getString("uid")
            if (existingName.exists() && !existingOwner.isNullOrBlank() && existingOwner != uid) {
                throw IllegalStateException("username_taken")
            }

            val existingDisplay = tx.get(displayNameRef)
            val existingDisplayOwner = existingDisplay.getString("uid")
            if (existingDisplay.exists() && !existingDisplayOwner.isNullOrBlank() && existingDisplayOwner != uid) {
                throw IllegalStateException("display_name_taken")
            }

            if (oldDisplayKey.isNotBlank() && oldDisplayKey != newDisplayKey) {
                val oldDisplayRef = firestore.collection("displayNames").document(oldDisplayKey)
                val oldDisplayDoc = tx.get(oldDisplayRef)
                if (oldDisplayDoc.exists() && oldDisplayDoc.getString("uid") == uid) {
                    tx.delete(oldDisplayRef)
                }
            }

            tx.set(
                usernameRef,
                mapOf(
                    "uid" to uid,
                    "username" to uname,
                    "updatedAtMs" to now
                ),
                SetOptions.merge()
            )
            tx.set(
                displayNameRef,
                mapOf(
                    "uid" to uid,
                    "displayName" to chatUser.displayName,
                    "updatedAtMs" to now
                ),
                SetOptions.merge()
            )
            tx.set(
                userRef,
                mapOf(
                    "uid" to uid,
                    "username" to chatUser.username,
                    "displayName" to chatUser.displayName,
                    "avatarEmoji" to chatUser.avatarEmoji,
                    "avatarColorArgb" to chatUser.avatarColorArgb,
                    "avatarBase64" to chatUser.avatarBase64,
                    "bannerBase64" to chatUser.bannerBase64,
                    "bio" to chatUser.bio,
                    "frame" to chatUser.frame,
                    "badge" to chatUser.badge,
                    "createdAtMs" to chatUser.createdAtMs,
                    "updatedAtMs" to now
                ),
                SetOptions.merge()
            )
        }.await()

        return chatUser
    }

    private fun reconstructLocalProfileFromCloud(
        context: Context,
        cloud: ChatUser,
        rawPassword: String
    ): UserProfile? {
        val existing = UserProfiles.listProfiles(context).firstOrNull { it.username == cloud.username }
        val restoredAvatarFile = if (cloud.avatarBase64.isNotBlank()) {
            runCatching {
                val bytes = Base64.decode(cloud.avatarBase64, Base64.DEFAULT)
                val name = ProfileAssetStore.fileName(cloud.username, "avatar")
                ProfileAssetStore.writeRaw(context, name, ByteArrayInputStream(bytes))
            }.getOrNull()
        } else null

        if (existing != null) {
            UserProfiles.updateProfile(
                context = context,
                username = existing.username,
                displayName = cloud.displayName,
                bio = cloud.bio,
                avatarEmoji = cloud.avatarEmoji,
                avatarColorArgb = cloud.avatarColorArgb
            )
            UserProfiles.updateAppearance(
                context = context,
                username = existing.username,
                avatarFile = restoredAvatarFile,
                frame = cloud.frame
            )
            UserProfiles.setActive(context, existing.username)
            return UserProfiles.getActiveProfile(context)
        }
        val res = UserProfiles.signUp(
            context = context,
            username = cloud.username,
            password = rawPassword,
            displayName = cloud.displayName,
            avatarEmoji = cloud.avatarEmoji,
            avatarColorArgb = cloud.avatarColorArgb,
            avatarPhotoUri = null
        )
        return when (res) {
            is UserProfiles.AuthResult.Success -> {
                UserProfiles.updateProfile(
                    context = context,
                    username = res.profile.username,
                    displayName = cloud.displayName,
                    bio = cloud.bio,
                    avatarEmoji = cloud.avatarEmoji,
                    avatarColorArgb = cloud.avatarColorArgb
                )
                UserProfiles.updateAppearance(
                    context = context,
                    username = res.profile.username,
                    avatarFile = restoredAvatarFile,
                    frame = cloud.frame
                )
                UserProfiles.getActiveProfile(context) ?: res.profile
            }
            is UserProfiles.AuthResult.Error -> {
                UserProfiles.setActive(context, cloud.username)
                UserProfiles.getActiveProfile(context)
            }
        }
    }

    suspend fun syncProfileFields(context: Context, profile: UserProfile): Result<Unit> = runCatching {
        val uid = currentUid() ?: return@runCatching
        val firestore = db() ?: return@runCatching
        val uname = InputValidation.normalizeUsername(profile.username)
        if (!InputValidation.isValidUsername(uname)) return@runCatching
        val cleanDisplay = InputValidation.sanitizeDisplayName(profile.displayName, uname)
        val newKey = displayNameDocId(cleanDisplay)
        val avatarB64 = resolveAvatarBase64(context, profile)
        if (avatarB64.isNotBlank()) {
            when (val mod = ImageModeration.checkBase64(avatarB64)) {
                is ModerationResult.Allowed -> Unit
                is ModerationResult.Blocked -> throw IllegalStateException("content_blocked")
                is ModerationResult.Error -> throw IllegalStateException(mod.reason)
            }
        }
        val bannerB64 = resolveBannerBase64(context, profile)
        val badgeKey = ProfileBadge.resolve(context, profile).key
        val now = System.currentTimeMillis()
        val userRef = firestore.collection("users").document(uid)
        val newNameRef = firestore.collection("displayNames").document(newKey)

        firestore.runTransaction { tx ->
            val currentDoc = tx.get(userRef)
            val oldDisplay = currentDoc.getString("displayName").orEmpty()
            val oldKey = displayNameDocId(oldDisplay)

            val existingNameDoc = tx.get(newNameRef)
            val existingOwner = existingNameDoc.getString("uid")
            if (existingNameDoc.exists() && !existingOwner.isNullOrBlank() && existingOwner != uid) {
                throw IllegalStateException("display_name_taken")
            }

            if (oldKey.isNotBlank() && oldKey != newKey) {
                val oldNameRef = firestore.collection("displayNames").document(oldKey)
                val oldDoc = tx.get(oldNameRef)
                if (oldDoc.exists() && oldDoc.getString("uid") == uid) {
                    tx.delete(oldNameRef)
                }
            }

            tx.set(
                newNameRef,
                mapOf("uid" to uid, "displayName" to cleanDisplay, "updatedAtMs" to now),
                SetOptions.merge()
            )
            tx.set(
                userRef,
                mapOf(
                    "uid" to uid,
                    "username" to uname,
                    "displayName" to cleanDisplay,
                    "avatarEmoji" to profile.avatarEmoji.take(8),
                    "avatarColorArgb" to profile.avatarColorArgb,
                    "avatarBase64" to avatarB64,
                    "bannerBase64" to bannerB64,
                    "bio" to InputValidation.sanitizeBio(profile.bio),
                    "frame" to ProfileFrame.fromKey(profile.frame).key,
                    "badge" to badgeKey,
                    "updatedAtMs" to now
                ),
                SetOptions.merge()
            )
        }.await()
        Unit
    }

    suspend fun syncFollowersCount(count: Int) {
        val uid = currentUid() ?: return
        val firestore = db() ?: return
        val safeCount = count.coerceAtLeast(0)
        runCatching {
            firestore.collection("users").document(uid)
                .update("followersCount", safeCount)
                .await()
        }
    }

    suspend fun getUser(uid: String): ChatUser? {
        if (uid.isBlank()) return null
        val firestore = db() ?: return null
        return runCatching {
            val doc = firestore.collection("users").document(uid).get().await()
            if (doc.exists()) doc.toChatUser() else null
        }.getOrNull()
    }

    suspend fun lookupByUsername(username: String): ChatUser? {
        val clean = InputValidation.normalizeUsername(username)
        if (clean.isBlank()) return null
        val firestore = db() ?: return null
        return runCatching {
            val mapping = firestore.collection("usernames").document(clean).get().await()
            val mappedUid = mapping.getString("uid")
            if (!mappedUid.isNullOrBlank()) {
                return@runCatching getUser(mappedUid)
            }
            val snap = firestore.collection("users")
                .whereEqualTo("username", clean)
                .limit(1)
                .get()
                .await()
            snap.documents.firstOrNull()?.toChatUser()
        }.getOrNull()
    }

    suspend fun searchByUsernamePrefix(prefix: String, limit: Long = 20): List<ChatUser> {
        val clean = InputValidation.normalizeUsername(prefix)
        if (clean.isBlank()) return emptyList()
        val firestore = db() ?: return emptyList()
        val myUid = currentUid()
        return runCatching {
            val snap = firestore.collection("users")
                .whereGreaterThanOrEqualTo("username", clean)
                .whereLessThanOrEqualTo("username", "$clean\uf8ff")
                .limit(limit)
                .get()
                .await()
            snap.documents.mapNotNull { doc ->
                val u = doc.toChatUser()
                if (u != null && u.uid != myUid) u else null
            }
        }.getOrDefault(emptyList())
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            runCatching { auth()?.signOut() }
            ChatSession.clearSessionCaches(context)
            _authRevision.update { it + 1 }
        }
    }

    fun signOutAsync(context: Context) {
        val appCtx = context.applicationContext
        runCatching { auth()?.signOut() }
        _authRevision.update { it + 1 }
        signOutScope.launch {
            ChatSession.clearSessionCaches(appCtx)
        }
    }

    internal fun DocumentSnapshot.toChatUser(): ChatUser? {
        val docUid = getString("uid").orEmpty().ifBlank { id }
        val uname = getString("username").orEmpty()
        if (docUid.isBlank() || uname.isBlank()) return null
        return ChatUser(
            uid = docUid,
            username = uname,
            displayName = getString("displayName").orEmpty().ifBlank { uname },
            avatarEmoji = getString("avatarEmoji").orEmpty(),
            avatarColorArgb = (get("avatarColorArgb") as? Number)?.toLong() ?: 0xFF42A5F5,
            avatarBase64 = getString("avatarBase64").orEmpty(),
            bannerBase64 = getString("bannerBase64").orEmpty(),
            bio = getString("bio").orEmpty(),
            frame = getString("frame").orEmpty().ifBlank { "none" },
            badge = getString("badge").orEmpty().ifBlank { "auto" },
            followersCount = (get("followersCount") as? Number)?.toInt() ?: 0,
            createdAtMs = (get("createdAtMs") as? Number)?.toLong() ?: 0L
        )
    }
}
