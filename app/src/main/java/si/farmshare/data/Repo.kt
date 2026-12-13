package si.farmshare.data

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import si.farmshare.FarmShareApp
import si.farmshare.R
import si.farmshare.util.Format
import kotlin.math.min

object Repo {

    private const val EPS = 1e-9

    private fun str(id: Int, vararg args: Any): String = FarmShareApp.strings.getString(id, *args)

    private val auth: FirebaseAuth get() = FirebaseAuth.getInstance()
    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()

    private val users get() = db.collection("users")
    private val farms get() = db.collection("farms")
    private val products get() = db.collection("products")
    private val orders get() = db.collection("orders")
    private val reviews get() = db.collection("reviews")

    var currentUser: AppUser? = null
        private set

    val currentUid: String? get() = auth.currentUser?.uid

    suspend fun register(name: String, email: String, password: String, phone: String, role: Role) {
        val result = auth.createUserWithEmailAndPassword(email, password).await()
        val uid = result.user!!.uid
        val user = mapOf(
            "name" to name,
            "email" to email,
            "phone" to phone,
            "role" to role.name
        )
        users.document(uid).set(user).await()
        if (role == Role.FARMER) {
            farms.document(uid).set(mapOf("name" to str(R.string.default_farm_name, name), "phone" to phone)).await()
        }
        currentUser = AppUser(uid, name, email, phone, role.name)
    }

    suspend fun login(email: String, password: String) {
        auth.signInWithEmailAndPassword(email, password).await()
        currentUser = null
    }

    fun logout() {
        auth.signOut()
        currentUser = null
    }

    suspend fun me(forceReload: Boolean = false): AppUser? {
        val uid = currentUid ?: return null
        if (!forceReload && currentUser?.id == uid) return currentUser
        currentUser = users.document(uid).get().await().toObject(AppUser::class.java)
        return currentUser
    }

    suspend fun updateProfile(name: String, phone: String) {
        val uid = currentUid ?: return
        users.document(uid).update(mapOf("name" to name, "phone" to phone)).await()
        currentUser = currentUser?.copy(name = name, phone = phone)
    }

    suspend fun getFarm(farmId: String): Farm? =
        farms.document(farmId).get().await().toObject(Farm::class.java)

    suspend fun saveFarm(farm: Farm) {
        val uid = currentUid ?: return
        val data = mapOf(
            "name" to farm.name,
            "description" to farm.description,
            "address" to farm.address,
            "phone" to farm.phone,
            "lat" to farm.lat,
            "lng" to farm.lng
        )
        farms.document(uid).set(data, SetOptions.merge()).await()

        val myProducts = products.whereEqualTo("farmId", uid).get().await()
        if (!myProducts.isEmpty) {
            val batch = db.batch()
            for (doc in myProducts.documents) {
                batch.update(doc.reference, mapOf("farmName" to farm.name, "lat" to farm.lat, "lng" to farm.lng))
            }
            batch.commit().await()
        }
    }

    fun listenFarm(farmId: String, onChange: (Farm?) -> Unit): ListenerRegistration =
        farms.document(farmId).addSnapshotListener { snap, _ -> onChange(snap?.toObject(Farm::class.java)) }

    fun listenFarms(onChange: (Map<String, Farm>) -> Unit): ListenerRegistration =
        farms.addSnapshotListener { snap, _ ->
            if (snap != null) onChange(snap.documents.mapNotNull { it.toObject(Farm::class.java) }.associateBy { it.id })
        }

    fun listenActiveProducts(onChange: (List<Product>) -> Unit, onError: (Exception) -> Unit): ListenerRegistration =
        products.whereEqualTo("active", true).addSnapshotListener { snap, e ->
            if (e != null) onError(e) else onChange(snap.toProducts())
        }

    fun listenFarmProducts(farmId: String, onChange: (List<Product>) -> Unit, onError: (Exception) -> Unit): ListenerRegistration =
        products.whereEqualTo("farmId", farmId).addSnapshotListener { snap, e ->
            if (e != null) onError(e) else onChange(snap.toProducts().filter { it.active })
        }

