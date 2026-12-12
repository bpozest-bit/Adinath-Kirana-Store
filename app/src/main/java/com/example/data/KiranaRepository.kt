package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AdminCredential
import com.example.model.Bill
import com.example.model.BillItem
import com.example.model.CustomerKhata
import com.example.model.Payment
import com.example.model.PaymentMode
import com.example.model.PinAuthRecord
import com.example.model.PortalRole
import com.example.model.Product
import com.example.model.StoreConfig
import com.example.model.UserLink
import com.example.util.FormatUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class KiranaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        createConfiguredFirestore(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val DEFAULT_TEST_ADMIN_MOBILE = "9173207775"
        const val DEFAULT_TEST_ADMIN_PIN = "1234"

        fun createConfiguredFirestore(databaseId: String): FirebaseFirestore {
            val instance = FirebaseFirestore.getInstance(databaseId)
            try {
                instance.firestoreSettings = firestoreSettings {
                    setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                }
            } catch (_: IllegalStateException) {
                // Settings already configured
            }
            return instance
        }
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeStoreConfig(): Flow<StoreConfig?> = flow {
        requireUserId()
        val path = "store_meta/config"
        emitAll(
            db.collection("store_meta").document("config")
                .snapshots()
                .map { it.toObject(StoreConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val uid = auth.currentUser?.uid
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (uid != null) handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeAdminCredential(uid: String): Flow<AdminCredential?> = flow {
        val current = requireUserId()
        check(current == uid) { "UID mismatch" }
        val path = "admins/$uid"
        emitAll(
            db.collection("admins").document(uid)
                .snapshots()
                .map { it.toObject(AdminCredential::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeUserLink(uid: String): Flow<UserLink?> = flow {
        val current = requireUserId()
        check(current == uid) { "UID mismatch" }
        val path = "user_links/$uid"
        emitAll(
            db.collection("user_links").document(uid)
                .snapshots()
                .map { it.toObject(UserLink::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    throw error
                }
        )
    }

    /**
     * Bootstraps default StoreConfig & Owner Admin credentials (9173207775 / PIN 1234)
     * on first launch, and ensures pin_auth/9173207775 exists if store_meta/config was created earlier.
     */
    suspend fun ensureDefaultStoreAndAdminInitialized(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val storeRef = db.collection("store_meta").document("config")
            val storeSnap = storeRef.get().await()
            val ownerPinRef = db.collection("pin_auth").document(DEFAULT_TEST_ADMIN_MOBILE)
            val ownerPinSnap = ownerPinRef.get().await()
            val pinHash = FormatUtils.hashPin(DEFAULT_TEST_ADMIN_MOBILE, DEFAULT_TEST_ADMIN_PIN)

            if (!storeSnap.exists()) {
                val batch = db.batch()
                batch.set(
                    ownerPinRef,
                    mapOf(
                        "mobile" to DEFAULT_TEST_ADMIN_MOBILE,
                        "pinHash" to pinHash,
                        "role" to PortalRole.ADMIN.wireValue,
                        "usingDefaultPin" to true,
                        "createdByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    db.collection("admins").document(uid),
                    mapOf(
                        "uid" to uid,
                        "mobile" to DEFAULT_TEST_ADMIN_MOBILE,
                        "pinHash" to pinHash,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    storeRef,
                    mapOf(
                        "storeName" to "Adinathi Kirana Store",
                        "storeLocation" to "Katisour, Dungarpur (Raj.)",
                        "upiId" to "adinathikirana@upi",
                        "ownerUid" to uid,
                        "ownerMobile" to DEFAULT_TEST_ADMIN_MOBILE,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
            } else if (!ownerPinSnap.exists()) {
                val batch = db.batch()
                batch.set(
                    ownerPinRef,
                    mapOf(
                        "mobile" to DEFAULT_TEST_ADMIN_MOBILE,
                        "pinHash" to pinHash,
                        "role" to PortalRole.ADMIN.wireValue,
                        "usingDefaultPin" to true,
                        "createdByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    storeRef,
                    mapOf(
                        "ownerMobile" to DEFAULT_TEST_ADMIN_MOBILE,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "store_meta/config")
            Result.failure(e)
        }
    }

    /**
     * Single unified Mobile Number + 4-Digit PIN login.
     * Routes to ADMIN or CUSTOMER based on the verified pin_auth record.
     */
    suspend fun loginWithMobileAndPin(mobileRaw: String, pin: String): Result<Pair<PortalRole, String>> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val mobile = FormatUtils.normalizeIndianMobile(mobileRaw)
        if (!FormatUtils.isValidIndianMobile(mobile)) {
            return Result.failure(IllegalArgumentException("Enter a valid 10-digit mobile number"))
        }
        if (pin.length != 4 || !pin.all { it.isDigit() }) {
            return Result.failure(IllegalArgumentException("Enter a valid 4-digit numeric PIN"))
        }
        return try {
            ensureDefaultStoreAndAdminInitialized()

            val pinDoc = db.collection("pin_auth").document(mobile).get().await()
                .toObject(PinAuthRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(
                    IllegalArgumentException("Mobile +91 $mobile is not registered yet. Ask the store owner to add your Khata.")
                )

            val enteredHash = FormatUtils.hashPin(mobile, pin)
            if (enteredHash != pinDoc.pinHash) {
                return Result.failure(IllegalArgumentException("Incorrect 4-digit PIN. Please try again."))
            }

            val role = PortalRole.fromWire(pinDoc.role)
            if (role == PortalRole.ADMIN) {
                val adminRef = db.collection("admins").document(uid)
                val adminSnap = adminRef.get().await()
                if (!adminSnap.exists()) {
                    adminRef.set(
                        mapOf(
                            "uid" to uid,
                            "mobile" to mobile,
                            "pinHash" to enteredHash,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            val linkRef = db.collection("user_links").document(uid)
            val existingLink = linkRef.get().await().exists()
            val displayName = auth.currentUser?.displayName?.take(80)?.ifBlank {
                if (role == PortalRole.ADMIN) "Store Owner" else "Customer"
            } ?: if (role == PortalRole.ADMIN) "Store Owner" else "Customer"

            if (existingLink) {
                linkRef.update(
                    mapOf(
                        "mobile" to mobile,
                        "pinHash" to enteredHash,
                        "role" to role.wireValue,
                        "displayName" to displayName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                linkRef.set(
                    mapOf(
                        "uid" to uid,
                        "mobile" to mobile,
                        "pinHash" to enteredHash,
                        "role" to role.wireValue,
                        "displayName" to displayName,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            if (role == PortalRole.ADMIN) {
                seedDefaultProductsIfEmpty().getOrNull()
            }

            Result.success(role to mobile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "pin_auth/$mobile")
            Result.failure(e)
        }
    }

    /**
     * Allows both Admin and Customer to change their own 4-digit PIN from Settings.
     */
    suspend fun changeMyPin(currentPin: String, newPin: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (currentPin.length != 4 || !currentPin.all { it.isDigit() }) {
            return Result.failure(IllegalArgumentException("Enter your current 4-digit PIN"))
        }
        if (newPin.length != 4 || !newPin.all { it.isDigit() }) {
            return Result.failure(IllegalArgumentException("New PIN must be 4 digits"))
        }
        return try {
            val linkSnap = db.collection("user_links").document(uid).get().await()
            val userLink = linkSnap.toObject(UserLink::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Session link not found"))
            val mobile = userLink.mobile
            val expectedCurrentHash = FormatUtils.hashPin(mobile, currentPin)
            if (expectedCurrentHash != userLink.pinHash) {
                return Result.failure(IllegalArgumentException("Current PIN is incorrect"))
            }

            val newHash = FormatUtils.hashPin(mobile, newPin)
            val batch = db.batch()
            batch.update(
                db.collection("pin_auth").document(mobile),
                mapOf(
                    "pinHash" to newHash,
                    "usingDefaultPin" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("user_links").document(uid),
                mapOf(
                    "pinHash" to newHash,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (PortalRole.fromWire(userLink.role) == PortalRole.ADMIN) {
                batch.update(
                    db.collection("admins").document(uid),
                    mapOf(
                        "pinHash" to newHash,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    db.collection("users").document(mobile),
                    mapOf(
                        "usingDefaultPin" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "pin_auth")
            Result.failure(e)
        }
    }

    /**
     * Admin resets a customer's 4-digit PIN (custom or default last 4 digits of mobile).
     * Returns the plain 4-digit PIN so Admin can share it on WhatsApp immediately.
     */
    suspend fun resetCustomerPin(customerMobileRaw: String, newPinRaw: String?): Result<String> {
        val mobile = FormatUtils.normalizeIndianMobile(customerMobileRaw)
        return try {
            val uid = requireUserId()
            require(FormatUtils.isValidIndianMobile(mobile)) { "Invalid 10-digit mobile" }
            val chosenPin = newPinRaw?.trim()?.takeIf { it.length == 4 && it.all(Char::isDigit) }
                ?: mobile.takeLast(4)
            val usingDefault = chosenPin == mobile.takeLast(4)
            val newHash = FormatUtils.hashPin(mobile, chosenPin)

            val pinRef = db.collection("pin_auth").document(mobile)
            val pinExists = pinRef.get().await().exists()
            val batch = db.batch()
            if (pinExists) {
                batch.update(
                    pinRef,
                    mapOf(
                        "pinHash" to newHash,
                        "usingDefaultPin" to usingDefault,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    pinRef,
                    mapOf(
                        "mobile" to mobile,
                        "pinHash" to newHash,
                        "role" to PortalRole.CUSTOMER.wireValue,
                        "usingDefaultPin" to usingDefault,
                        "createdByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.update(
                db.collection("users").document(mobile),
                mapOf(
                    "usingDefaultPin" to usingDefault,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(chosenPin)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "pin_auth/$mobile")
            Result.failure(e)
        }
    }

    suspend fun updateStoreConfig(upiId: String, ownerMobileRaw: String): Result<Unit> {
        return try {
            requireUserId()
            val mobile = FormatUtils.normalizeIndianMobile(ownerMobileRaw)
            require(FormatUtils.isValidIndianMobile(mobile)) { "Enter a valid 10-digit owner mobile" }
            require(upiId.trim().length in 3..80) { "Enter a valid UPI ID" }
            db.collection("store_meta").document("config").update(
                mapOf(
                    "storeName" to "Adinathi Kirana Store",
                    "storeLocation" to "Katisour, Dungarpur (Raj.)",
                    "upiId" to upiId.trim(),
                    "ownerMobile" to mobile,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "store_meta/config")
            Result.failure(e)
        }
    }

    fun observeProducts(): Flow<List<Product>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("products")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, "products")
                    throw error
                }
        )
    }

    fun observeAllCustomers(): Flow<List<CustomerKhata>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CustomerKhata::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.pendingBalance }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, "users")
                    throw error
                }
        )
    }

    fun observeCustomerByMobile(mobile: String): Flow<CustomerKhata?> = flow {
        val uid = requireUserId()
        val clean = FormatUtils.normalizeIndianMobile(mobile)
        emitAll(
            db.collection("users").document(clean)
                .snapshots()
                .map { it.toObject(CustomerKhata::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.GET, "users/$clean")
                    throw error
                }
        )
    }

    fun observeAllBills(): Flow<List<Bill>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("bills")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Bill::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.billDateMillis }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, "bills")
                    throw error
                }
        )
    }

    fun observeCustomerBills(mobile: String): Flow<List<Bill>> = flow {
        val uid = requireUserId()
        val clean = FormatUtils.normalizeIndianMobile(mobile)
        emitAll(
            db.collection("bills")
                .whereEqualTo("customerMobile", clean)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Bill::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.billDateMillis }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, "bills")
                    throw error
                }
        )
    }

    fun observeAllPayments(): Flow<List<Payment>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("payments")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Payment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.paymentDateMillis }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, "payments")
                    throw error
                }
        )
    }

    fun observeCustomerPayments(mobile: String): Flow<List<Payment>> = flow {
        val uid = requireUserId()
        val clean = FormatUtils.normalizeIndianMobile(mobile)
        emitAll(
            db.collection("payments")
                .whereEqualTo("customerMobile", clean)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Payment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.paymentDateMillis }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, "payments")
                    throw error
                }
        )
    }

    suspend fun seedDefaultProductsIfEmpty(): Result<Unit> {
        return try {
            val uid = requireUserId()
            val snap = db.collection("products").limit(1).get().await()
            if (!snap.isEmpty) return Result.success(Unit)

            val defaults = listOf(
                Triple("Chakki Fresh Atta", "गेहूं आटा", Triple("Atta", "kg", 40.0)) to true,
                Triple("Sharbati Wheat Atta (10kg)", "शरबती आटा 10kg", Triple("Atta", "bag", 420.0)) to false,
                Triple("Toor / Arhar Dal", "तुवर दाल", Triple("Dal", "kg", 155.0)) to true,
                Triple("Moong Mogar Dal", "मूंग मोगर दाल", Triple("Dal", "kg", 125.0)) to true,
                Triple("Chana Dal", "चना दाल", Triple("Dal", "kg", 95.0)) to true,
                Triple("Kachi Ghani Mustard Oil", "सरसों तेल 1L", Triple("Oil", "L", 165.0)) to false,
                Triple("Refined Soybean Oil", "सोयाबीन तेल 1L", Triple("Oil", "L", 138.0)) to false,
                Triple("Desi Cow Ghee", "देशी घी", Triple("Oil", "500ml", 340.0)) to false,
                Triple("Sulphur-Free Sugar", "चीनी / शक्कर", Triple("Sugar", "kg", 46.0)) to true,
                Triple("Desi Jaggery (Gud)", "देसी गुड़", Triple("Sugar", "kg", 58.0)) to true,
                Triple("CTC Assam Tea", "चाय पत्ती", Triple("Tea", "250g", 110.0)) to false,
                Triple("Tata Tea Gold", "टाटा चाय गोल्ड", Triple("Tea", "250g", 145.0)) to false,
                Triple("Haldi (Turmeric) Powder", "हल्दी पाउडर", Triple("Spices", "200g", 68.0)) to false,
                Triple("Mirch (Red Chilli) Powder", "लाल मिर्च पाउडर", Triple("Spices", "200g", 82.0)) to false,
                Triple("Whole Jeera (Cumin)", "जीरा", Triple("Spices", "100g", 55.0)) to true,
                Triple("Iodized Salt", "नमक पैकेट", Triple("Spices", "kg", 26.0)) to false,
                Triple("Parle-G Family Pack", "पारले-जी बिस्कुट", Triple("FMCG", "pkt", 30.0)) to false,
                Triple("Detergent Washing Powder", "सर्फ पाउडर", Triple("FMCG", "kg", 125.0)) to false
            )

            val batch = db.batch()
            defaults.forEachIndexed { idx, (info, loose) ->
                val docId = "prod_seed_${idx + 1}"
                val ref = db.collection("products").document(docId)
                batch.set(
                    ref,
                    mapOf(
                        "name" to info.first,
                        "hindiLabel" to info.second,
                        "category" to info.third.first,
                        "unit" to info.third.second,
                        "price" to info.third.third,
                        "stockQty" to 100.0,
                        "looseItem" to loose,
                        "createdByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "products")
            Result.failure(e)
        }
    }

    suspend fun saveProduct(product: Product): Result<Unit> {
        val isNew = product.id.isBlank()
        val docId = if (isNew) "prod_${UUID.randomUUID().toString().replace("-", "").take(12)}" else product.id
        val path = "products/$docId"
        return try {
            val uid = requireUserId()
            require(product.name.trim().length in 1..80) { "Product name must be 1–80 chars" }
            require(product.price >= 0.0) { "Price cannot be negative" }
            val ref = db.collection("products").document(docId)
            if (isNew) {
                ref.set(
                    mapOf(
                        "name" to product.name.trim(),
                        "hindiLabel" to product.hindiLabel.trim().take(80),
                        "category" to product.category.trim().ifBlank { "FMCG" }.take(40),
                        "unit" to product.unit.trim().ifBlank { "pcs" }.take(20),
                        "price" to product.price,
                        "stockQty" to product.stockQty.coerceAtLeast(0.0),
                        "looseItem" to product.looseItem,
                        "createdByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "name" to product.name.trim(),
                        "hindiLabel" to product.hindiLabel.trim().take(80),
                        "category" to product.category.trim().ifBlank { "FMCG" }.take(40),
                        "unit" to product.unit.trim().ifBlank { "pcs" }.take(20),
                        "price" to product.price,
                        "stockQty" to product.stockQty.coerceAtLeast(0.0),
                        "looseItem" to product.looseItem,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> {
        val path = "products/$productId"
        return try {
            requireUserId()
            require(productId.isNotBlank())
            db.collection("products").document(productId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCustomer(
        name: String,
        mobileRaw: String,
        address: String?,
        customPin: String? = null
    ): Result<Pair<CustomerKhata, String>> {
        val mobile = FormatUtils.normalizeIndianMobile(mobileRaw)
        val path = "users/$mobile"
        return try {
            val uid = requireUserId()
            require(FormatUtils.isValidIndianMobile(mobile)) { "Enter a valid 10-digit mobile number" }
            val cleanName = name.trim().take(80)
            require(cleanName.isNotBlank()) { "Customer name is required" }

            val chosenPin = customPin?.trim()?.takeIf { it.length == 4 && it.all(Char::isDigit) }
                ?: mobile.takeLast(4)
            val usingDefault = chosenPin == mobile.takeLast(4)
            val pinHash = FormatUtils.hashPin(mobile, chosenPin)

            val ref = db.collection("users").document(mobile)
            val existing = ref.get().await()
                .toObject(CustomerKhata::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            if (existing == null) {
                val batch = db.batch()
                val payload = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "mobile" to mobile,
                    "usingDefaultPin" to usingDefault,
                    "totalPurchases" to 0.0,
                    "totalJama" to 0.0,
                    "pendingBalance" to 0.0,
                    "createdByUid" to uid,
                    "lastActivityAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val cleanAddr = address?.trim()?.take(150)?.takeIf { it.isNotEmpty() }
                if (cleanAddr != null) payload["address"] = cleanAddr
                batch.set(ref, payload)
                batch.set(
                    db.collection("pin_auth").document(mobile),
                    mapOf(
                        "mobile" to mobile,
                        "pinHash" to pinHash,
                        "role" to PortalRole.CUSTOMER.wireValue,
                        "usingDefaultPin" to usingDefault,
                        "createdByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
                Result.success(
                    CustomerKhata(
                        id = mobile,
                        name = cleanName,
                        mobile = mobile,
                        address = cleanAddr,
                        usingDefaultPin = usingDefault
                    ) to chosenPin
                )
            } else {
                val updates = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val cleanAddr = address?.trim()?.take(150)?.takeIf { it.isNotEmpty() }
                if (cleanAddr != null) updates["address"] = cleanAddr
                ref.update(updates).await()
                Result.success(existing.copy(name = cleanName, address = cleanAddr ?: existing.address) to chosenPin)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createBillAndSyncKhata(
        customerMobileRaw: String,
        customerNameRaw: String,
        existingCustomer: CustomerKhata?,
        cartItems: List<BillItem>,
        paymentMode: PaymentMode,
        notes: String? = null
    ): Result<Bill> {
        val mobile = FormatUtils.normalizeIndianMobile(customerMobileRaw)
        val billId = "bill_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
        return try {
            val uid = requireUserId()
            require(FormatUtils.isValidIndianMobile(mobile)) { "Enter a valid 10-digit customer mobile" }
            val customerName = customerNameRaw.trim().take(80)
            require(customerName.isNotBlank()) { "Customer name is required" }
            require(cartItems.isNotEmpty() && cartItems.size <= 50) { "Add between 1 and 50 items to bill" }

            val now = System.currentTimeMillis()
            val billNumber = "AKS-${(now / 1000L) % 100000L}"
            val billTotal = Math.round(cartItems.sumOf { it.lineTotal } * 100.0) / 100.0
            val amountPaid = if (paymentMode == PaymentMode.UDHAAR) 0.0 else billTotal
            val previousBalance = existingCustomer?.pendingBalance ?: 0.0
            val closingBalance = if (paymentMode == PaymentMode.UDHAAR) {
                Math.round((previousBalance + billTotal) * 100.0) / 100.0
            } else {
                previousBalance
            }

            val monthKey = FormatUtils.monthKeyFor(now)
            val yearKey = FormatUtils.yearKeyFor(now)

            val itemMaps = cartItems.map { item ->
                mapOf(
                    "productId" to item.productId,
                    "name" to item.name,
                    "unit" to item.unit,
                    "qty" to item.qty,
                    "rate" to item.rate,
                    "lineTotal" to item.lineTotal
                )
            }

            val billPayload = mutableMapOf<String, Any>(
                "billNumber" to billNumber,
                "customerMobile" to mobile,
                "customerName" to customerName,
                "items" to itemMaps,
                "billTotal" to billTotal,
                "paymentMode" to paymentMode.name,
                "amountPaid" to amountPaid,
                "previousBalance" to previousBalance,
                "closingBalance" to closingBalance,
                "billDateMillis" to now,
                "monthKey" to monthKey,
                "yearKey" to yearKey,
                "createdByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            notes?.trim()?.take(200)?.takeIf { it.isNotEmpty() }?.let { billPayload["notes"] = it }

            val batch = db.batch()
            val billRef = db.collection("bills").document(billId)
            batch.set(billRef, billPayload)

            val custRef = db.collection("users").document(mobile)
            if (existingCustomer == null) {
                val defaultPin = mobile.takeLast(4)
                val pinHash = FormatUtils.hashPin(mobile, defaultPin)
                batch.set(
                    custRef,
                    mapOf(
                        "name" to customerName,
                        "mobile" to mobile,
                        "usingDefaultPin" to true,
                        "totalPurchases" to billTotal,
                        "totalJama" to amountPaid,
                        "pendingBalance" to closingBalance,
                        "createdByUid" to uid,
                        "lastActivityAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    db.collection("pin_auth").document(mobile),
                    mapOf(
                        "mobile" to mobile,
                        "pinHash" to pinHash,
                        "role" to PortalRole.CUSTOMER.wireValue,
                        "usingDefaultPin" to true,
                        "createdByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                val updates = mutableMapOf<String, Any>(
                    "name" to customerName,
                    "totalPurchases" to FieldValue.increment(billTotal),
                    "totalJama" to FieldValue.increment(amountPaid),
                    "lastActivityAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (paymentMode == PaymentMode.UDHAAR) {
                    updates["pendingBalance"] = FieldValue.increment(billTotal)
                }
                batch.update(custRef, updates)
            }

            batch.commit().await()

            val createdBill = Bill(
                id = billId,
                billNumber = billNumber,
                customerMobile = mobile,
                customerName = customerName,
                items = cartItems,
                billTotal = billTotal,
                paymentMode = paymentMode.name,
                amountPaid = amountPaid,
                previousBalance = previousBalance,
                closingBalance = closingBalance,
                billDateMillis = now,
                monthKey = monthKey,
                yearKey = yearKey,
                notes = notes,
                createdByUid = uid
            )
            Result.success(createdBill)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "bills/$billId")
            Result.failure(e)
        }
    }

    suspend fun recordJamaPayment(
        customer: CustomerKhata,
        amount: Double,
        paymentMode: PaymentMode,
        notes: String? = null
    ): Result<Payment> {
        val payId = "pay_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
        return try {
            val uid = requireUserId()
            require(amount > 0.0 && amount <= 10_000_000.0) { "Enter a valid Jama amount" }
            require(paymentMode == PaymentMode.CASH || paymentMode == PaymentMode.UPI) {
                "Jama payment must be Cash or UPI"
            }

            val now = System.currentTimeMillis()
            val receiptNumber = "JAMA-${(now / 1000L) % 100000L}"
            val previousBalance = customer.pendingBalance
            val closingBalance = Math.round((previousBalance - amount) * 100.0) / 100.0
            val monthKey = FormatUtils.monthKeyFor(now)
            val yearKey = FormatUtils.yearKeyFor(now)

            val payload = mutableMapOf<String, Any>(
                "receiptNumber" to receiptNumber,
                "customerMobile" to customer.mobile,
                "customerName" to customer.name,
                "amount" to amount,
                "paymentMode" to paymentMode.name,
                "previousBalance" to previousBalance,
                "closingBalance" to closingBalance,
                "paymentDateMillis" to now,
                "monthKey" to monthKey,
                "yearKey" to yearKey,
                "createdByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            notes?.trim()?.take(200)?.takeIf { it.isNotEmpty() }?.let { payload["notes"] = it }

            val batch = db.batch()
            batch.set(db.collection("payments").document(payId), payload)
            batch.update(
                db.collection("users").document(customer.mobile),
                mapOf(
                    "totalJama" to FieldValue.increment(amount),
                    "pendingBalance" to FieldValue.increment(-amount),
                    "lastActivityAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            Result.success(
                Payment(
                    id = payId,
                    receiptNumber = receiptNumber,
                    customerMobile = customer.mobile,
                    customerName = customer.name,
                    amount = amount,
                    paymentMode = paymentMode.name,
                    previousBalance = previousBalance,
                    closingBalance = closingBalance,
                    paymentDateMillis = now,
                    monthKey = monthKey,
                    yearKey = yearKey,
                    notes = notes,
                    createdByUid = uid
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "payments/$payId")
            Result.failure(e)
        }
    }
}
