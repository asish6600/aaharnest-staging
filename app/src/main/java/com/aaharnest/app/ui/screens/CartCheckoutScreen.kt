package com.aaharnest.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aaharnest.app.data.Address
import com.aaharnest.app.data.BoxDiscountEngine
import com.aaharnest.app.data.BoxDiscountSummary
import com.aaharnest.app.data.CatalogData
import com.aaharnest.app.data.Order
import com.aaharnest.app.data.PaymentMethod
import com.aaharnest.app.data.PersistedStoreState
import com.aaharnest.app.data.formatInr
import com.aaharnest.app.localization.LocalAppStrings
import com.aaharnest.app.ui.components.AssetImage
import com.aaharnest.app.ui.components.FreeShippingProgress
import com.aaharnest.app.ui.theme.CharcoalText
import com.aaharnest.app.ui.theme.DangerRed
import com.aaharnest.app.ui.theme.DeepForest
import com.aaharnest.app.ui.theme.GlassFloatingBar
import com.aaharnest.app.ui.theme.HarvestGold
import com.aaharnest.app.ui.theme.MutedSageText
import com.aaharnest.app.ui.theme.PlayfairDisplay
import com.aaharnest.app.ui.theme.PrimaryGreen
import com.aaharnest.app.ui.theme.PureWhite
import com.aaharnest.app.ui.theme.SageSurface
import com.aaharnest.app.ui.theme.SoftSage
import com.aaharnest.app.ui.theme.WarmBorder
import com.aaharnest.app.ui.theme.WarmCream
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartCheckoutScreen(
    storeState: PersistedStoreState,
    showBackButton: Boolean = true,
    onBack: () -> Unit,
    onExploreShop: () -> Unit,
    onOpenBuildBox: () -> Unit,
    onUpdateQuantity: (String, Int) -> Unit,
    onRemoveItem: (String) -> Unit,
    onSaveAddress: (Address) -> Unit,
    onPlaceOrder: (Address, PaymentMethod, Boolean, String) -> Order?,
    onViewOrders: () -> Unit
) {
    val strings = LocalAppStrings.current
    var inCheckoutStep by remember { mutableStateOf(false) }
    var placedOrder by remember { mutableStateOf<Order?>(null) }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.COD) }
    var showAddAddressDialog by remember { mutableStateOf(false) }
    var showRazorpayTestDialog by remember { mutableStateOf(false) }

    val defaultAddr = storeState.addresses.find { it.isDefault } ?: storeState.addresses.firstOrNull()
    var selectedAddressId by remember(defaultAddr?.id) { mutableStateOf(defaultAddr?.id) }
    val selectedAddress = storeState.addresses.find { it.id == selectedAddressId } ?: defaultAddr

    val subtotal = storeState.cart.sumOf { it.unitPrice * it.quantity }
    val boxSummary = remember(storeState.cart) { BoxDiscountEngine.calculateForCart(storeState.cart) }
    val netSubtotal = (subtotal - boxSummary.discountAmount).coerceAtLeast(0)
    val shipping = if (netSubtotal >= CatalogData.FREE_SHIPPING_THRESHOLD || netSubtotal == 0) 0 else CatalogData.STANDARD_SHIPPING_FEE
    val grandTotal = (netSubtotal + shipping).coerceAtLeast(0)

    // Post-Order Confirmation View (Strict 'Placed' status)
    if (placedOrder != null) {
        val ord = placedOrder!!
        Scaffold(containerColor = WarmCream) { pad ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad)
                    .padding(24.dp)
                    .testTag("order_confirmation_screen"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(shape = CircleShape, color = SageSurface, modifier = Modifier.size(84.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = DeepForest, modifier = Modifier.size(48.dp))
                    }
                }
                Spacer(Modifier.height(18.dp))
                Surface(color = SageSurface, shape = RoundedCornerShape(99.dp)) {
                    Text(
                        text = "STATUS: ${ord.resolvedStatus.label.uppercase()}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = DeepForest,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Order Placed!",
                    fontFamily = PlayfairDisplay,
                    fontWeight = FontWeight.Bold,
                    fontSize = 28.sp,
                    color = CharcoalText
                )
                Spacer(Modifier.height(4.dp))
                Text("Order #${ord.orderNumber}", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = DeepForest)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "We have received your order and will prepare your staples for delivery to ${ord.deliveryAddress.city} (${ord.deliveryAddress.pincode}).",
                    fontSize = 13.5.sp,
                    color = MutedSageText,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, WarmBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SummaryRow("Items Subtotal", formatInr(ord.subtotal))
                        if (ord.boxDiscount > 0) {
                            SummaryRow("Build Your Own Box Discount", "-${formatInr(ord.boxDiscount)}", highlight = true)
                        }
                        SummaryRow("Delivery", if (ord.shipping == 0) "FREE" else formatInr(ord.shipping), highlight = ord.shipping == 0)
                        HorizontalDivider(color = WarmBorder)
                        SummaryRow("Grand Total", formatInr(ord.total), bold = true)
                        SummaryRow(
                            "Payment Method",
                            if (ord.paymentMethod == PaymentMethod.COD) "Cash on Delivery"
                            else "UPI · Razorpay Test Mode"
                        )
                        if (ord.paymentReference.isNotBlank()) {
                            SummaryRow("Payment Ref", ord.paymentReference)
                        }
                    }
                }
                Spacer(Modifier.height(22.dp))
                Button(
                    onClick = onViewOrders,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DeepForest),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("order_confirm_track_orders")
                ) {
                    Text("Track Orders", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onExploreShop,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, DeepForest),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Continue Shopping", color = DeepForest, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        return
    }

    Scaffold(
        containerColor = WarmCream,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PureWhite),
                navigationIcon = {
                    if (showBackButton || inCheckoutStep) {
                        IconButton(onClick = {
                            if (inCheckoutStep) inCheckoutStep = false else onBack()
                        }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = DeepForest)
                        }
                    }
                },
                title = {
                    Text(
                        text = if (inCheckoutStep) strings["cart.checkout"] else strings["cart.title"],
                        fontFamily = PlayfairDisplay,
                        fontWeight = FontWeight.Bold,
                        fontSize = 21.sp,
                        color = CharcoalText
                    )
                }
            )
        },
        bottomBar = {
            if (storeState.cart.isNotEmpty()) {
                val navClearance = if (showBackButton) 0.dp else 80.dp
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = navClearance)
                ) {
                    GlassFloatingBar(
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(strings["cart.total"], fontSize = 11.5.sp, color = MutedSageText)
                                Text(
                                    text = formatInr(grandTotal),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 20.sp,
                                    color = DeepForest
                                )
                            }
                            if (!inCheckoutStep) {
                                Button(
                                    onClick = { inCheckoutStep = true },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = DeepForest),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("cart_proceed_checkout")
                                ) {
                                    Text(strings["cart.checkout"], fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp))
                                }
                            } else {
                                Button(
                                    onClick = {
                                        val addr = selectedAddress ?: return@Button
                                        if (paymentMethod == PaymentMethod.COD) {
                                            val created = onPlaceOrder(addr, PaymentMethod.COD, false, "")
                                            if (created != null) placedOrder = created
                                        } else {
                                            showRazorpayTestDialog = true
                                        }
                                    },
                                    enabled = selectedAddress != null,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (paymentMethod == PaymentMethod.COD) DeepForest else HarvestGold,
                                        contentColor = if (paymentMethod == PaymentMethod.COD) PureWhite else DeepForest
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("checkout_place_order")
                                ) {
                                    Text(
                                        text = if (paymentMethod == PaymentMethod.COD) "Place Order (COD)" else "Pay via UPI (Test)",
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { pad ->
        if (storeState.cart.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad)
                    .padding(32.dp)
                    .testTag("empty_cart_view"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(shape = CircleShape, color = SageSurface, modifier = Modifier.size(80.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.ShoppingBag, contentDescription = null, tint = DeepForest, modifier = Modifier.size(38.dp))
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Your cart is empty",
                    fontFamily = PlayfairDisplay,
                    fontWeight = FontWeight.Bold,
                    fontSize = 23.sp,
                    color = CharcoalText
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Explore traditional Odisha millets, dals, stone-ground flours, spices and cold-pressed oils.",
                    color = MutedSageText,
                    fontSize = 13.5.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = onExploreShop,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DeepForest),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Browse Pantry", fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        } else if (!inCheckoutStep) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad)
                    .testTag("cart_items_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    FreeShippingProgress(subtotal = netSubtotal)
                }

                // Live Build Your Own Box Status Banner
                item {
                    Card(
                        onClick = onOpenBuildBox,
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, if (boxSummary.discountPct > 0) DeepForest else WarmBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(color = SageSurface, shape = RoundedCornerShape(10.dp), modifier = Modifier.size(40.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Inventory2, contentDescription = null, tint = DeepForest, modifier = Modifier.size(20.dp))
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (boxSummary.discountPct > 0) {
                                        "Box Discount Applied: ${boxSummary.discountPct}% off (${formatInr(boxSummary.discountAmount)} saved)"
                                    } else {
                                        "Build Your Own Box Savings"
                                    },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                    color = DeepForest
                                )
                                Text(
                                    text = if (boxSummary.nextTierPct != null) {
                                        "Add ${boxSummary.nextTierRemaining} more distinct Millet, Dal, Flour or Spice item for ${boxSummary.nextTierPct}% off."
                                    } else {
                                        "Maximum 10% box discount unlocked on eligible staples."
                                    },
                                    fontSize = 12.sp,
                                    color = MutedSageText
                                )
                            }
                        }
                    }
                }

                items(storeState.cart, key = { it.variantSlug }) { item ->
                    val resolvedCat = item.categorySlug.ifBlank {
                        CatalogData.productBySlug(item.productSlug)?.category.orEmpty()
                    }
                    val isBoxEligible = BoxDiscountEngine.isEligibleCategory(resolvedCat)
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, WarmBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(WarmCream)
                            ) {
                                AssetImage(
                                    uri = item.imageUri,
                                    contentDescription = item.name,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(6.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.5.sp,
                                    color = CharcoalText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(top = 2.dp)
                                ) {
                                    Text(item.packSize, fontSize = 12.sp, color = MutedSageText)
                                    if (isBoxEligible) {
                                        Surface(color = SageSurface, shape = RoundedCornerShape(4.dp)) {
                                            Text(
                                                text = "Box Eligible",
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = DeepForest,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = formatInr(item.unitPrice * item.quantity),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = DeepForest
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = WarmCream,
                                            border = BorderStroke(1.dp, WarmBorder)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(
                                                    onClick = { onUpdateQuantity(item.variantSlug, item.quantity - 1) },
                                                    modifier = Modifier.size(34.dp)
                                                ) {
                                                    Icon(Icons.Filled.Remove, contentDescription = "Decrease", tint = DeepForest, modifier = Modifier.size(16.dp))
                                                }
                                                Text(
                                                    text = item.quantity.toString(),
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.5.sp,
                                                    color = CharcoalText,
                                                    modifier = Modifier.padding(horizontal = 6.dp)
                                                )
                                                IconButton(
                                                    onClick = { onUpdateQuantity(item.variantSlug, item.quantity + 1) },
                                                    modifier = Modifier.size(34.dp)
                                                ) {
                                                    Icon(Icons.Filled.Add, contentDescription = "Increase", tint = DeepForest, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                        IconButton(onClick = { onRemoveItem(item.variantSlug) }) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove item", tint = DangerRed, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    OrderSummaryCard(subtotal, boxSummary, shipping, grandTotal)
                }
            }
        } else {
            // Checkout Step
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad)
                    .testTag("checkout_screen"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.LocationOn, contentDescription = null, tint = DeepForest)
                            Text("Delivery Address", fontFamily = PlayfairDisplay, fontWeight = FontWeight.Bold, fontSize = 19.sp, color = CharcoalText)
                        }
                        TextButton(
                            onClick = { showAddAddressDialog = true },
                            modifier = Modifier.testTag("checkout_add_address")
                        ) {
                            Text("+ Add Address", color = DeepForest, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                items(storeState.addresses, key = { it.id }) { addr ->
                    val on = addr.id == selectedAddress?.id
                    Card(
                        onClick = { selectedAddressId = addr.id },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = if (on) SageSurface else PureWhite),
                        border = BorderStroke(if (on) 1.5.dp else 1.dp, if (on) DeepForest else WarmBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RadioButton(
                                selected = on,
                                onClick = { selectedAddressId = addr.id },
                                colors = RadioButtonDefaults.colors(selectedColor = DeepForest)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${addr.label} · ${addr.recipientName}", fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = CharcoalText)
                                Text(addr.line1, fontSize = 13.sp, color = CharcoalText)
                                Text("${addr.city}, ${addr.state} — ${addr.pincode}", fontSize = 13.sp, color = MutedSageText)
                                Text("Phone: ${addr.phone}", fontSize = 12.sp, color = MutedSageText)
                            }
                        }
                    }
                }

                // Payment Method Selection
                item {
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = DeepForest)
                        Text("Payment Method", fontFamily = PlayfairDisplay, fontWeight = FontWeight.Bold, fontSize = 19.sp, color = CharcoalText)
                    }
                }

                item {
                    Card(
                        onClick = { paymentMethod = PaymentMethod.COD },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = if (paymentMethod == PaymentMethod.COD) SageSurface else PureWhite),
                        border = BorderStroke(if (paymentMethod == PaymentMethod.COD) 1.5.dp else 1.dp, if (paymentMethod == PaymentMethod.COD) DeepForest else WarmBorder),
                        modifier = Modifier.testTag("payment_cod_option")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RadioButton(
                                selected = paymentMethod == PaymentMethod.COD,
                                onClick = { paymentMethod = PaymentMethod.COD },
                                colors = RadioButtonDefaults.colors(selectedColor = DeepForest)
                            )
                            Icon(Icons.Filled.LocalShipping, contentDescription = null, tint = DeepForest)
                            Column {
                                Text("Cash on Delivery (COD)", fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = CharcoalText)
                                Text("Pay when your AaharNest staples arrive at your doorstep.", fontSize = 12.sp, color = MutedSageText)
                            }
                        }
                    }
                }

                item {
                    Card(
                        onClick = { paymentMethod = PaymentMethod.ONLINE },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = if (paymentMethod == PaymentMethod.ONLINE) SageSurface else PureWhite),
                        border = BorderStroke(if (paymentMethod == PaymentMethod.ONLINE) 1.5.dp else 1.dp, if (paymentMethod == PaymentMethod.ONLINE) DeepForest else WarmBorder),
                        modifier = Modifier.testTag("payment_upi_razorpay_option")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RadioButton(
                                selected = paymentMethod == PaymentMethod.ONLINE,
                                onClick = { paymentMethod = PaymentMethod.ONLINE },
                                colors = RadioButtonDefaults.colors(selectedColor = DeepForest)
                            )
                            Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = DeepForest)
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("UPI via Razorpay Checkout", fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = CharcoalText)
                                    Surface(color = HarvestGold, shape = RoundedCornerShape(4.dp)) {
                                        Text(
                                            text = "TEST MODE",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = DeepForest,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "GPay, PhonePe, Paytm UPI · Verified server-side via FastAPI Razorpay signature check.",
                                    fontSize = 12.sp,
                                    color = MutedSageText
                                )
                            }
                        }
                    }
                }

                item {
                    OrderSummaryCard(subtotal, boxSummary, shipping, grandTotal)
                }
            }
        }
    }

    if (showAddAddressDialog) {
        AddAddressDialog(
            onDismiss = { showAddAddressDialog = false },
            onSave = { addr ->
                onSaveAddress(addr)
                selectedAddressId = addr.id
                showAddAddressDialog = false
            }
        )
    }

    if (showRazorpayTestDialog && selectedAddress != null) {
        RazorpayTestCheckoutDialog(
            amount = grandTotal,
            onDismiss = { showRazorpayTestDialog = false },
            onConfirmSuccess = { paymentRef ->
                showRazorpayTestDialog = false
                val created = onPlaceOrder(selectedAddress, PaymentMethod.ONLINE, false, paymentRef)
                if (created != null) placedOrder = created
            }
        )
    }
}