    fun listenProduct(productId: String, onChange: (Product?) -> Unit): ListenerRegistration =
        products.document(productId).addSnapshotListener { snap, _ ->
            onChange(snap?.toObject(Product::class.java)?.normalized())
        }

    suspend fun getProduct(productId: String): Product? =
        products.document(productId).get().await().toObject(Product::class.java)?.normalized()

    suspend fun saveProduct(
        productId: String?,
        name: String,
        description: String,
        category: String,
        unit: String,
        price: Double,
        totalQuantity: Double,
        harvestDate: Timestamp,
        imageBase64: String,
        harvested: Boolean? = null
    ) {
        val uid = currentUid ?: throw IllegalStateException(str(R.string.err_not_signed_in))
        val farm = getFarm(uid) ?: Farm(name = currentUser?.name ?: "")
        val data = hashMapOf<String, Any?>(
            "farmId" to uid,
            "farmName" to farm.name,
            "name" to name,
            "description" to description,
            "category" to category,
            "unit" to unit,
            "price" to price,
            "totalQuantity" to totalQuantity,
            "harvestDate" to harvestDate,
            "imageBase64" to imageBase64,
            "lat" to farm.lat,
            "lng" to farm.lng,
            "active" to true
        )
        if (harvested != null) data["harvested"] = harvested
        if (productId == null) {
            data["orderedQuantity"] = 0.0
            data["createdAt"] = FieldValue.serverTimestamp()
            products.add(data).await()
        } else {
            products.document(productId).update(data).await()
        }
    }

    suspend fun hideProduct(productId: String) {
        products.document(productId).update("active", false).await()
    }

