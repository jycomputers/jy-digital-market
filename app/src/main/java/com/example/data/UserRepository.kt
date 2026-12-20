package com.example.data

import android.content.Context
import com.example.R
import com.example.core.FirebaseEnvironment
import com.example.core.MarketplaceConstants
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.ApprovalStatus
import com.example.model.BuyerProfile
import com.example.model.DriverProfile
import com.example.model.SellerProfile
import com.example.model.Storefront
import com.example.model.SubscriptionPlan
import com.example.model.UserAccount
import com.example.model.UserRole
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class UserRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseEnvironment.auth()
) {
    constructor(context: Context) : this(
        FirebaseEnvironment.firestore(context)
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in with Google.")

    fun observeCurrentUser(uid: String): Flow<UserAccount?> {
        val docRef = db.collection("users").document(uid)
        return docRef.snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(fsErr ?: error, OperationType.GET, docRef.path)
                }
                throw error
            }
    }

    fun observeBuyerProfile(uid: String): Flow<BuyerProfile?> =
        db.collection("buyers").document(uid).snapshots()
            .map { if (it.exists()) it.toObject(BuyerProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) else null }

    fun observeSellerProfile(uid: String): Flow<SellerProfile?> =
        db.collection("sellers").document(uid).snapshots()
            .map { if (it.exists()) it.toObject(SellerProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) else null }

    fun observeDriverProfile(uid: String): Flow<DriverProfile?> =
        db.collection("drivers").document(uid).snapshots()
            .map { if (it.exists()) it.toObject(DriverProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) else null }

    fun observeActiveStores(): Flow<List<Storefront>> =
        db.collection("stores")
            .whereEqualTo("active", true)
            .snapshots()
            .map { it.toObjects(Storefront::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeAllUsersForAdmin(): Flow<List<UserAccount>> =
        db.collection("users").snapshots()
            .map { it.toObjects(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeAllSellersForAdmin(): Flow<List<SellerProfile>> =
        db.collection("sellers").snapshots()
            .map { it.toObjects(SellerProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeAllDriversForAdmin(): Flow<List<DriverProfile>> =
        db.collection("drivers").snapshots()
            .map { it.toObjects(DriverProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    suspend fun registerBuyer(
        fullName: String,
        shopName: String,
        phone: String,
        address: String,
        state: String,
        lga: String,
        photoUrl: String?
    ): Result<Unit> = runCatchingFirestore(OperationType.CREATE, "users") {
        val user = auth.currentUser ?: error("Not signed in")
        val uid = user.uid
        val email = user.email.orEmpty()

        val userAccount = UserAccount(
            userId = uid,
            fullName = fullName.trim(),
            email = email,
            phone = phone.trim(),
            role = UserRole.BUYER.name,
            approvalStatus = ApprovalStatus.APPROVED.name,
            shopOrBusinessName = shopName.trim(),
            address = address.trim(),
            state = state.trim(),
            lga = lga.trim(),
            profilePhotoUrl = photoUrl?.takeIf { it.isNotBlank() }
        )
        val buyerProfile = BuyerProfile(
            userId = uid,
            fullName = fullName.trim(),
            shopName = shopName.trim(),
            phone = phone.trim(),
            email = email,
            shopAddress = address.trim(),
            state = state.trim(),
            lga = lga.trim(),
            savedAddresses = listOf("${address.trim()}, ${lga.trim()}, ${state.trim()}"),
            profilePhotoUrl = photoUrl?.takeIf { it.isNotBlank() }
        )
        val batch = db.batch()
        batch.set(db.collection("users").document(uid), userAccount.toCreateMap())
        batch.set(db.collection("buyers").document(uid), buyerProfile.toCreateMap())
        batch.commit().await()
        createWelcomeNotification(uid, UserRole.BUYER.name, "Welcome to ${MarketplaceConstants.APP_BRAND_NAME}", "Your retail buyer account is active. Browse verified wholesalers and compare market prices.")
    }

    suspend fun registerSeller(
        fullName: String,
        businessName: String,
        phone: String,
        storeAddress: String,
        marketLocation: String,
        state: String,
        lga: String,
        businessIdInfo: String,
        profilePhotoUrl: String?,
        storePhotoUrl: String?
    ): Result<Unit> = runCatchingFirestore(OperationType.CREATE, "sellers") {
        val user = auth.currentUser ?: error("Not signed in")
        val uid = user.uid
        val email = user.email.orEmpty()

        val userAccount = UserAccount(
            userId = uid,
            fullName = fullName.trim(),
            email = email,
            phone = phone.trim(),
            role = UserRole.SELLER.name,
            approvalStatus = ApprovalStatus.PENDING.name,
            shopOrBusinessName = businessName.trim(),
            address = storeAddress.trim(),
            state = state.trim(),
            lga = lga.trim(),
            profilePhotoUrl = profilePhotoUrl?.takeIf { it.isNotBlank() }
        )
        val sellerProfile = SellerProfile(
            userId = uid,
            fullName = fullName.trim(),
            businessName = businessName.trim(),
            phone = phone.trim(),
            email = email,
            storeAddress = storeAddress.trim(),
            marketLocation = marketLocation.trim(),
            state = state.trim(),
            lga = lga.trim(),
            businessIdInfo = businessIdInfo.trim(),
            profilePhotoUrl = profilePhotoUrl?.takeIf { it.isNotBlank() },
            storePhotoUrl = storePhotoUrl?.takeIf { it.isNotBlank() },
            approvalStatus = ApprovalStatus.PENDING.name,
            subscriptionPlan = SubscriptionPlan.BASIC.name,
            totalSalesNaira = 0.0
        )
        val storefront = Storefront(
            ownerId = uid,
            storeName = businessName.trim(),
            marketLocation = marketLocation.trim(),
            state = state.trim(),
            lga = lga.trim(),
            storePhotoUrl = storePhotoUrl?.takeIf { it.isNotBlank() },
            featured = false,
            active = false,
            subscriptionPlan = SubscriptionPlan.BASIC.name
        )
        val batch = db.batch()
        batch.set(db.collection("users").document(uid), userAccount.toCreateMap())
        batch.set(db.collection("sellers").document(uid), sellerProfile.toCreateMap())
        batch.set(db.collection("stores").document(uid), storefront.toCreateMap())
        batch.commit().await()
        createWelcomeNotification(uid, UserRole.SELLER.name, "Seller Registration Submitted", "Your wholesale store application is pending administrator verification.")
    }

    suspend fun registerDriver(
        fullName: String,
        phone: String,
        residentialAddress: String,
        state: String,
        lga: String,
        vehicleType: String,
        vehiclePlateNumber: String,
        idDocumentInfo: String,
        profilePhotoUrl: String?
    ): Result<Unit> = runCatchingFirestore(OperationType.CREATE, "drivers") {
        val user = auth.currentUser ?: error("Not signed in")
        val uid = user.uid
        val email = user.email.orEmpty()

        val userAccount = UserAccount(
            userId = uid,
            fullName = fullName.trim(),
            email = email,
            phone = phone.trim(),
            role = UserRole.DRIVER.name,
            approvalStatus = ApprovalStatus.PENDING.name,
            shopOrBusinessName = "$vehicleType (${vehiclePlateNumber.trim()})",
            address = residentialAddress.trim(),
            state = state.trim(),
            lga = lga.trim(),
            profilePhotoUrl = profilePhotoUrl?.takeIf { it.isNotBlank() }
        )
        val driverProfile = DriverProfile(
            userId = uid,
            fullName = fullName.trim(),
            phone = phone.trim(),
            email = email,
            residentialAddress = residentialAddress.trim(),
            state = state.trim(),
            lga = lga.trim(),
            vehicleType = vehicleType.trim(),
            vehiclePlateNumber = vehiclePlateNumber.trim().uppercase(),
            idDocumentInfo = idDocumentInfo.trim(),
            profilePhotoUrl = profilePhotoUrl?.takeIf { it.isNotBlank() },
            approvalStatus = ApprovalStatus.PENDING.name,
            available = true,
            completedDeliveries = 0L,
            totalEarningsNaira = 0.0
        )
        val batch = db.batch()
        batch.set(db.collection("users").document(uid), userAccount.toCreateMap())
        batch.set(db.collection("drivers").document(uid), driverProfile.toCreateMap())
        batch.commit().await()
        createWelcomeNotification(uid, UserRole.DRIVER.name, "Driver Registration Submitted", "Your identification and vehicle details are under administrator review.")
    }

    suspend fun bootstrapAdminAccount(): Result<Unit> = runCatchingFirestore(OperationType.CREATE, "users") {
        val user = auth.currentUser ?: error("Not signed in")
        check(AuthRepository.isAuthorizedAdmin(user)) {
            "Unauthorized: Only ${MarketplaceConstants.AUTHORIZED_ADMIN_EMAIL} can initialize Administrator access."
        }
        val uid = user.uid
        val adminAccount = UserAccount(
            userId = uid,
            fullName = user.displayName ?: "JY Platform Administrator",
            email = user.email.orEmpty(),
            phone = "+2348000000000",
            role = UserRole.ADMIN.name,
            approvalStatus = ApprovalStatus.APPROVED.name,
            shopOrBusinessName = MarketplaceConstants.APP_BRAND_NAME,
            address = "Platform Headquarters, Lagos",
            state = "Lagos",
            lga = "Ikeja",
            profilePhotoUrl = user.photoUrl?.toString()
        )
        db.collection("users").document(uid).set(adminAccount.toCreateMap()).await()
    }

    suspend fun updateUserProfile(
        fullName: String,
        phone: String,
        shopOrBusinessName: String,
        address: String,
        state: String,
        lga: String
    ): Result<Unit> = runCatchingFirestore(OperationType.UPDATE, "users") {
        val uid = requireUserId()
        db.collection("users").document(uid).update(
            mapOf(
                "fullName" to fullName.trim(),
                "phone" to phone.trim(),
                "shopOrBusinessName" to shopOrBusinessName.trim(),
                "address" to address.trim(),
                "state" to state.trim(),
                "lga" to lga.trim(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun syncFcmToken(uid: String, token: String): Result<Unit> =
        runCatchingFirestore(OperationType.UPDATE, "users/$uid") {
            val signedInUid = requireUserId()
            require(signedInUid == uid) { "Cannot update FCM token for a different user." }
            val trimmed = token.trim()
            require(trimmed.isNotEmpty() && trimmed.length <= 400) { "Invalid FCM token length." }
            db.collection("users").document(uid).update(
                mapOf(
                    "fcmToken" to trimmed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun addBuyerAddress(newAddress: String, currentAddresses: List<String>): Result<Unit> =
        runCatchingFirestore(OperationType.UPDATE, "buyers") {
            val uid = requireUserId()
            val updated = (listOf(newAddress.trim()) + currentAddresses).distinct().take(10)
            db.collection("buyers").document(uid).update(
                mapOf(
                    "savedAddresses" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun toggleDriverAvailability(available: Boolean): Result<Unit> =
        runCatchingFirestore(OperationType.UPDATE, "drivers") {
            val uid = requireUserId()
            db.collection("drivers").document(uid).update(
                mapOf(
                    "available" to available,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun updateStoreDetails(storeName: String, marketLocation: String, storeAddress: String, state: String, lga: String): Result<Unit> =
        runCatchingFirestore(OperationType.UPDATE, "stores") {
            val uid = requireUserId()
            val batch = db.batch()
            batch.update(
                db.collection("sellers").document(uid),
                mapOf(
                    "businessName" to storeName.trim(),
                    "marketLocation" to marketLocation.trim(),
                    "storeAddress" to storeAddress.trim(),
                    "state" to state.trim(),
                    "lga" to lga.trim(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("stores").document(uid),
                mapOf(
                    "storeName" to storeName.trim(),
                    "marketLocation" to marketLocation.trim(),
                    "state" to state.trim(),
                    "lga" to lga.trim(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
        }

    suspend fun adminUpdateApprovalStatus(
        targetUserId: String,
        role: UserRole,
        newStatus: ApprovalStatus,
        reason: String
    ): Result<Unit> = runCatchingFirestore(OperationType.UPDATE, "users/$targetUserId") {
        val admin = auth.currentUser ?: error("Not signed in")
        check(AuthRepository.isAuthorizedAdmin(admin)) { "Admin access required." }
        val batch = db.batch()
        batch.update(
            db.collection("users").document(targetUserId),
            mapOf("approvalStatus" to newStatus.name, "updatedAt" to FieldValue.serverTimestamp())
        )
        when (role) {
            UserRole.SELLER -> {
                batch.update(
                    db.collection("sellers").document(targetUserId),
                    mapOf("approvalStatus" to newStatus.name, "updatedAt" to FieldValue.serverTimestamp())
                )
                batch.update(
                    db.collection("stores").document(targetUserId),
                    mapOf("active" to (newStatus == ApprovalStatus.APPROVED), "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            UserRole.DRIVER -> {
                batch.update(
                    db.collection("drivers").document(targetUserId),
                    mapOf("approvalStatus" to newStatus.name, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            else -> {}
        }
        val logRef = db.collection("audit_logs").document()
        batch.set(
            logRef,
            mapOf(
                "actorId" to admin.uid,
                "actorEmail" to admin.email.orEmpty(),
                "action" to "UPDATE_USER_STATUS_${newStatus.name}",
                "targetCollection" to "users",
                "targetId" to targetUserId,
                "details" to "Role ${role.name} set to ${newStatus.name}. $reason",
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        val notifRef = db.collection("notifications").document()
        batch.set(
            notifRef,
            mapOf(
                "recipientId" to targetUserId,
                "targetRole" to role.name,
                "title" to "Account Status Updated: ${newStatus.name}",
                "body" to "Your ${role.name.lowercase()} account status is now ${newStatus.name}. $reason",
                "type" to "ACCOUNT_STATUS",
                "referenceId" to targetUserId,
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
    }

    private suspend fun createWelcomeNotification(uid: String, role: String, title: String, body: String) {
        try {
            db.collection("notifications").document().set(
                mapOf(
                    "recipientId" to uid,
                    "targetRole" to role,
                    "title" to title,
                    "body" to body,
                    "type" to "REGISTRATION",
                    "referenceId" to uid,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Non-fatal welcome notification
        }
    }

    private suspend inline fun <T> runCatchingFirestore(
        op: OperationType,
        path: String,
        block: () -> T
    ): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, op, path)
        Result.failure(e)
    }
}