@Composable
private fun RazorpayTestCheckoutDialog(
    amount: Int,
    onDismiss: () -> Unit,
    onConfirmSuccess: (String) -> Unit
) {
    var upiId by remember { mutableStateOf("success@razorpay") }
    var upiError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = {
            Column {
                Text("Razorpay UPI Checkout", fontFamily = PlayfairDisplay, fontWeight = FontWeight.Bold, color = CharcoalText)
                Text("Test Mode · Server Signature Verification", fontSize = 12.sp, color = PrimaryGreen, fontWeight = FontWeight.SemiBold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(color = SageSurface, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Payable Amount", fontSize = 13.sp, color = MutedSageText)
                        Text(formatInr(amount), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = DeepForest)
                    }
                }
                OutlinedTextField(
                    value = upiId,
                    onValueChange = {
                        upiId = it
                        upiError = null
                    },
                    label = { Text("UPI ID (Test Mode)") },
                    isError = upiError != null,
                    supportingText = upiError?.let { err -> { Text(err, color = DangerRed) } },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = DeepForest),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "In production, Razorpay keys & HMAC signature verification run exclusively on your AaharNest FastAPI backend — never in the Android APK.",
                    fontSize = 11.5.sp,
                    color = MutedSageText,
                    lineHeight = 16.sp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!upiId.contains("@") || upiId.trim().length < 5) {
                        upiError = "Enter a valid UPI ID (e.g., success@razorpay)"
                    } else {
                        val ref = "pay_test_${UUID.randomUUID().toString().take(8)}"
                        onConfirmSuccess(ref)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = DeepForest)
            ) {
                Text("Authorize Test UPI", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MutedSageText)
            }
        }
    )
}

