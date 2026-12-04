package com.aaharnest.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aaharnest.app.data.Address
import com.aaharnest.app.data.FaqItem
import com.aaharnest.app.data.NotificationPreferences
import com.aaharnest.app.data.Order
import com.aaharnest.app.data.OrderStatus
import com.aaharnest.app.data.PaymentMethod
import com.aaharnest.app.data.PersistedStoreState
import com.aaharnest.app.data.UserProfile
import com.aaharnest.app.data.UserRole
import com.aaharnest.app.data.formatInr
import com.aaharnest.app.localization.AppLanguage
import com.aaharnest.app.localization.LocalAppStrings
import com.aaharnest.app.notifications.AaharNestPushManager
import com.aaharnest.app.ui.components.AaharNestLogoMark
import com.aaharnest.app.ui.theme.CharcoalText
import com.aaharnest.app.ui.theme.DangerRed
import com.aaharnest.app.ui.theme.DangerSurface
import com.aaharnest.app.ui.theme.DeepForest
import com.aaharnest.app.ui.theme.GlassSurface
import com.aaharnest.app.ui.theme.GlassVariant
import com.aaharnest.app.ui.theme.HarvestGold
import com.aaharnest.app.ui.theme.MutedSageText
import com.aaharnest.app.ui.theme.PlayfairDisplay
import com.aaharnest.app.ui.theme.PrimaryGreen
import com.aaharnest.app.ui.theme.PureWhite
import com.aaharnest.app.ui.theme.SageSurface
import com.aaharnest.app.ui.theme.SoftSage
import com.aaharnest.app.ui.theme.WarmBorder
import com.aaharnest.app.ui.theme.WarmCream

enum class AccountSubSection {
    DASHBOARD, ORDERS, ADDRESSES, NOTIFICATIONS, SETTINGS, SUPPORT
}

private val aaharNestSupportFaqs = listOf(
    FaqItem(
        question = "How does Build Your Own Box work?",
        answer = "Select eligible staples across Millets, Dals, Flours, and Spices. 3–4 distinct eligible products unlock 5% off, and 5 or more distinct eligible products unlock 10% off the eligible product subtotal (excluding delivery charges)."
    ),
    FaqItem(
        question = "When can I cancel an order?",
        answer = "Orders can be cancelled directly from Track Orders while in Placed or Packed status. Once an order is Shipped or Delivered, cancellation is no longer available."
    ),
    FaqItem(
        question = "What are the delivery charges?",
        answer = "Delivery is free on orders of ₹499 or more after box discounts. A standard ₹49 delivery fee applies on orders below ₹499."
    ),
    FaqItem(
        question = "Which payment methods are supported?",
        answer = "You can pay via Cash on Delivery (COD) or UPI via Razorpay Checkout. Online payment signatures are verified server-side on the AaharNest backend."
    )
)

