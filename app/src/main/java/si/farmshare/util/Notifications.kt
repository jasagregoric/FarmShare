package si.farmshare.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.ListenerRegistration
import si.farmshare.MainActivity
import si.farmshare.R
import si.farmshare.data.AppUser
import si.farmshare.data.Order
import si.farmshare.data.OrderStatus
import si.farmshare.data.Repo

object Notifications {

    const val CHANNEL_ORDERS = "orders"

    fun createChannel(context: Context) {
        val strings = AppLanguage.localized(context)
        val channel = NotificationChannel(
            CHANNEL_ORDERS,
            strings.getString(R.string.channel_orders),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = strings.getString(R.string.channel_orders_desc) }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun show(context: Context, id: Int, title: String, text: String) {
        if (!canNotify(context)) return
        val intent = Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_OPEN_ORDERS, true)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pending = PendingIntent.getActivity(
            context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ORDERS)
            .setSmallIcon(R.drawable.ic_eco)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (e: SecurityException) {
            // the user revoked the notification permission
        }
    }
}

/**
 * Listens for order changes in Firestore and shows a notification on the phone:
 *  - farmer: a new order, a cancelled order, or a buyer accepting a reduced order,
 *  - buyer: an order status change (confirmed, ready ...) or an order reduced
 *    because of a smaller harvest (the buyer has to accept or decline it).
 *
 * Works while the app is open or in the background. For notifications when the
 * app is closed, see the README (Firebase Cloud Messaging + Cloud Functions).
 */
class OrderWatcher(private val context: Context, private val user: AppUser) {

    private var registration: ListenerRegistration? = null
    private var firstSnapshot = true

    fun start() {
        if (registration != null) return
        firstSnapshot = true
        registration = Repo.ordersQueryFor(user).addSnapshotListener { snap, e ->
            if (e != null || snap == null) return@addSnapshotListener
            // The first snapshot contains all existing orders – no notifications for those.
            if (firstSnapshot) {
                firstSnapshot = false
                return@addSnapshotListener
            }
            for (change in snap.documentChanges) {
                // Skip changes the user made on this device.
                if (change.document.metadata.hasPendingWrites()) continue
                val order = change.document.toObject(Order::class.java).normalized()
                handle(change.type, order)
            }
        }
    }

    fun stop() {
        registration?.remove()
        registration = null
    }

    private fun handle(type: DocumentChange.Type, order: Order) {
        // Notification texts in the app language (the application context isn't localized on older Androids).
        val context = AppLanguage.localized(context)
        val id = order.id.hashCode()
        val amount = Format.qty(order.quantity, order.unit)
        val status = order.statusEnum
        if (user.isFarmer) {
            when {
                type == DocumentChange.Type.ADDED && status == OrderStatus.PLACED ->
                    Notifications.show(
                        context, id, context.getString(R.string.notif_new_order),
                        "${order.buyerName}: ${order.productName}, $amount"
                    )
                type == DocumentChange.Type.MODIFIED && status == OrderStatus.CANCELLED ->
                    Notifications.show(
                        context, id, context.getString(R.string.notif_order_cancelled),
                        context.getString(R.string.notif_order_cancelled_text, order.buyerName, order.productName, amount)
                    )
                // Only the buyer can move a reduced order to Confirmed.
                type == DocumentChange.Type.MODIFIED && status == OrderStatus.CONFIRMED && order.wasReduced ->
                    Notifications.show(
                        context, id, context.getString(R.string.notif_reduced_accepted),
                        context.getString(R.string.notif_reduced_accepted_text, order.buyerName, amount, order.productName)
                    )
            }
        } else if (type == DocumentChange.Type.MODIFIED && status == OrderStatus.REDUCED) {
            Notifications.show(
                context, id, context.getString(R.string.notif_order_reduced, order.productName),
                context.getString(
                    R.string.notif_order_reduced_text, order.farmName, amount,
                    Format.qty(order.originalQuantity ?: order.quantity, order.unit)
                )
            )
        } else if (type == DocumentChange.Type.MODIFIED && status != OrderStatus.CANCELLED) {
            // The buyer cancels orders themselves, so there is no notification for that.
            Notifications.show(
                context, id, "${order.productName}: ${context.getString(status.labelRes)}",
                "${order.farmName} · $amount"
            )
        }
    }
}
