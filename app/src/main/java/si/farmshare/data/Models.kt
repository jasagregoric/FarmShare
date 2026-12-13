package si.farmshare.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import androidx.annotation.StringRes
import si.farmshare.R
import si.farmshare.util.AppLanguage

enum class Role(@StringRes val labelRes: Int) {
    BUYER(R.string.role_buyer),
    FARMER(R.string.role_farmer);

    companion object {
        fun from(value: String): Role = when (value) {
            FARMER.name, "KMET" -> FARMER
            else -> BUYER
        }
    }
}

data class AppUser(
    @DocumentId val id: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val role: String = Role.BUYER.name
) {
    @get:Exclude
    val roleEnum: Role get() = Role.from(role)

    @get:Exclude
    val isFarmer: Boolean get() = roleEnum == Role.FARMER
}

data class Farm(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val address: String = "",
    val phone: String = "",
    val lat: Double? = null,
    val lng: Double? = null,
    val ratingSum: Long = 0,
    val ratingCount: Long = 0,
    val lastReviewId: String = ""
) {
    @get:Exclude
    val hasLocation: Boolean get() = lat != null && lng != null

    @get:Exclude
    val averageRating: Double get() = if (ratingCount == 0L) 0.0 else ratingSum.toDouble() / ratingCount
}

data class Review(
    @DocumentId val id: String = "",
    val farmId: String = "",
    val buyerId: String = "",
    val buyerName: String = "",
    val productName: String = "",
    val rating: Int = 0,
    val comment: String = "",
    val createdAt: Timestamp? = null
)

data class Product(
    @DocumentId val id: String = "",
    val farmId: String = "",
    val farmName: String = "",
    val name: String = "",
    val description: String = "",
    val category: String = "",
    val unit: String = "kg",
    val price: Double = 0.0,
    val totalQuantity: Double = 0.0,
    val orderedQuantity: Double = 0.0,
    val plannedQuantity: Double? = null,
    val harvested: Boolean = false,
    val harvestDate: Timestamp? = null,
    val imageBase64: String = "",
    val lat: Double? = null,
    val lng: Double? = null,
    val active: Boolean = true,
    val createdAt: Timestamp? = null
) {
    @get:Exclude
    val availableQuantity: Double get() = (totalQuantity - orderedQuantity).coerceAtLeast(0.0)

    @get:Exclude
    val orderedPercent: Int
        get() = if (totalQuantity <= 0) 0 else ((orderedQuantity / totalQuantity) * 100).toInt().coerceIn(0, 100)

    fun normalized(): Product = copy(category = Categories.normalize(category), unit = Units.normalize(unit))
}

enum class OrderStatus(@StringRes val labelRes: Int, val pillColorRes: Int, val textColorRes: Int) {
    PLACED(R.string.status_placed, R.color.warning_container, R.color.warning_text),
    CONFIRMED(R.string.status_confirmed, R.color.primary_container_strong, R.color.on_primary_container),
    REDUCED(R.string.status_reduced, R.color.secondary_container, R.color.secondary_text),
    READY(R.string.status_ready, R.color.success_container, R.color.success_text),
    PICKED_UP(R.string.status_picked_up, R.color.surface_variant, R.color.neutral_text),
    REJECTED(R.string.status_rejected, R.color.danger_container, R.color.danger_text),
    CANCELLED(R.string.status_cancelled, R.color.danger_container, R.color.danger_text);

    val reservesQuantity: Boolean get() = this == PLACED || this == CONFIRMED || this == REDUCED || this == READY

    val isActive: Boolean get() = reservesQuantity

    companion object {
        private val legacy = mapOf(
            "ODDANO" to PLACED,
            "POTRJENO" to CONFIRMED,
            "PRIPRAVLJENO" to READY,
            "PREVZETO" to PICKED_UP,
            "ZAVRNJENO" to REJECTED,
            "PREKLICANO" to CANCELLED
        )

        fun from(value: String): OrderStatus =
            entries.firstOrNull { it.name == value } ?: legacy[value] ?: PLACED
    }
}

data class Order(
    @DocumentId val id: String = "",
    val productId: String = "",
    val productName: String = "",
    val farmId: String = "",
    val farmName: String = "",
    val buyerId: String = "",
    val buyerName: String = "",
    val buyerPhone: String = "",
    val quantity: Double = 0.0,
    val originalQuantity: Double? = null,
    val unit: String = "kg",
    val unitPrice: Double = 0.0,
    val totalPrice: Double = 0.0,
    val pickupDate: Timestamp? = null,
    val note: String = "",
    val farmerMessage: String = "",
    val status: String = OrderStatus.PLACED.name,
    val rating: Int? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val statusEnum: OrderStatus get() = OrderStatus.from(status)

    @get:Exclude
    val canBeRated: Boolean get() = statusEnum == OrderStatus.PICKED_UP && rating == null

    @get:Exclude
    val wasReduced: Boolean get() = originalQuantity != null && originalQuantity > quantity + 1e-9

    fun normalized(): Order = copy(unit = Units.normalize(unit))
}

object Categories {
    val all = listOf("Vegetables", "Fruit", "Grains & flour", "Eggs & dairy", "Meat", "Honey", "Other")

    private val legacy = mapOf(
        "Zelenjava" to "Vegetables",
        "Sadje" to "Fruit",
        "Žita in moka" to "Grains & flour",
        "Jajca in mlečni izdelki" to "Eggs & dairy",
        "Meso" to "Meat",
        "Med" to "Honey",
        "Drugo" to "Other"
    )

    fun normalize(value: String): String = legacy[value] ?: value

    fun label(key: String): String =
        if (AppLanguage.isSlovenian) legacy.entries.firstOrNull { it.value == key }?.key ?: key else key

    fun keyForLabel(label: String): String = all.firstOrNull { label(it) == label } ?: normalize(label)
}

object Units {
    val all = listOf("kg", "pcs", "l", "bunch", "crate")

    private val legacy = mapOf("kos" to "pcs", "šopek" to "bunch", "zaboj" to "crate")

    fun normalize(value: String): String = legacy[value] ?: value

    fun label(key: String): String =
        if (AppLanguage.isSlovenian) legacy.entries.firstOrNull { it.value == key }?.key ?: key else key

    fun keyForLabel(label: String): String = all.firstOrNull { label(it) == label } ?: normalize(label)
}

data class HarvestResult(
    val reservedBefore: Double,
    val harvested: Double,
    val reducedOrders: Int,
    val cancelledOrders: Int,
    val restoredOrders: Int,
    val availableForSale: Double
) {
    val shortfall: Double get() = (reservedBefore - harvested).coerceAtLeast(0.0)
}