@Composable
fun AccountScreen(
    storeState: PersistedStoreState,
    initialSubSection: AccountSubSection = AccountSubSection.DASHBOARD,
    onUpdateProfile: (UserProfile) -> Unit,
    onSaveAddress: (Address) -> Unit,
    onDeleteAddress: (String) -> Unit,
    onSetDefaultAddress: (String) -> Unit,
    onCancelOrder: (String) -> Unit,
    onUpdateBackendUrl: (String) -> Unit,
    onTestBackend: (String, (String) -> Unit) -> Unit,
    onSignOutBackend: (allDevices: Boolean) -> Unit,
    onOpenAuth: () -> Unit,
    onOpenBuildBox: () -> Unit,
    onOpenWishlist: () -> Unit,
    onSelectLanguage: (String) -> Unit = {},
    onUpdateNotifications: (NotificationPreferences) -> Unit = {},
    onRequestPushRegistration: () -> Unit = {},
    onOpenOurStory: () -> Unit = {},
    onOpenFarmerStories: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val activeLang = AppLanguage.fromCode(storeState.languageCode)
    var subSection by remember(initialSubSection) { mutableStateOf(initialSubSection) }
    var showEditProfile by remember { mutableStateOf(false) }
    var showAddAddress by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var orderToCancel by remember { mutableStateOf<Order?>(null) }
    var orderFilter by remember { mutableStateOf("All") }
    var faqQuery by remember { mutableStateOf("") }
    var hasNotifPermission by remember {
        mutableStateOf(AaharNestPushManager.hasNotificationPermission(context))
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        onUpdateNotifications(
            storeState.notificationPreferences.copy(
                masterEnabled = granted,
                permissionPrompted = true
            )
        )
        if (granted) {
            onRequestPushRegistration()
        }
    }

    BackHandler(enabled = subSection != AccountSubSection.DASHBOARD) {
        subSection = AccountSubSection.DASHBOARD
    }

    val profile = storeState.profile
    val session = storeState.authSession

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(WarmCream)
            .testTag("account_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (subSection == AccountSubSection.DASHBOARD) {
            // Customer Profile Card with Exact Original AaharNest Logo
            item {
                GlassSurface(
                    variant = GlassVariant.Light,
                    shape = RoundedCornerShape(20.dp),
                    elevation = 4.dp,
                    enableFrostLayer = true
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                AaharNestLogoMark(size = 48.dp)
                                Column {
                                    Text(
                                        text = profile.displayName,
                                        fontFamily = PlayfairDisplay,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 20.sp,
                                        color = CharcoalText
                                    )
                                    Text(
                                        text = profile.email,
                                        fontSize = 12.5.sp,
                                        color = MutedSageText
                                    )
                                    Text(
                                        text = "${profile.mobile} · ${profile.city}",
                                        fontSize = 12.sp,
                                        color = MutedSageText
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showEditProfile = true },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("account_edit_profile_btn")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit personal information", tint = DeepForest)
                            }
                        }

                        HorizontalDivider(color = WarmBorder)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            AccountStatPill(
                                value = storeState.orders.size.toString(),
                                label = "Orders",
                                onClick = { subSection = AccountSubSection.ORDERS },
                                modifier = Modifier.weight(1f)
                            )
                            AccountStatPill(
                                value = storeState.addresses.size.toString(),
                                label = "Addresses",
                                onClick = { subSection = AccountSubSection.ADDRESSES },
                                modifier = Modifier.weight(1f)
                            )
                            AccountStatPill(
                                value = storeState.wishlistSlugs.size.toString(),
                                label = "Wishlist",
                                onClick = onOpenWishlist,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Sign-In prompt when browsing as guest
            if (!session.isSignedIn) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = SageSurface),
                        border = BorderStroke(1.dp, SoftSage),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Sign in to AaharNest",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.5.sp,
                                    color = DeepForest
                                )
                                Text(
                                    text = "Use your web account credentials to sync orders and profile.",
                                    fontSize = 12.sp,
                                    color = MutedSageText
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Button(
                                onClick = onOpenAuth,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = HarvestGold, contentColor = DeepForest),
                                modifier = Modifier.testTag("account_open_auth_btn")
                            ) {
                                Text("Sign In", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            }
                        }
                    }
                }
            }

            // Role-Gated Admin Console (ONLY shown when backend-authenticated role is ADMIN)
            if (session.isSignedIn && session.role == UserRole.ADMIN) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = DeepForest),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_admin_console_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(color = PrimaryGreen, shape = RoundedCornerShape(10.dp), modifier = Modifier.size(42.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = HarvestGold)
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Admin Console (Verified)",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = PureWhite
                                )
                                Text(
                                    text = "Signed in as backend admin (${session.email}). Order status updates sync with FastAPI.",
                                    fontSize = 12.sp,
                                    color = SoftSage
                                )
                            }
                        }
                    }
                }
            }

            // Menu List
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, WarmBorder)
                ) {
                    Column {
                        AccountMenuRow(
                            icon = Icons.Filled.LocalShipping,
                            title = "Track Orders & Order History",
                            subtitle = "${storeState.orders.size} total orders · Cancel Placed/Packed orders",
                            onClick = { subSection = AccountSubSection.ORDERS },
                            tag = "account_menu_orders"
                        )
                        HorizontalDivider(color = WarmBorder)
                        AccountMenuRow(
                            icon = Icons.Filled.LocationOn,
                            title = "Saved Addresses",
                            subtitle = "${storeState.addresses.size} delivery ${if (storeState.addresses.size == 1) "address" else "addresses"}",
                            onClick = { subSection = AccountSubSection.ADDRESSES },
                            tag = "account_menu_addresses"
                        )
                        HorizontalDivider(color = WarmBorder)
                        AccountMenuRow(
                            icon = Icons.Filled.Inventory2,
                            title = "Build Your Own Box",
                            subtitle = "Save 5% on 3+ items · 10% on 5+ eligible staples",
                            onClick = onOpenBuildBox,
                            tag = "account_menu_build_box"
                        )
                        HorizontalDivider(color = WarmBorder)
                        AccountMenuRow(
                            icon = Icons.Filled.Language,
                            title = strings["account.language"],
                            subtitle = "${activeLang.nativeLabel} (${activeLang.englishName})",
                            onClick = { showLanguageDialog = true },
                            tag = "account_menu_language"
                        )
                        HorizontalDivider(color = WarmBorder)
                        AccountMenuRow(
                            icon = Icons.Filled.Notifications,
                            title = strings["notif.title"],
                            subtitle = if (storeState.notificationPreferences.masterEnabled) {
                                strings["notif.offersToggle"]
                            } else {
                                "Muted"
                            },
                            onClick = { subSection = AccountSubSection.NOTIFICATIONS },
                            tag = "account_menu_notifications"
                        )
                        HorizontalDivider(color = WarmBorder)
                        AccountMenuRow(
                            icon = Icons.Filled.AutoStories,
                            title = "${strings["story.navTitle"]} — ${strings["story.headline"]}",
                            subtitle = strings["story.tagline"],
                            onClick = onOpenOurStory,
                            tag = "account_menu_our_story"
                        )
                        HorizontalDivider(color = WarmBorder)
                        AccountMenuRow(
                            icon = Icons.Filled.Agriculture,
                            title = strings["farmers.navTitle"],
                            subtitle = strings["home.odishaEyebrow"],
                            onClick = onOpenFarmerStories,
                            tag = "account_menu_farmer_stories"
                        )
                        HorizontalDivider(color = WarmBorder)
                        AccountMenuRow(
                            icon = Icons.Filled.Settings,
                            title = "Account Settings",
                            subtitle = if (session.isSignedIn) "Connected: ${session.email}" else "Backend sync & sign-in",
                            onClick = { subSection = AccountSubSection.SETTINGS },
                            tag = "account_menu_settings"
                        )
                        HorizontalDivider(color = WarmBorder)
                        AccountMenuRow(
                            icon = Icons.Filled.HelpOutline,
                            title = "Support & FAQs",
                            subtitle = "Delivery, cancellations & pantry assistance",
                            onClick = { subSection = AccountSubSection.SUPPORT },
                            tag = "account_menu_support"
                        )
                    }
                }
            }
        } else {
            // Sub-section Back Header
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = { subSection = AccountSubSection.DASHBOARD },
                        modifier = Modifier.testTag("account_sub_back")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = DeepForest)
                    }
                    Text(
                        text = when (subSection) {
                            AccountSubSection.ORDERS -> strings["account.orders"]
                            AccountSubSection.ADDRESSES -> strings["account.addresses"]
                            AccountSubSection.NOTIFICATIONS -> strings["notif.title"]
                            AccountSubSection.SETTINGS -> "Account Settings"
                            AccountSubSection.SUPPORT -> "Support & FAQs"
                            else -> strings["account.myAccount"]
                        },
                        fontFamily = PlayfairDisplay,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = CharcoalText
                    )
                }
            }

            when (subSection) {
                AccountSubSection.ORDERS -> {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("All", "Placed", "Packed", "Shipped", "Delivered", "Cancelled")) { filter ->
                                val on = orderFilter == filter
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = if (on) DeepForest else PureWhite,
                                    border = BorderStroke(1.dp, if (on) DeepForest else WarmBorder),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(99.dp))
                                        .clickable { orderFilter = filter }
                                ) {
                                    Text(
                                        text = filter,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                                        color = if (on) PureWhite else CharcoalText,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }

                    val filteredOrders = storeState.orders.filter { ord ->
                        orderFilter == "All" || ord.resolvedStatus.label.equals(orderFilter, ignoreCase = true)
                    }

                    if (filteredOrders.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = PureWhite,
                                border = BorderStroke(1.dp, WarmBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(Icons.Filled.ShoppingBag, contentDescription = null, tint = DeepForest, modifier = Modifier.size(34.dp))
                                    Spacer(Modifier.height(10.dp))
                                    Text("No orders yet", fontFamily = PlayfairDisplay, fontWeight = FontWeight.Bold, fontSize = 19.sp, color = CharcoalText)
                                    Text("Orders you place will appear here with live status tracking.", fontSize = 13.sp, color = MutedSageText)
                                }
                            }
                        }
                    } else {
                        items(filteredOrders, key = { it.orderNumber }) { order ->
                            OrderTrackingCard(
                                order = order,
                                onRequestCancel = { orderToCancel = order }
                            )
                        }
                    }
                }

                AccountSubSection.ADDRESSES -> {
                    item {
                        Button(
                            onClick = { showAddAddress = true },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = DeepForest),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("account_add_address_btn")
                        ) {
                            Text("+ Add New Delivery Address", fontWeight = FontWeight.Bold)
                        }
                    }

                    items(storeState.addresses, key = { it.id }) { addr ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = PureWhite),
                            border = BorderStroke(if (addr.isDefault) 1.5.dp else 1.dp, if (addr.isDefault) DeepForest else WarmBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(addr.label, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = CharcoalText)
                                        if (addr.isDefault) {
                                            Surface(color = SageSurface, shape = RoundedCornerShape(6.dp)) {
                                                Text(
                                                    text = "Default",
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = DeepForest,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (storeState.addresses.size > 1) {
                                        IconButton(onClick = { onDeleteAddress(addr.id) }, modifier = Modifier.size(34.dp)) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete address", tint = DangerRed, modifier = Modifier.size(19.dp))
                                        }
                                    }
                                }
                                Text(addr.recipientName, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = CharcoalText)
                                Text(addr.line1, fontSize = 13.sp, color = CharcoalText)
                                Text("${addr.city}, ${addr.state} — ${addr.pincode}", fontSize = 13.sp, color = MutedSageText)
                                Text("Phone: ${addr.phone}", fontSize = 12.sp, color = MutedSageText)
                                if (!addr.isDefault) {
                                    TextButton(
                                        onClick = { onSetDefaultAddress(addr.id) },
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Text("Set as Default", color = DeepForest, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                AccountSubSection.NOTIFICATIONS -> {
                    item {
                        val prefs = storeState.notificationPreferences
                        val firebaseReady = AaharNestPushManager.isFirebaseConfigured(context)
                        GlassSurface(
                            variant = GlassVariant.Light,
                            shape = RoundedCornerShape(18.dp),
                            enableFrostLayer = true,
                            contentPadding = PaddingValues(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                                    Surface(
                                        color = SageSurface,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, SoftSage),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.padding(12.dp)
                                        ) {
                                            Text(
                                                text = strings["notif.permissionTitle"],
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = DeepForest
                                            )
                                            Text(
                                                text = strings["notif.permissionBody"],
                                                fontSize = 12.sp,
                                                color = CharcoalText
                                            )
                                            Button(
                                                onClick = {
                                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = DeepForest, contentColor = PureWhite),
                                                modifier = Modifier.testTag("notif_request_permission_btn")
                                            ) {
                                                Text(strings["notif.allow"], fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                            }
                                        }
                                    }
                                }

                                NotificationPreferenceToggleRow(
                                    label = strings["notif.allToggle"],
                                    checked = prefs.masterEnabled,
                                    onCheckedChange = { enabled ->
                                        onUpdateNotifications(prefs.copy(masterEnabled = enabled))
                                    }
                                )
                                HorizontalDivider(color = WarmBorder)
                                NotificationPreferenceToggleRow(
                                    label = strings["notif.offersToggle"],
                                    checked = prefs.offersEnabled && prefs.masterEnabled,
                                    enabled = prefs.masterEnabled,
                                    onCheckedChange = { onUpdateNotifications(prefs.copy(offersEnabled = it)) }
                                )
                                NotificationPreferenceToggleRow(
                                    label = strings["notif.ordersToggle"],
                                    checked = prefs.ordersEnabled && prefs.masterEnabled,
                                    enabled = prefs.masterEnabled,
                                    onCheckedChange = { onUpdateNotifications(prefs.copy(ordersEnabled = it)) }
                                )
                                NotificationPreferenceToggleRow(
                                    label = strings["notif.newProductsToggle"],
                                    checked = prefs.newProductsEnabled && prefs.masterEnabled,
                                    enabled = prefs.masterEnabled,
                                    onCheckedChange = { onUpdateNotifications(prefs.copy(newProductsEnabled = it)) }
                                )

                                HorizontalDivider(color = WarmBorder)

                                Surface(
                                    color = if (firebaseReady) SageSurface else WarmCream,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, WarmBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        Text(
                                            text = if (firebaseReady) {
                                                "Firebase Messaging Active (${if (storeState.fcmTokenRegistered) "Device synced" else "Token pending"})"
                                            } else {
                                                strings["notif.statusUnconfigured"]
                                            },
                                            fontSize = 12.sp,
                                            lineHeight = 17.sp,
                                            color = if (firebaseReady) DeepForest else MutedSageText
                                        )
                                        if (firebaseReady) {
                                            TextButton(
                                                onClick = onRequestPushRegistration,
                                                contentPadding = PaddingValues(0.dp)
                                            ) {
                                                Text("Sync Device Token Now", fontWeight = FontWeight.Bold, color = DeepForest)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                AccountSubSection.SETTINGS -> {
                    item {
                        BackendConnectionCard(
                            session = session,
                            onSaveUrl = onUpdateBackendUrl,
                            onTestConnection = onTestBackend,
                            onOpenAuth = onOpenAuth,
                            onSignOut = onSignOutBackend
                        )
                    }
                }

                AccountSubSection.SUPPORT -> {
                    item {
                        OutlinedTextField(
                            value = faqQuery,
                            onValueChange = { faqQuery = it },
                            placeholder = { Text("Search help topics...", fontSize = 13.5.sp) },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = DeepForest) },
                            trailingIcon = {
                                if (faqQuery.isNotEmpty()) {
                                    IconButton(onClick = { faqQuery = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Clear", tint = MutedSageText)
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = PureWhite,
                                unfocusedContainerColor = PureWhite,
                                focusedBorderColor = DeepForest,
                                unfocusedBorderColor = WarmBorder
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    val matchedFaqs = aaharNestSupportFaqs.filter {
                        faqQuery.isBlank() ||
                            it.question.contains(faqQuery, ignoreCase = true) ||
                            it.answer.contains(faqQuery, ignoreCase = true)
                    }
                    items(matchedFaqs, key = { it.question }) { faq ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = PureWhite),
                            border = BorderStroke(1.dp, WarmBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(faq.question, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = CharcoalText)
                                Text(faq.answer, fontSize = 13.sp, lineHeight = 19.sp, color = MutedSageText)
                            }
                        }
                    }

                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = SageSurface),
                            border = BorderStroke(1.dp, SoftSage)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("Customer Support", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = DeepForest)
                                Text("Email: support@aaharnest.in", fontSize = 13.sp, color = CharcoalText)
                                Text("Hours: Mon–Sat, 9:00 AM – 7:00 PM IST (Odisha)", fontSize = 12.5.sp, color = MutedSageText)
                            }
                        }
                    }
                }

                else -> Unit
            }
        }
    }

    if (showEditProfile) {
        EditProfileDialog(
            initial = profile,
            onDismiss = { showEditProfile = false },
            onSave = {
                onUpdateProfile(it)
                showEditProfile = false
            }
        )
    }

    if (showAddAddress) {
        AddAddressDialog(
            onDismiss = { showAddAddress = false },
            onSave = {
                onSaveAddress(it)
                showAddAddress = false
            }
        )
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(
            selectedCode = storeState.languageCode,
            onDismiss = { showLanguageDialog = false },
            onSelect = { code ->
                onSelectLanguage(code)
                showLanguageDialog = false
            }
        )
    }

    if (orderToCancel != null) {
        val target = orderToCancel!!
        AlertDialog(
            onDismissRequest = { orderToCancel = null },
            containerColor = PureWhite,
            title = { Text("Cancel Order #${target.orderNumber}?", fontFamily = PlayfairDisplay, fontWeight = FontWeight.Bold, color = CharcoalText) },
            text = {
                Text(
                    text = "This order is currently ${target.resolvedStatus.label}. Cancelling it cannot be undone.",
                    fontSize = 13.5.sp,
                    color = MutedSageText
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCancelOrder(target.orderNumber)
                        orderToCancel = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) {
                    Text("Confirm Cancel", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { orderToCancel = null }) {
                    Text("Keep Order", color = DeepForest, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

@Composable
private fun OrderTrackingCard(
    order: Order,
    onRequestCancel: () -> Unit
) {
    val status = order.resolvedStatus
    val stages = listOf(OrderStatus.PLACED, OrderStatus.PACKED, OrderStatus.SHIPPED, OrderStatus.DELIVERED)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, WarmBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("order_card_${order.orderNumber}")
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Order #${order.orderNumber}", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = CharcoalText)
                    Text(order.createdAtIso, fontSize = 11.5.sp, color = MutedSageText)
                }
                Surface(
                    color = if (status == OrderStatus.CANCELLED) DangerSurface else SageSurface,
                    shape = RoundedCornerShape(99.dp)
                ) {
                    Text(
                        text = status.label,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (status == OrderStatus.CANCELLED) DangerRed else DeepForest,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Strict 5-Stage Visual Stepper
            if (status != OrderStatus.CANCELLED) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    stages.forEach { step ->
                        val reached = status.stepIndex >= step.stepIndex
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = step.label,
                                tint = if (reached) DeepForest else WarmBorder,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = step.label,
                                fontSize = 10.5.sp,
                                fontWeight = if (reached) FontWeight.Bold else FontWeight.Normal,
                                color = if (reached) DeepForest else MutedSageText
                            )
                        }
                    }
                }
            } else if (!order.cancelledAt.isNullOrBlank()) {
                Text(
                    text = "Cancelled on ${order.cancelledAt}",
                    fontSize = 12.sp,
                    color = DangerRed,
                    fontWeight = FontWeight.Medium
                )
            }

            HorizontalDivider(color = WarmBorder)

            order.items.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${item.name} (${item.packSize}) × ${item.quantity}",
                        fontSize = 12.5.sp,
                        color = CharcoalText,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formatInr(item.unitPrice * item.quantity),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CharcoalText
                    )
                }
            }

            if (order.boxDiscount > 0) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Box Discount", fontSize = 12.5.sp, color = PrimaryGreen)
                    Text("-${formatInr(order.boxDiscount)}", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = PrimaryGreen)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (order.paymentMethod == PaymentMethod.COD) "Cash on Delivery" else "UPI · Razorpay",
                    fontSize = 12.sp,
                    color = MutedSageText
                )
                Text(
                    text = "Total: ${formatInr(order.total)}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.5.sp,
                    color = DeepForest
                )
            }

            // Strict Cancellation Guard: ONLY allowed in Placed or Packed status
            if (status.canCancel) {
                OutlinedButton(
                    onClick = onRequestCancel,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, DangerRed),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .testTag("cancel_order_${order.orderNumber}")
                ) {
                    Text("Cancel Order", color = DangerRed, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun BackendConnectionCard(
    session: com.aaharnest.app.data.AuthSession,
    onSaveUrl: (String) -> Unit,
    onTestConnection: (String, (String) -> Unit) -> Unit,
    onOpenAuth: () -> Unit,
    onSignOut: (allDevices: Boolean) -> Unit
) {
    var serverUrl by remember(session.backendBaseUrl) {
        mutableStateOf(session.backendBaseUrl.ifBlank { com.aaharnest.app.BuildConfig.AAHARNEST_API_BASE_URL })
    }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, WarmBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "AaharNest Backend Configuration",
                fontFamily = PlayfairDisplay,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = CharcoalText
            )
            Text(
                text = "Uses your configured AaharNest FastAPI backend for authentication, CSRF verification, and persisted session cookies.",
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                color = MutedSageText
            )
            OutlinedTextField(
                value = serverUrl,
                onValueChange = { serverUrl = it },
                label = { Text("API Base URL (HTTPS)") },
                placeholder = { Text("https://api.aaharnest.com") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_api_url_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onSaveUrl(serverUrl) },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, DeepForest),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save URL", color = DeepForest, fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = {
                        onSaveUrl(serverUrl)
                        onTestConnection(serverUrl) { statusMessage = it }
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Test Health", fontWeight = FontWeight.SemiBold)
                }
            }

            HorizontalDivider(color = WarmBorder)

            if (session.isSignedIn) {
                Surface(color = SageSurface, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Signed in: ${session.email}", fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = DeepForest)
                        Text("Role: ${session.role.name}", fontSize = 12.sp, color = PrimaryGreen)
                    }
                }
                OutlinedButton(
                    onClick = { onSignOut(false) },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, DangerRed),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_sign_out_btn")
                ) {
                    Text("Sign Out", color = DangerRed, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = { onSignOut(true) },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_sign_out_all_btn")
                ) {
                    Text("Sign Out of All Devices", color = DangerRed, fontWeight = FontWeight.Medium)
                }
            } else {
                Text("Not signed in", fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = CharcoalText)
                Text(
                    text = "Sign in or create an account with your email via OTP or password.",
                    fontSize = 12.5.sp,
                    color = MutedSageText
                )
                Button(
                    onClick = onOpenAuth,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = HarvestGold, contentColor = DeepForest),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("settings_sign_in_btn")
                ) {
                    Text("Sign In / Create Account", fontWeight = FontWeight.Bold)
                }
            }

            if (statusMessage != null) {
                Text(statusMessage!!, fontSize = 12.sp, color = PrimaryGreen, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun AccountStatPill(
    value: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
    ) {
        Text(value, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = DeepForest)
        Text(label, fontSize = 12.sp, color = MutedSageText)
    }
}

@Composable
private fun AccountMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = SageSurface,
            shape = CircleShape,
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = DeepForest, modifier = Modifier.size(20.dp))
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, color = CharcoalText)
            Text(subtitle, fontSize = 12.sp, color = MutedSageText)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MutedSageText)
    }
}

