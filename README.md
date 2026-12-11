# FarmShare – Android app

A mobile app for pre-ordering local farm produce (seminar project for the course Electronic and Mobile Business).

- **Language and UI:** Kotlin + XML layouts (ViewBinding), Material Design 3
- **Backend:** Firebase Authentication (email sign-in) + Cloud Firestore (database)
- **Map:** OpenStreetMap (osmdroid), no API key needed
- **Min. Android:** 8.0 (API 26)

---

## 1. Firebase setup (once, ~10 minutes)

Without this step the project **won't build**, because the `google-services.json` file is missing.

1. Go to <https://console.firebase.google.com> → **Add project** → name it e.g. `FarmShare` (you can turn off Google Analytics).
2. In the project, click the **Android** icon (Add app):
   - **Android package name:** `si.farmshare` (must be exactly this)
   - click **Register app** and download **`google-services.json`**
   - copy the file into the **`FarmShare/app/`** folder (next to `build.gradle.kts`)
   - skip the remaining wizard steps (adding the SDK), they are already done.
3. **Authentication** → Get started → **Sign-in method** → enable **Email/Password**.
4. **Firestore Database** → Create database → choose a location (e.g. `eur3`) → start in **production mode**.
5. Firestore → **Rules** tab → replace the content with the [`firestore.rules`](firestore.rules) file from this project → **Publish**.

All of this works on the free **Spark** plan, no card required.

> **Updating an existing project:** publish the new `firestore.rules` again – recording a harvest and
> rating farms only work with the current rules. Data saved by the earlier Slovenian version
> (roles, statuses, categories, units) is still read correctly.

## 2. Running in Android Studio

1. **File → Open** → select the `FarmShare` folder.
2. Wait for Gradle to sync (the first time takes a few minutes). If Android Studio suggests updating the Android Gradle Plugin, you can accept.
3. Run on an emulator or a phone (▶ Run).

**Emulator:** use an image **with Google Play** (for location). Set the emulator's location in `⋮ Extended controls → Location`. The emulator camera shows a virtual scene, which is enough for testing.

## 3. Testing the whole flow

Easiest with two devices (e.g. a phone and an emulator), or by logging out and in on one device:

1. Register a **farmer** → **Farm** tab: fill in the details and set the location (*Current location* or *From address*) → Save.
2. **Products** tab → *Add product* → take a photo, enter the price, total quantity and harvest date → Publish.
3. Register a **buyer** → the product is on the **Browse** tab and the farm on the **Map** → open the product → place a pre-order.
4. The farmer gets a **notification** "New order" → confirms it on the **Orders** tab → the buyer gets a notification about the status change.
5. The farmer then marks it *Ready* → *Picked up*. The available quantity updates live on both sides.

### Smaller harvest than planned

1. The farmer planned e.g. **2000 kg**, and buyers pre-ordered all of it.
2. After the harvest, the farmer opens the product → **Record harvest** → enters the actual quantity, e.g. **1800 kg**.
3. The missing 200 kg is taken from the **most recent orders first**:
   - an order that can be partly fulfilled is reduced and gets the status **Reduced – reply needed**; the buyer
     gets a notification and on the Orders tab chooses **Accept** (the order is confirmed with the smaller quantity)
     or **Decline** (the order is cancelled and that quantity goes back on sale),
   - an order with nothing left for it is **Rejected** with an explanation.
4. If the harvest is bigger than the orders, the surplus is immediately **available for sale**.

If the farmer made a mistake, **Correct harvest** sets the right quantity: with less, more orders are cut
(newest first); with more, the orders that were cut get their quantity back first (oldest first) and the rest
is on sale.

### Rating farms

After an order is **Picked up**, the buyer sees **Rate farm** on the order (also under the *Active* filter) and
gives 1–5 stars with an optional comment. One rating per order. The farm's average is shown on the product
list, the product page, the map preview and the farm page, which also has a **Reviews** tab.

### Statistics (farmer)

The **Stats** tab shows the total value of picked-up orders, the number of orders and the average rating, a bar
chart of the order value per month (last 6 months, picked up vs. still open – tap a bar for the values) and the
five most ordered products.

### Selling a product that is already harvested

When adding a product, the farmer can turn on **Already harvested – sell it now**. The quantity is then the
quantity for sale, the date is the harvest date (today or earlier), and buyers see **Available now** and the
**Order now** button instead of a pre-order. After *Record harvest*, a pre-order product behaves the same way.

## 4. Features (as per the project proposal)