@Composable
private fun OrderSummaryCard(
    subtotal: Int,
    boxSummary: BoxDiscountSummary,
    shipping: Int,
    grandTotal: Int
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, WarmBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Price Summary", fontFamily = PlayfairDisplay, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = CharcoalText)
            SummaryRow("Items Subtotal", formatInr(subtotal))
            if (boxSummary.discountAmount > 0) {
                SummaryRow(
                    label = "Box Discount (${boxSummary.discountPct}% · ${boxSummary.distinctEligibleCount} items)",
                    value = "-${formatInr(boxSummary.discountAmount)}",
                    highlight = true
                )
            }
            SummaryRow("Delivery Charges", if (shipping == 0) "FREE" else formatInr(shipping), highlight = shipping == 0)
            HorizontalDivider(color = WarmBorder)
            SummaryRow("Grand Total", formatInr(grandTotal), bold = true)
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String, bold: Boolean = false, highlight: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = label,
            fontSize = if (bold) 15.sp else 13.5.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = if (bold) CharcoalText else MutedSageText
        )
        Text(
            text = value,
            fontSize = if (bold) 16.sp else 13.5.sp,
            fontWeight = if (bold || highlight) FontWeight.Bold else FontWeight.SemiBold,
            color = if (highlight) PrimaryGreen else if (bold) DeepForest else CharcoalText
        )
    }
}

