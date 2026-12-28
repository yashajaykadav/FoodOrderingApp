# Krishna Foods - Namkeen Ordering App

Krishna Foods is a native Android B2B wholesale ordering application built for a Namkeen manufacturer in Vita. Retailers and shop owners can browse the categorized catalog and place bulk Pay on Delivery orders directly with the manufacturer.

## Features

### Retailer (User)
- **Google Sign-In & Profile Setup:** Authenticate with Google and complete shop name, phone, and delivery address.
- **Bulk Ordering & Cart:** Browse categorized Namkeen catalog with promotional banners, aligned product grid, and persistent local cart.
- **Pay on Delivery Checkout:** Live price/savings summary and order confirmation flow.
- **Order Tracking:** Real-time status updates (`Pending`, `Accepted`, `Delivered`, `Rejected`, `Cancelled`) with order cancellation for pending orders.
- **Enquiries & Feedback:** Send enquiries directly to the manufacturer and submit ratings/reviews.

### Manufacturer (Admin)
- **Dashboard:** Live summary counts (Pending, Delivered, Products) and quick-access grid.
- **Order Management:** Search and filter orders by status, accept/reject (with reason), mark delivered, and trigger push notifications.
- **Inventory & Ads:** Add/edit/remove food items (images uploaded to Cloudinary) and manage home screen promotional banners.
- **Users, Enquiries & Feedback:** Manage user roles (`admin` / `user`), reply to retailer enquiries, and review customer feedback.

## Tech Stack

- **Language & UI:** Kotlin, Android XML, ViewBinding, Material 3 (`Kf.*` design system)
- **Architecture:** MVVM + Repositories + Coroutines / `StateFlow` (`repeatOnLifecycle`)
- **Backend:** Firebase (Authentication with Google Sign-In, Cloud Firestore, Cloud Messaging)
- **Media:** Cloudinary (unsigned upload preset)
- **Notifications:** Separate Node.js/Express service (`Notification_Backend`) calling FCM via Firebase Admin SDK, authenticated with the admin's Firebase ID token

## Project Structure

```text
com.foodordering.krishnafoods
├── admin
│   ├── activity      # AdminMain, Orders, DeliveredOrders, ManageItems, AddItem, ManageAdvertisement, AdminEnquiry, AdminSettings
│   ├── adapter       # Admin RecyclerView adapters
│   ├── fragments     # AdminDashboardFragment, OrderDetailsFragment, FeedbackFragment
│   ├── message       # MyFirebaseMessagingService, NotificationService (Bearer ID token)
│   ├── model         # Admin data models (Order, FoodItem, User, Advertisement, Feedback)
│   ├── repository    # Firestore & Cloudinary repositories
│   ├── ui            # Bottom sheet helpers
│   ├── util          # CloudinaryHelper, UiHelpers (status colors & date formatter), Extension, UserCache
│   └── viewmodel     # Admin ViewModels
├── user
│   ├── activity      # Login, ProfileSetup, Main, OrderConfirmation, OrderSuccess, Profile, EditProfile, UserEnquiry, Feedback, About
│   ├── adapter       # User RecyclerView adapters
│   ├── fragment      # MenuFragment, CartFragment, OrdersFragment, FoodDetailDialogFragment
│   ├── manager       # CartManager, BannerManager
│   ├── repository    # User/Food/Order repositories
│   └── util          # NetworkUtil, ExtensionUtils, ViewExtensions, NavigationUtils, LoadingDialog
└── core
    ├── model         # Shared Enquiry model
    ├── repository    # Shared EnquiryRepository (users/{userId}/enquiries subcollection)
    ├── util          # Edge-to-edge & Firestore query extensions, EndlessScrollListener
    └── viewmodel     # EnquiryCoreViewModel
```

## Design System (`Kf.*`)

UI tokens and reusable Material 3 styles live in `app/src/main/res/values/`:
- **`colors.xml`:** Brand/surface tokens (`brand_primary`, `surface_page`, `surface_card`, `price_accent`) and semantic WCAG-friendly status tokens (`status_pending_*`, `status_accepted_*`, `status_delivered_*`, `status_rejected_*`).
- **`dimens.xml`:** Spacing (`space_2xs`–`space_2xl`), radii (`radius_sm`–`radius_xl`), `touch_target_min` (`48dp`), and `btn_height_primary` (`52dp`).
- **`styles.xml`:** Reusable `Kf.Card`, `Kf.Card.Flat`, `Kf.Toolbar`, `Kf.Button.Primary`, `Kf.Button.Outlined`, `Kf.Button.Text`, `Kf.TextInput`, `Kf.SectionLabel`, `Kf.Title`, `Kf.Body`, and `Kf.Caption`.
- **`res/color/kf_chip_bg.xml` & `kf_chip_text.xml`:** Filter chip state lists.

## Prerequisites & Setup

### 1. Firebase & `google-services.json`
1. Create or open your project in the [Firebase Console](https://console.firebase.google.com/).
2. Enable **Authentication → Google Sign-In**, **Cloud Firestore**, and **Cloud Messaging (FCM)**.
3. Register Android app package `com.foodordering.krishnafoods` (with your SHA-1/SHA-256 fingerprints) and download `google-services.json`.
4. Place it at **`app/google-services.json`** (this file is gitignored and must not be committed).

### 2. Required `gradle.properties` Keys
Ensure these properties are defined in `gradle.properties` (or local `~/.gradle/gradle.properties`):

```properties
CLOUDINARY_CLOUD_NAME=your_cloud_name
CLOUDINARY_API_KEY=your_api_key
CLOUDINARY_UPLOAD_PRESET=your_unsigned_preset
FIREBASE_PROJECT_ID=your_firebase_project_id
DEFAULT_WEB_CLIENT_ID=your_google_web_client_id.apps.googleusercontent.com
```

### 3. Firestore Collections & Composite Indexes
Main collections used by the app:
- `users` (with subcollection `users/{userId}/enquiries`)
- `foods`
- `orders`
- `categories`
- `options` (`liquidCategories`, `solidWeightOptions`, `liquidVolumeOptions`)
- `advertisements`
- `feedback`

Recommended composite indexes:
- **`orders`:** `status` ASC + `orderDate` DESC (used by paginated Delivered Orders)
- **`advertisements`:** `isActive` ASC + `timestamp` ASC (used by home banner query)
- **`enquiries` (collection group):** `timestamp` ASC (used by admin enquiries inbox)

### 4. Notification Backend
Order status push notifications call `NotificationService.kt` → `Notification_Backend`:
- Sends the signed-in admin's Firebase ID token in `Authorization: Bearer <idToken>`.
- The backend verifies the token and `users/{uid}.role == "admin"`, then looks up `orders/{orderId}` → `users/{userId}.fcmToken` server-side.
- Set `FIREBASE_SERVICE_ACCOUNT_JSON` on your Render service before deploying (never commit `service_account.json`).

### 5. Admin Setup
Grant admin access by setting the string field `role` to `"admin"` on the user's Firestore document (`users/{uid}`). New sign-ups default to `role: "user"`.

## Build & Run

```bash
git clone https://github.com/yashajaykadav/FoodOrderingApp.git
cd FoodOrderingApp
# Place app/google-services.json in app/
./gradlew compileDebugKotlin testDebugUnitTest
```

Or open the repository in Android Studio, let Gradle sync, and run on an emulator/device (`minSdk = 24`, `targetSdk = 36`, `compileSdk = 36`).

## Contributing & Contact

Developed for a Namkeen manufacturer in Vita. Open an issue or pull request at https://github.com/yashajaykadav/FoodOrderingApp/issues.