| Feature from the proposal | Where in the app |
|---|---|
| Registration and login (farmers and buyers) | `auth/LoginActivity`, `auth/RegisterActivity` |
| Farm profiles | `farmer/FarmProfileFragment` (editing), `buyer/FarmActivity` (buyer view) |
| Publishing products with photos, prices, quantities | `farmer/EditProductActivity`: **phone camera** or gallery |
| Recording the actual harvest, selling harvested products | `farmer/EditProductActivity` (*Record harvest*, *Already harvested*), `data/Repo.recordHarvest` |
| Browsing and searching products | `buyer/BrowseFragment`: search, categories, sort by distance (**GPS**) |
| Map of nearby farms | `buyer/MapFragment`: CARTO/OpenStreetMap basemap, farm pins with a preview card, category filter, user location |
| Farm ratings and reviews | `ui/OrdersFragment` (rating dialog), `buyer/FarmActivity` (Reviews tab), `data/Repo.submitReview` |
| Farmer statistics | `farmer/StatsFragment`, `ui/MonthlyBarChartView` (bar chart drawn on a Canvas) |
| Placing and managing orders | `buyer/ProductDetailActivity` (transaction that prevents overselling), `ui/OrdersFragment` |
| Tracking order status | `ui/OrdersFragment` + **phone notifications** (`util/Notifications.kt`) |
| Overview of ordered and available quantities | progress bar on each product, demand summary for the farmer (`farmer/FarmerProductsFragment`) |

Phone features used: **camera**, **GPS/location**, **map**, **notifications**, **calling** the farmer or buyer, **directions** to the farm (opens Google Maps).

Order statuses: `Placed → Confirmed → Ready for pickup → Picked up`, or `Rejected` (farmer) / `Cancelled` (buyer).
With a smaller harvest: `→ Reduced – reply needed → Confirmed` (buyer accepts) or `→ Cancelled` (buyer declines).
When an order is rejected or cancelled, its quantity goes back to the available quantity.

## 5. Project structure

```
app/src/main/java/si/farmshare/
├── FarmShareApp.kt          app startup (notification channel, map settings)
├── MainActivity.kt          bottom navigation, tabs depending on the role
├── data/
│   ├── Models.kt            AppUser, Farm, Product, Order, OrderStatus, categories
│   └── Repo.kt              ALL communication with Firebase (login, reads, writes, transactions)
├── auth/                    login, registration
├── buyer/                   browse, map, product details, farm page
├── farmer/                  my products, product editing, farm profile
├── ui/                      shared: order list, profile, list adapters
└── util/                    formatting, images, location, notifications
```

### Data model (Cloud Firestore)

| Collection | Document ID | Main fields |
|---|---|---|
| `users` | user UID | name, email, phone, role (`BUYER`/`FARMER`) |
| `farms` | farmer UID | name, description, address, phone, lat, lng, ratingSum, ratingCount |
| `products` | auto | farmId, farmName, name, category, unit, price, totalQuantity, orderedQuantity, plannedQuantity, harvested, harvestDate, imageBase64, lat, lng, active |
| `orders` | auto | productId, farmId, buyerId, buyerName, quantity, originalQuantity, unitPrice, totalPrice, pickupDate, note, farmerMessage, status, rating, createdAt |
| `reviews` | order ID | farmId, buyerId, buyerName, productName, rating (1–5), comment, createdAt |

## 6. Technical decisions and limitations

- **Images** are stored as a downscaled JPEG (800 px, ~100 KB) in Base64 directly in the Firestore document. Firebase Storage requires the paid Blaze plan for new projects, so we don't use it.
- **Notifications** are shown by the app itself when it detects an order change in Firestore. They work while the app is open or in the background. Notifications with the app fully closed would need Firebase Cloud Messaging and Cloud Functions (Blaze plan). This is a suitable extension to mention in the report.
- **Languages:** Slovenian is the default (`res/values-sl/`), English is in `res/values/`. The language is switched on the login screen or in the profile (`util/AppLanguage.kt`, Android per-app languages; on Android 13+ also in the system settings). Category and unit names are stored in English and only shown translated.
- **Map tiles** come from CARTO (Voyager style, OpenStreetMap data), free for non-commercial use with the attribution shown on the map.
- **Payment** happens on pickup at the farm. The app doesn't include online payment.
- Lists are sorted on the device, so Firestore doesn't need extra indexes.

## 7. Division of work (suggestion)

- **Buyer:** `buyer/*`, `ui/OrdersFragment` (buyer side), map, location
- **Farmer:** `farmer/*`, camera and images (`util/ImageUtils.kt`), order management, harvest recording
- **Together:** `data/*`, login/registration, notifications, testing the whole flow