@Composable
private fun EditProfileDialog(
    initial: UserProfile,
    onDismiss: () -> Unit,
    onSave: (UserProfile) -> Unit
) {
    var name by remember { mutableStateOf(initial.displayName) }
    var email by remember { mutableStateOf(initial.email) }
    var mobile by remember { mutableStateOf(initial.mobile) }
    var city by remember { mutableStateOf(initial.city) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text("Personal Information", fontFamily = PlayfairDisplay, fontWeight = FontWeight.Bold, color = CharcoalText) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") }, singleLine = true)
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true)
                OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text("Mobile") }, singleLine = true)
                OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City & State") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        UserProfile(
                            displayName = name.ifBlank { initial.displayName },
                            email = email.ifBlank { initial.email },
                            mobile = mobile.ifBlank { initial.mobile },
                            city = city.ifBlank { initial.city }
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = DeepForest)
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MutedSageText) }
        }
    )
}

@Composable
private fun NotificationPreferenceToggleRow(
    label: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            color = if (enabled) CharcoalText else MutedSageText,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PureWhite,
                checkedTrackColor = DeepForest
            )
        )
    }
}

@Composable
private fun LanguagePickerDialog(
    selectedCode: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = {
            Text(
                text = strings["onboarding.chooseLangTitle"],
                fontFamily = PlayfairDisplay,
                fontWeight = FontWeight.Bold,
                color = DeepForest
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = strings["onboarding.chooseLangSub"],
                    fontSize = 12.5.sp,
                    color = MutedSageText
                )
                AppLanguage.entries.forEach { lang ->
                    val isSelected = lang.code == AppLanguage.normalizeCode(selectedCode)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) SageSurface else WarmCream,
                        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) DeepForest else WarmBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelect(lang.code) }
                            .testTag("lang_option_${lang.code}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Column {
                                Text(
                                    text = lang.nativeLabel,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = DeepForest
                                )
                                Text(
                                    text = lang.englishName,
                                    fontSize = 11.5.sp,
                                    color = MutedSageText
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = DeepForest,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings["ai.cancel"], color = DeepForest, fontWeight = FontWeight.Bold)
            }
        }
    )
}
