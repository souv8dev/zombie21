package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.LobbyPlayerState
import com.example.data.model.MultiplayerLobby
import com.example.data.model.SavedMatch
import com.example.data.model.SurvivorProfile
import com.example.data.model.ZombieMapId
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirebaseRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Debe iniciar sesión con Google para acceder a la nube.")
    }

    fun observeProfile(userId: String): Flow<SurvivorProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Usuario autenticado no coincide." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(SurvivorProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    unwrapAndThrow(error, OperationType.GET, path, uid)
                }
        )
    }

    suspend fun ensureProfile(callsign: String, sensitivity: Double, touchScale: Double, invertY: Boolean, autoSprint: Boolean): Result<SurvivorProfile> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("No autenticado"))
        val path = "users/$uid"
        return try {
            val ref = db.collection("users").document(uid)
            val snap = ref.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(SurvivorProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: SurvivorProfile(id = uid, userId = uid)
                Result.success(existing)
            } else {
                val cleanCallsign = callsign.trim().ifBlank { "Ghost_Survivor" }.take(32)
                val payload = mapOf(
                    "userId" to uid,
                    "callsign" to cleanCallsign,
                    "bestRound" to 0L,
                    "totalKills" to 0L,
                    "matchesPlayed" to 0L,
                    "aimSensitivity" to sensitivity.coerceIn(0.1, 5.0),
                    "touchScale" to touchScale.coerceIn(0.5, 2.0),
                    "invertY" to invertY,
                    "autoSprint" to autoSprint,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
                Result.success(
                    SurvivorProfile(
                        id = uid,
                        userId = uid,
                        callsign = cleanCallsign,
                        aimSensitivity = sensitivity,
                        touchScale = touchScale,
                        invertY = invertY,
                        autoSprint = autoSprint
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileStatsAndSettings(
        roundReached: Long,
        killsDelta: Long,
        matchesDelta: Long,
        aimSensitivity: Double,
        touchScale: Double,
        invertY: Boolean,
        autoSprint: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("No autenticado"))
        val path = "users/$uid"
        return try {
            val ref = db.collection("users").document(uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                ensureProfile(
                    callsign = auth.currentUser?.displayName ?: "Ghost_Survivor",
                    sensitivity = aimSensitivity,
                    touchScale = touchScale,
                    invertY = invertY,
                    autoSprint = autoSprint
                )
            }
            val currentBest = snap.getLong("bestRound") ?: 0L
            val newBest = maxOf(currentBest, roundReached).coerceIn(0L, 9999L)
            val currentKills = snap.getLong("totalKills") ?: 0L
            val newKills = (currentKills + killsDelta).coerceIn(0L, 10_000_000L)
            val currentMatches = snap.getLong("matchesPlayed") ?: 0L
            val newMatches = (currentMatches + matchesDelta).coerceIn(0L, 1_000_000L)

            ref.update(
                mapOf(
                    "bestRound" to newBest,
                    "totalKills" to newKills,
                    "matchesPlayed" to newMatches,
                    "aimSensitivity" to aimSensitivity.coerceIn(0.1, 5.0),
                    "touchScale" to touchScale.coerceIn(0.5, 2.0),
                    "invertY" to invertY,
                    "autoSprint" to autoSprint,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeSavedMatches(userId: String): Flow<List<SavedMatch>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Usuario autenticado no coincide." }
        val path = "users/$uid/savedMatches"
        emitAll(
            db.collection("users").document(uid).collection("savedMatches")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SavedMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status == "active" }
                        .sortedByDescending { it.updatedAt ?: it.createdAt }
                }
                .catch { error ->
                    unwrapAndThrow(error, OperationType.LIST, path, uid)
                }
        )
    }

    suspend fun saveMatchProgress(saveId: String?, match: SavedMatch): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("No autenticado"))
        val cleanId = saveId?.takeIf { it.isNotBlank() } ?: "save_${match.mapId}"
        val path = "users/$uid/savedMatches/$cleanId"
        return try {
            val docRef = db.collection("users").document(uid).collection("savedMatches").document(cleanId)
            val existingSnap = docRef.get().await()
            val updateFields = mapOf(
                "mapId" to ZombieMapId.fromId(match.mapId).id,
                "round" to match.round.coerceIn(1L, 999L),
                "points" to match.points.coerceIn(0L, 9_999_999L),
                "kills" to match.kills.coerceIn(0L, 999_999L),
                "headshots" to match.headshots.coerceIn(0L, 999_999L),
                "health" to match.health.coerceIn(0L, 300L),
                "maxHealth" to match.maxHealth.coerceIn(100L, 300L),
                "primaryWeaponId" to match.primaryWeaponId.ifBlank { "m1911" }.take(40),
                "primaryAmmoInMag" to match.primaryAmmoInMag.coerceIn(0L, 999L),
                "primaryReserveAmmo" to match.primaryReserveAmmo.coerceIn(0L, 9999L),
                "primaryPapped" to match.primaryPapped,
                "secondaryWeaponId" to match.secondaryWeaponId.take(40),
                "secondaryAmmoInMag" to match.secondaryAmmoInMag.coerceIn(0L, 999L),
                "secondaryReserveAmmo" to match.secondaryReserveAmmo.coerceIn(0L, 9999L),
                "secondaryPapped" to match.secondaryPapped,
                "thirdWeaponId" to match.thirdWeaponId.take(40),
                "thirdAmmoInMag" to match.thirdAmmoInMag.coerceIn(0L, 999L),
                "thirdReserveAmmo" to match.thirdReserveAmmo.coerceIn(0L, 9999L),
                "thirdPapped" to match.thirdPapped,
                "activeSlot" to match.activeSlot.coerceIn(0L, 2L),
                "grenades" to match.grenades.coerceIn(0L, 8L),
                "perks" to match.perks.take(8),
                "openedDoors" to match.openedDoors.take(16),
                "powerOn" to match.powerOn,
                "mysteryBoxUses" to match.mysteryBoxUses.coerceIn(0L, 9999L),
                "playerX" to match.playerX.coerceIn(-500.0, 500.0),
                "playerZ" to match.playerZ.coerceIn(-500.0, 500.0),
                "playerYaw" to match.playerYaw.coerceIn(-1000.0, 1000.0),
                "status" to if (match.status == "finished") "finished" else "active",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingSnap.exists() && existingSnap.getString("status") != "finished") {
                docRef.update(updateFields).await()
            } else {
                val createFields = updateFields + mapOf(
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createFields).await()
            }
            Result.success(cleanId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSavedMatch(saveId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("No autenticado"))
        val path = "users/$uid/savedMatches/$saveId"
        return try {
            require(saveId.isNotBlank())
            db.collection("users").document(uid).collection("savedMatches").document(saveId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- ONLINE MULTIPLAYER LOBBIES ---

    fun observeMyLobbies(userId: String): Flow<List<MultiplayerLobby>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "lobbies"
        emitAll(
            db.collection("lobbies")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MultiplayerLobby::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status != "finished" }
                        .sortedByDescending { it.updatedAt ?: it.createdAt }
                }
                .catch { error -> unwrapAndThrow(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeLobby(lobbyId: String): Flow<MultiplayerLobby?> = flow {
        val uid = requireUserId()
        val path = "lobbies/$lobbyId"
        emitAll(
            db.collection("lobbies").document(lobbyId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(MultiplayerLobby::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> unwrapAndThrow(error, OperationType.GET, path, uid) }
        )
    }

    fun observeLobbyPlayers(lobbyId: String): Flow<List<LobbyPlayerState>> = flow {
        val uid = requireUserId()
        val path = "lobbies/$lobbyId/players"
        emitAll(
            db.collection("lobbies").document(lobbyId).collection("players")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LobbyPlayerState::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> unwrapAndThrow(error, OperationType.LIST, path, uid) }
        )
    }

    suspend fun createOnlineLobby(mapId: ZombieMapId, callsign: String): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("No autenticado"))
        val code = "GZ" + (1000..9999).random()
        val path = "lobbies/$code"
        return try {
            val lobbyRef = db.collection("lobbies").document(code)
            lobbyRef.set(
                mapOf(
                    "hostId" to uid,
                    "mapId" to mapId.id,
                    "status" to "waiting",
                    "round" to 1L,
                    "powerOn" to false,
                    "openedDoors" to emptyList<String>(),
                    "memberUids" to listOf(uid),
                    "maxPlayers" to 4L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            lobbyRef.collection("players").document(uid).set(
                mapOf(
                    "playerId" to uid,
                    "lobbyId" to code,
                    "callsign" to callsign.trim().ifBlank { "Ghost_Host" }.take(32),
                    "memberUids" to listOf(uid),
                    "posX" to 0.0,
                    "posY" to 0.0,
                    "posZ" to 6.0,
                    "yaw" to 0.0,
                    "posture" to "stand",
                    "weaponId" to "m1911",
                    "health" to 100L,
                    "points" to 500L,
                    "kills" to 0L,
                    "downed" to false,
                    "ready" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinOnlineLobby(roomCode: String, callsign: String): Result<MultiplayerLobby> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("No autenticado"))
        val cleanCode = roomCode.trim().uppercase()
        val path = "lobbies/$cleanCode"
        return try {
            require(cleanCode.matches(Regex("^[A-Z0-9_\\-]{3,20}$"))) { "Código de sala inválido" }
            val lobbyRef = db.collection("lobbies").document(cleanCode)
            val snap = lobbyRef.get().await()
            if (!snap.exists()) return Result.failure(IllegalStateException("Sala $cleanCode no encontrada"))
            val lobby = snap.toObject(MultiplayerLobby::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Sala inválida"))

            val updatedMembers = if (uid in lobby.memberUids) lobby.memberUids else {
                if (lobby.status != "waiting") return Result.failure(IllegalStateException("La partida ya ha comenzado"))
                if (lobby.memberUids.size >= lobby.maxPlayers) return Result.failure(IllegalStateException("Sala llena (4/4)"))
                val next = lobby.memberUids + uid
                lobbyRef.update(
                    mapOf(
                        "memberUids" to next,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                next
            }

            lobbyRef.collection("players").document(uid).set(
                mapOf(
                    "playerId" to uid,
                    "lobbyId" to cleanCode,
                    "callsign" to callsign.trim().ifBlank { "Survivor" }.take(32),
                    "memberUids" to updatedMembers,
                    "posX" to 1.2,
                    "posY" to 0.0,
                    "posZ" to 6.0,
                    "yaw" to 0.0,
                    "posture" to "stand",
                    "weaponId" to "m1911",
                    "health" to 100L,
                    "points" to 500L,
                    "kills" to 0L,
                    "downed" to false,
                    "ready" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(lobby.copy(memberUids = updatedMembers))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateLobbyMatchState(
        lobbyId: String,
        mapId: ZombieMapId,
        status: String,
        round: Long,
        powerOn: Boolean,
        openedDoors: List<String>
    ): Result<Unit> {
        val path = "lobbies/$lobbyId"
        return try {
            requireUserId()
            db.collection("lobbies").document(lobbyId).update(
                mapOf(
                    "mapId" to mapId.id,
                    "status" to status,
                    "round" to round.coerceIn(1L, 999L),
                    "powerOn" to powerOn,
                    "openedDoors" to openedDoors.take(16),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun pushLocalPlayerState(
        lobbyId: String,
        memberUids: List<String>,
        state: LobbyPlayerState
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("No autenticado"))
        val path = "lobbies/$lobbyId/players/$uid"
        return try {
            val safeMembers = if (uid in memberUids) memberUids else memberUids + uid
            db.collection("lobbies").document(lobbyId).collection("players").document(uid).update(
                mapOf(
                    "callsign" to state.callsign.take(32),
                    "memberUids" to safeMembers.take(4),
                    "posX" to state.posX.coerceIn(-500.0, 500.0),
                    "posY" to state.posY.coerceIn(-50.0, 50.0),
                    "posZ" to state.posZ.coerceIn(-500.0, 500.0),
                    "yaw" to state.yaw.coerceIn(-1000.0, 1000.0),
                    "posture" to state.posture,
                    "weaponId" to state.weaponId.take(40),
                    "health" to state.health.coerceIn(0L, 300L),
                    "points" to state.points.coerceIn(0L, 9_999_999L),
                    "kills" to state.kills.coerceIn(0L, 999_999L),
                    "downed" to state.downed,
                    "ready" to state.ready,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveOrCloseLobby(lobbyId: String, hostId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("No autenticado"))
        val path = "lobbies/$lobbyId"
        return try {
            val lobbyRef = db.collection("lobbies").document(lobbyId)
            if (uid == hostId) {
                lobbyRef.delete().await()
            } else {
                val snap = lobbyRef.get().await()
                val members = (snap.get("memberUids") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                val next = members.filter { it != uid }
                if (next.isNotEmpty()) {
                    lobbyRef.update(
                        mapOf(
                            "memberUids" to next,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                lobbyRef.collection("players").document(uid).delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun unwrapAndThrow(error: Throwable, op: OperationType, path: String, uid: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }
}
