package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class OddsLabRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun currentEpochDay(): Int =
        (System.currentTimeMillis() / 86_400_000L).toInt()

    private fun userDocRef(uid: String) = db.collection("users").document(uid)
    private fun slipsColRef(uid: String) = userDocRef(uid).collection("slips")
    private fun leaderboardDocRef(uid: String) = db.collection("leaderboard").document(uid)

    suspend fun ensureUserProfile(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val snap = userDocRef(uid).get().await()
            if (!snap.exists()) {
                val rawName = auth.currentUser?.displayName?.trim().orEmpty()
                val handle = rawName.ifBlank { "Predictor" }.take(30)
                val initialProfile = mapOf(
                    "userId" to uid,
                    "displayName" to handle,
                    "virtualBalance" to STARTER_BALANCE,
                    "houseMarginPercent" to DEFAULT_VIG_PERCENT,
                    "totalVolume" to 0.0,
                    "totalPayouts" to 0.0,
                    "houseProfit" to 0.0,
                    "wonCount" to 0,
                    "lostCount" to 0,
                    "currentStreak" to 0,
                    "lastBonusEpochDay" to 0,
                    "bonusStreak" to 0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                val initialBoard = mapOf(
                    "userId" to uid,
                    "handle" to handle,
                    "netProfit" to 0.0,
                    "winRate" to 0.0,
                    "totalSlips" to 0,
                    "currentStreak" to 0,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                val batch = db.batch()
                batch.set(userDocRef(uid), initialProfile)
                batch.set(leaderboardDocRef(uid), initialBoard)
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid"
        emitAll(
            userDocRef(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeSlips(uid: String): Flow<List<PredictionSlip>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid/slips"
        emitAll(
            slipsColRef(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PredictionSlip::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeLeaderboard(): Flow<List<LeaderboardEntry>> = flow {
        val uid = requireUserId()
        val path = "leaderboard"
        emitAll(
            db.collection(path)
                .orderBy("netProfit", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun placeSlip(
        profile: UserProfile,
        selections: List<SlipSelection>,
        stake: Double,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val slipRef = slipsColRef(uid).document()
        return try {
            require(selections.isNotEmpty() && selections.size <= 8) {
                "Select between 1 and 8 legs."
            }
            val safeStake = OddsMath.roundTo2(stake)
            require(safeStake >= 1.0 && safeStake <= 1_000_000.0) {
                "Stake must be between 1 and 1,000,000 PT."
            }
            require(profile.virtualBalance >= safeStake) {
                "Insufficient virtual balance (${OddsMath.formatTokens(profile.virtualBalance)})."
            }

            val vig = profile.houseMarginPercent.coerceIn(0.0, 20.0)
            val math = OddsMath.calculateSlipMath(selections, safeStake, vig)
            val summary = if (selections.size == 1) {
                selections.first().matchTitle.take(120)
            } else {
                "${selections.size}-Leg Parlay · ${selections.first().pickLabel}".take(120)
            }

            val legMaps = selections.map { sel ->
                SlipLeg(
                    matchId = sel.matchId,
                    matchTitle = sel.matchTitle,
                    sport = sel.sport.name,
                    pickLabel = sel.pickLabel,
                    offeredOdds = OddsMath.offeredOddsFromFair(sel.fairProbability, vig),
                    fairProbability = sel.fairProbability,
                ).toMap()
            }

            val slipPayload = mapOf(
                "userId" to uid,
                "matchSummary" to summary,
                "selectionCount" to selections.size,
                "legs" to legMaps,
                "stake" to safeStake,
                "combinedOdds" to math.combinedOdds,
                "combinedFairProb" to math.combinedFairProb,
                "vigPercent" to OddsMath.roundTo2(vig),
                "potentialPayout" to math.potentialPayout,
                "expectedVigProfit" to math.expectedHouseProfit,
                "status" to SlipStatus.ACTIVE.name,
                "actualPayout" to 0.0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            val newBalance = OddsMath.roundTo2((profile.virtualBalance - safeStake).coerceAtLeast(0.0))
            val batch = db.batch()
            batch.set(slipRef, slipPayload)
            batch.update(
                userDocRef(uid),
                mapOf(
                    "virtualBalance" to newBalance,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, slipRef.path)
            Result.failure(e)
        }
    }

    suspend fun resolveSlip(
        profile: UserProfile,
        slip: PredictionSlip,
    ): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val slipPath = "users/$uid/slips/${slip.id}"
        return try {
            require(slip.id.isNotBlank()) { "Invalid slip ID" }
            require(slip.parsedStatus == SlipStatus.ACTIVE) { "This slip is already settled." }

            // Fair unbiased probabilistic resolution using each leg's true pre-vig probability
            val failedLegs = mutableListOf<String>()
            for (leg in slip.legs) {
                val roll = Random.nextDouble()
                if (roll >= leg.fairProbability.coerceIn(0.02, 0.96)) {
                    failedLegs.add(leg.pickLabel)
                }
            }
            val won = failedLegs.isEmpty()
            val payout = if (won) OddsMath.roundTo2(slip.potentialPayout) else 0.0
            val note = if (won) {
                "Simulated Win! All ${slip.selectionCount} pick(s) landed (+${OddsMath.formatTokens(payout)})."
            } else {
                "Simulated Loss — missed: ${failedLegs.take(2).joinToString(", ")}."
            }.take(180)

            val newBalance = OddsMath.roundTo2((profile.virtualBalance + payout).coerceIn(0.0, 100_000_000.0))
            val newVolume = OddsMath.roundTo2(profile.totalVolume + slip.stake)
            val newPayouts = OddsMath.roundTo2(profile.totalPayouts + payout)
            val newHouseProfit = OddsMath.roundTo2(newVolume - newPayouts)
            val newWon = if (won) profile.wonCount + 1 else profile.wonCount
            val newLost = if (won) profile.lostCount else profile.lostCount + 1
            val newStreak = if (won) profile.currentStreak + 1 else 0
            val totalResolved = newWon + newLost
            val winRate = if (totalResolved == 0) 0.0 else OddsMath.roundTo2((newWon.toDouble() / totalResolved) * 100.0)
            val netProfit = OddsMath.roundTo2(newPayouts - newVolume)

            val batch = db.batch()
            batch.update(
                slipsColRef(uid).document(slip.id),
                mapOf(
                    "status" to if (won) SlipStatus.WON.name else SlipStatus.LOST.name,
                    "actualPayout" to payout,
                    "outcomeNote" to note,
                    "settledAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                userDocRef(uid),
                mapOf(
                    "virtualBalance" to newBalance,
                    "totalVolume" to newVolume,
                    "totalPayouts" to newPayouts,
                    "houseProfit" to newHouseProfit,
                    "wonCount" to newWon,
                    "lostCount" to newLost,
                    "currentStreak" to newStreak,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                leaderboardDocRef(uid),
                mapOf(
                    "handle" to profile.displayName.take(30).ifBlank { "Predictor" },
                    "netProfit" to netProfit,
                    "winRate" to winRate,
                    "totalSlips" to totalResolved,
                    "currentStreak" to newStreak,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(won)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, slipPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSlip(slipId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/slips/$slipId"
        return try {
            require(slipId.isNotBlank()) { "Slip ID must not be blank" }
            slipsColRef(uid).document(slipId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateHouseMargin(vigPercent: Double): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val safe = OddsMath.roundTo2(vigPercent.coerceIn(0.0, 20.0))
            userDocRef(uid).update(
                mapOf(
                    "houseMarginPercent" to safe,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun claimDailyBonus(profile: UserProfile): Result<Pair<Int, Int>> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val now = System.currentTimeMillis()
            val today = DailyRewardSchedule.currentEpochDay(now)
            require(DailyRewardSchedule.canClaimToday(profile.lastBonusEpochDay, now)) {
                "Daily bonus already claimed. Next reset in ${DailyRewardSchedule.remainingResetLabel(now)}."
            }
            val tierDay = DailyRewardSchedule.nextClaimTierDay(profile.lastBonusEpochDay, profile.bonusStreak, now)
            val newStreak = DailyRewardSchedule.nextPersistedStreak(profile.lastBonusEpochDay, profile.bonusStreak, now)
            val reward = DailyRewardSchedule.rewardForTierDay(tierDay)
            val newBalance = OddsMath.roundTo2((profile.virtualBalance + reward).coerceAtMost(100_000_000.0))
            userDocRef(uid).update(
                mapOf(
                    "virtualBalance" to newBalance,
                    "lastBonusEpochDay" to today,
                    "bonusStreak" to newStreak,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(tierDay to reward)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun claimLowBalanceRefill(profile: UserProfile): Result<Double> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            require(profile.virtualBalance < DailyRewardSchedule.RESCUE_MAX_BALANCE) {
                "Low-balance refill unlocks below ${OddsMath.formatTokens(DailyRewardSchedule.RESCUE_MAX_BALANCE)}."
            }
            val refill = DailyRewardSchedule.RESCUE_REFILL_AMOUNT
            val newBalance = OddsMath.roundTo2((profile.virtualBalance + refill).coerceAtMost(100_000_000.0))
            userDocRef(uid).update(
                mapOf(
                    "virtualBalance" to newBalance,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(refill)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateHandle(newHandle: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val clean = newHandle.trim().take(30)
            require(clean.isNotEmpty()) { "Handle cannot be empty." }
            val batch = db.batch()
            batch.update(
                userDocRef(uid),
                mapOf("displayName" to clean, "updatedAt" to FieldValue.serverTimestamp()),
            )
            batch.update(
                leaderboardDocRef(uid),
                mapOf("handle" to clean, "updatedAt" to FieldValue.serverTimestamp()),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun resetBankroll(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val batch = db.batch()
            batch.update(
                userDocRef(uid),
                mapOf(
                    "virtualBalance" to STARTER_BALANCE,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    companion object {
        const val STARTER_BALANCE = 1000.0
        const val DAILY_BONUS_TOKENS = 250.0
        const val DEFAULT_VIG_PERCENT = 5.0
    }
}
