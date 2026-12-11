package si.farmshare.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import androidx.annotation.StringRes
import si.farmshare.R
import si.farmshare.util.AppLanguage

/** The user's role in the app; the stored value is the enum name, the label is translated. */
enum class Role(@StringRes val labelRes: Int) {
    BUYER(R.string.role_buyer),
    FARMER(R.string.role_farmer);

    companion object {
        /** Also understands the old Slovenian values ("KUPEC" / "KMET") already stored in Firestore. */
        fun from(value: String): Role = when (value) {
            FARMER.name, "KMET" -> FARMER
            else -> BUYER
        }
    }
}

/** User – document in the "users" collection, ID = Firebase Auth UID. */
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

/** Farm – document in the "farms" collection, ID = the farmer's UID (each farmer has one farm). */
data class Farm(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val address: String = "",
    val phone: String = "",
    val lat: Double? = null,
    val lng: Double? = null,
    /** Sum and number of all buyer ratings (1–5 stars); updated together with each new review. */
    val ratingSum: Long = 0,
    val ratingCount: Long = 0,
    /** ID of the review that last changed the rating fields (checked by the security rules). */
    val lastReviewId: String = ""
) {
    @get:Exclude
    val hasLocation: Boolean get() = lat != null && lng != null

    @get:Exclude
    val averageRating: Double get() = if (ratingCount == 0L) 0.0 else ratingSum.toDouble() / ratingCount
}

/** A buyer's rating of a farm – collection "reviews", ID = the order ID (one review per order). */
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

/**
 * A product the farmer offers – collection "products".
 * Farm name and location are copied from the farm so the list and the map
 * don't need extra queries.
 *
 * Until [harvested] is true the product is offered as a pre-order and
 * [totalQuantity] is the farmer's planned yield. Once the farmer records the
 * harvest (or publishes a product that is already harvested), [totalQuantity]
 * is the real quantity, [plannedQuantity] keeps the original plan and anything
 * not yet ordered is on sale right away.
 */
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

    /** Translates old Slovenian category/unit values to the English ones. */
    fun normalized(): Product = copy(category = Categories.normalize(category), unit = Units.normalize(unit))
}

/** Order status. */
/**
 * Order status. Shown as a soft "pill": a light container color with dark text
 * of the same hue (contrast ≥ 5:1), never color alone – the label is always written.
 */
enum class OrderStatus(@StringRes val labelRes: Int, val pillColorRes: Int, val textColorRes: Int) {
    PLACED(R.string.status_placed, R.color.warning_container, R.color.warning_text),
    CONFIRMED(R.string.status_confirmed, R.color.primary_container_strong, R.color.on_primary_container),
    /** The harvest was smaller than planned – the quantity was reduced and the buyer has to accept or decline. */
    REDUCED(R.string.status_reduced, R.color.secondary_container, R.color.secondary_text),
    READY(R.string.status_ready, R.color.success_container, R.color.success_text),
    PICKED_UP(R.string.status_picked_up, R.color.surface_variant, R.color.neutral_text),
    REJECTED(R.string.status_rejected, R.color.danger_container, R.color.danger_text),
    CANCELLED(R.string.status_cancelled, R.color.danger_container, R.color.danger_text);

    /** Whether the order still reserves part of the product's quantity. */
    val reservesQuantity: Boolean get() = this == PLACED || this == CONFIRMED || this == REDUCED || this == READY

    val isActive: Boolean get() = reservesQuantity

    companion object {
        /** Old Slovenian status values already stored in Firestore. */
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

/** Order – collection "orders". */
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
    /** Quantity the buyer originally ordered, set when the order was reduced because of a short harvest. */
    val originalQuantity: Double? = null,
    val unit: String = "kg",
    val unitPrice: Double = 0.0,
    val totalPrice: Double = 0.0,
    val pickupDate: Timestamp? = null,
    val note: String = "",
    /** Explanation from the farmer / system, e.g. why the order was reduced. */
    val farmerMessage: String = "",
    val status: String = OrderStatus.PLACED.name,
    /** The buyer's rating of the farm for this order (1–5), once the order has been picked up and rated. */
    val rating: Int? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val statusEnum: OrderStatus get() = OrderStatus.from(status)

    /** The buyer can rate the farm once the order has been picked up. */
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

    /** Name shown to the user; the stored value stays the English key. */
    fun label(key: String): String =
        if (AppLanguage.isSlovenian) legacy.entries.firstOrNull { it.value == key }?.key ?: key else key

    /** The stored key for a name picked in the (translated) dropdown. */
    fun keyForLabel(label: String): String = all.firstOrNull { label(it) == label } ?: normalize(label)
}

object Units {
    val all = listOf("kg", "pcs", "l", "bunch", "crate")

    private val legacy = mapOf("kos" to "pcs", "šopek" to "bunch", "zaboj" to "crate")

    fun normalize(value: String): String = legacy[value] ?: value

    /** Name shown to the user ("pcs" → "kos" in Slovenian); the stored value stays the same. */
    fun label(key: String): String =
        if (AppLanguage.isSlovenian) legacy.entries.firstOrNull { it.value == key }?.key ?: key else key

    fun keyForLabel(label: String): String = all.firstOrNull { label(it) == label } ?: normalize(label)
}

/** Outcome of recording a harvest, shown to the farmer. */
data class HarvestResult(
    val reservedBefore: Double,
    val harvested: Double,
    val reducedOrders: Int,
    val cancelledOrders: Int,
    /** Orders that got (part of) their quantity back because a harvest was corrected upwards. */
    val restoredOrders: Int,
    val availableForSale: Double
) {
    val shortfall: Double get() = (reservedBefore - harvested).coerceAtLeast(0.0)
}