@Composable
fun AddAddressDialog(
    onDismiss: () -> Unit,
    onSave: (Address) -> Unit
) {
    var label by remember { mutableStateOf("Home") }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var line1 by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("Bhubaneswar") }
    var state by remember { mutableStateOf("Odisha") }
    var pin by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text("Add Delivery Address", fontFamily = PlayfairDisplay, fontWeight = FontWeight.Bold, color = CharcoalText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Label (Home / Office)") }, singleLine = true)
                OutlinedTextField(value = name, onValueChange = { name = it; validationError = null }, label = { Text("Full Name *") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it.filter { ch -> ch.isDigit() }.take(10); validationError = null }, label = { Text("10-Digit Phone *") }, singleLine = true)
                OutlinedTextField(value = line1, onValueChange = { line1 = it; validationError = null }, label = { Text("Street / House / Locality *") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = city, onValueChange = { city = it; validationError = null }, label = { Text("City *") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = pin, onValueChange = { pin = it.filter { ch -> ch.isDigit() }.take(6); validationError = null }, label = { Text("PIN Code *") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = state, onValueChange = { state = it }, label = { Text("State") }, singleLine = true)
                if (validationError != null) {
                    Text(validationError!!, fontSize = 12.sp, color = DangerRed, fontWeight = FontWeight.Medium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val digitsPhone = phone.filter { it.isDigit() }
                    val digitsPin = pin.filter { it.isDigit() }
                    when {
                        name.isBlank() -> validationError = "Please enter recipient full name."
                        digitsPhone.length != 10 -> validationError = "Please enter a valid 10-digit mobile number."
                        line1.isBlank() -> validationError = "Please enter street address."
                        city.isBlank() -> validationError = "Please enter city."
                        digitsPin.length != 6 -> validationError = "Please enter a valid 6-digit PIN code."
                        else -> {
                            onSave(
                                Address(
                                    id = UUID.randomUUID().toString(),
                                    label = label.ifBlank { "Home" },
                                    recipientName = name.trim(),
                                    phone = digitsPhone,
                                    line1 = line1.trim(),
                                    city = city.trim(),
                                    state = state.ifBlank { "Odisha" }.trim(),
                                    pincode = digitsPin,
                                    isDefault = true
                                )
                            )
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = DeepForest)
            ) {
                Text("Save Address", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MutedSageText) }
        }
    )
}