    suspend fun recordHarvest(productId: String, harvestedQuantity: Double): HarvestResult {
        val uid = currentUid ?: throw IllegalStateException(str(R.string.err_not_signed_in))
        require(harvestedQuantity >= 0) { str(R.string.err_negative_quantity) }
        val productRef = products.document(productId)

        val orderRefs = orders
            .whereEqualTo("farmId", uid)
            .whereEqualTo("productId", productId)
            .get().await()
            .documents.map { it.reference }

        val transaction = db.runTransaction { tx ->
            val product = tx.get(productRef).toObject(Product::class.java)?.normalized()
                ?: throw IllegalStateException(str(R.string.product_missing))
            if (product.farmId != uid) throw IllegalStateException(str(R.string.err_not_your_product))

            val all = orderRefs.mapNotNull { ref -> tx.get(ref).toObject(Order::class.java)?.let { ref to it.normalized() } }
            val active = all.filter { (_, order) -> order.statusEnum.reservesQuantity }
            val reservedBefore = active.sumOf { it.second.quantity }
            val planned = product.plannedQuantity ?: product.totalQuantity
            val unit = product.unit
            val why = "(planned ${Format.qty(planned, unit)}, harvested ${Format.qty(harvestedQuantity, unit)})"
            fun createdAt(order: Order) = order.createdAt?.toDate()?.time ?: Long.MAX_VALUE

            var reservedAfter = reservedBefore
            var reduced = 0
            var rejected = 0
            var restored = 0

            if (harvestedQuantity < reservedBefore - EPS) {
                var shortfall = reservedBefore - harvestedQuantity
                for ((ref, order) in active.sortedByDescending { createdAt(it.second) }) {
                    if (shortfall <= EPS) break
                    val cut = min(order.quantity, shortfall)
                    shortfall -= cut
                    reservedAfter -= cut
                    val newQuantity = order.quantity - cut
                    val original = order.originalQuantity ?: order.quantity
                    if (newQuantity <= EPS) {
                        tx.update(
                            ref, mapOf(
                                "status" to OrderStatus.REJECTED.name,
                                "quantity" to original,
                                "originalQuantity" to original,
                                "totalPrice" to original * order.unitPrice,
                                "farmerMessage" to "The harvest was smaller than expected $why, " +
                                        "so there is nothing left for this order. Sorry!",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        rejected++
                    } else {
                        tx.update(ref, reducedOrderUpdate(order, newQuantity, original, why))
                        reduced++
                    }
                }
            } else if (harvestedQuantity > reservedBefore + EPS) {
                var surplus = harvestedQuantity - reservedBefore
                val cutOrders = all.filter { (_, o) ->
                    val original = o.originalQuantity ?: return@filter false
                    (o.statusEnum.reservesQuantity && o.quantity < original - EPS) || o.statusEnum == OrderStatus.REJECTED
                }
                for ((ref, order) in cutOrders.sortedBy { createdAt(it.second) }) {
                    if (surplus <= EPS) break
                    val original = order.originalQuantity ?: continue
                    val current = if (order.statusEnum == OrderStatus.REJECTED) 0.0 else order.quantity
                    val add = min(original - current, surplus)
                    surplus -= add
                    reservedAfter += add
                    val newQuantity = current + add
                    if (newQuantity >= original - EPS) {
                        tx.update(
                            ref, mapOf(
                                "status" to (if (order.statusEnum == OrderStatus.READY) OrderStatus.READY else OrderStatus.CONFIRMED).name,
                                "quantity" to original,
                                "originalQuantity" to FieldValue.delete(),
                                "totalPrice" to original * order.unitPrice,
                                "farmerMessage" to "Good news: the farmer corrected the harvest $why and your " +
                                        "full order of ${Format.qty(original, order.unit)} is available again.",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        tx.update(ref, reducedOrderUpdate(order, newQuantity, original, why))
                    }
                    restored++
                }
            }

            reservedAfter = reservedAfter.coerceIn(0.0, harvestedQuantity)
            tx.update(
                productRef, mapOf(
                    "totalQuantity" to harvestedQuantity,
                    "orderedQuantity" to reservedAfter,
                    "plannedQuantity" to planned,
                    "harvested" to true
                )
            )
            HarvestResult(
                reservedBefore = reservedBefore,
                harvested = harvestedQuantity,
                reducedOrders = reduced,
                cancelledOrders = rejected,
                restoredOrders = restored,
                availableForSale = (harvestedQuantity - reservedAfter).coerceAtLeast(0.0)
            )
        }
        return try {
            transaction.await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                throw IllegalStateException(str(R.string.err_rules), e)
            }
            throw e
        }
    }

    private fun reducedOrderUpdate(order: Order, newQuantity: Double, original: Double, why: String): Map<String, Any> = mapOf(
        "quantity" to newQuantity,
        "originalQuantity" to original,
        "totalPrice" to newQuantity * order.unitPrice,
        "status" to OrderStatus.REDUCED.name,
        "farmerMessage" to "The harvest was smaller than expected $why. We can only offer you " +
                "${Format.qty(newQuantity, order.unit)} instead of ${Format.qty(original, order.unit)}. " +
                "Do you still want it?",
        "updatedAt" to FieldValue.serverTimestamp()
    )

    suspend fun submitReview(order: Order, rating: Int, comment: String) {
        val user = me() ?: throw IllegalStateException(str(R.string.err_not_signed_in))
        require(rating in 1..5) { str(R.string.err_rating_range) }
        val orderRef = orders.document(order.id)
        val reviewRef = reviews.document(order.id)
        val farmRef = farms.document(order.farmId)

        val transaction = db.runTransaction { tx ->
            val current = tx.get(orderRef).toObject(Order::class.java)
                ?: throw IllegalStateException(str(R.string.err_order_gone))
            if (current.buyerId != user.id) throw IllegalStateException(str(R.string.err_not_your_order))
            if (current.statusEnum != OrderStatus.PICKED_UP) {
                throw IllegalStateException(str(R.string.err_rate_after_pickup))
            }
            if (current.rating != null || tx.get(reviewRef).exists()) {
                throw IllegalStateException(str(R.string.err_already_rated))
            }
            val farm = tx.get(farmRef).toObject(Farm::class.java)
                ?: throw IllegalStateException(str(R.string.err_farm_gone))

            tx.set(
                reviewRef, mapOf(
                    "farmId" to order.farmId,
                    "buyerId" to user.id,
                    "buyerName" to user.name,
                    "productName" to current.productName,
                    "rating" to rating,
                    "comment" to comment,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            tx.update(
                farmRef, mapOf(
                    "ratingSum" to farm.ratingSum + rating,
                    "ratingCount" to farm.ratingCount + 1,
                    "lastReviewId" to order.id
                )
            )
            tx.update(orderRef, "rating", rating)
        }
        try {
            transaction.await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                throw IllegalStateException(str(R.string.err_rules), e)
            }
            throw e
        }
    }

    fun listenFarmReviews(farmId: String, onChange: (List<Review>) -> Unit, onError: (Exception) -> Unit): ListenerRegistration =
        reviews.whereEqualTo("farmId", farmId).addSnapshotListener { snap, e ->
            if (e != null) onError(e)
            else onChange(snap?.documents?.mapNotNull { it.toObject(Review::class.java) }
                ?.sortedByDescending { it.createdAt } ?: emptyList())
        }

    suspend fun placeOrder(productId: String, quantity: Double, note: String) {
        val user = me() ?: throw IllegalStateException(str(R.string.err_not_signed_in))
        val productRef = products.document(productId)
        val orderRef = orders.document()

        db.runTransaction { tx ->
            val product = tx.get(productRef).toObject(Product::class.java)?.normalized()
                ?: throw IllegalStateException(str(R.string.product_missing))
            if (!product.active) throw IllegalStateException(str(R.string.err_not_on_offer))
            if (quantity > product.availableQuantity + EPS) {
                throw IllegalStateException(str(R.string.err_too_much, Format.qty(product.availableQuantity, product.unit)))
            }
            tx.update(productRef, "orderedQuantity", product.orderedQuantity + quantity)
            tx.set(
                orderRef, mapOf(
                    "productId" to productId,
                    "productName" to product.name,
                    "farmId" to product.farmId,
                    "farmName" to product.farmName,
                    "buyerId" to user.id,
                    "buyerName" to user.name,
                    "buyerPhone" to user.phone,
                    "quantity" to quantity,
                    "unit" to product.unit,
                    "unitPrice" to product.price,
                    "totalPrice" to quantity * product.price,
                    "pickupDate" to product.harvestDate,
                    "note" to note,
                    "status" to OrderStatus.PLACED.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }.await()
    }

    suspend fun updateOrderStatus(orderId: String, newStatus: OrderStatus) {
        val orderRef = orders.document(orderId)
        db.runTransaction { tx ->
            val order = tx.get(orderRef).toObject(Order::class.java)
                ?: throw IllegalStateException(str(R.string.err_order_gone))
            val old = order.statusEnum
            val releases = old.reservesQuantity && !newStatus.reservesQuantity &&
                    newStatus != OrderStatus.PICKED_UP
            if (releases) {
                val productRef = products.document(order.productId)
                val product = tx.get(productRef).toObject(Product::class.java)
                if (product != null) {
                    val newOrdered = (product.orderedQuantity - order.quantity).coerceAtLeast(0.0)
                    tx.update(productRef, "orderedQuantity", newOrdered)
                }
            }
            tx.update(orderRef, mapOf("status" to newStatus.name, "updatedAt" to FieldValue.serverTimestamp()))
        }.await()
    }

    fun listenBuyerOrders(buyerId: String, onChange: (List<Order>) -> Unit, onError: (Exception) -> Unit) =
        orders.whereEqualTo("buyerId", buyerId).addSnapshotListener { snap, e ->
            if (e != null) onError(e) else onChange(snap.toOrders())
        }

    fun listenFarmOrders(farmId: String, onChange: (List<Order>) -> Unit, onError: (Exception) -> Unit) =
        orders.whereEqualTo("farmId", farmId).addSnapshotListener { snap, e ->
            if (e != null) onError(e) else onChange(snap.toOrders())
        }

    fun ordersQueryFor(user: AppUser): Query =
        if (user.isFarmer) orders.whereEqualTo("farmId", user.id)
        else orders.whereEqualTo("buyerId", user.id)

    private fun QuerySnapshot?.toProducts(): List<Product> =
        this?.documents?.mapNotNull { it.toObject(Product::class.java)?.normalized() }
            ?.sortedByDescending { it.createdAt } ?: emptyList()

    private fun QuerySnapshot?.toOrders(): List<Order> =
        this?.documents?.mapNotNull { it.toObject(Order::class.java)?.normalized() }
            ?.sortedByDescending { it.createdAt } ?: emptyList()
}
