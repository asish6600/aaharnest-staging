package com.aaharnest.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aaharnest.app.data.CatalogData
import com.aaharnest.app.data.PersistedStoreState
import com.aaharnest.app.data.Product
import com.aaharnest.app.data.formatInr
import com.aaharnest.app.data.remote.ApiChatOrderSummaryDto
import com.aaharnest.app.data.remote.ApiChatRecommendedProductDto
import com.aaharnest.app.data.remote.ApiChatRecommendedRecipeDto
import com.aaharnest.app.localization.AppLanguage
import com.aaharnest.app.localization.LocalAppStrings
import com.aaharnest.app.ui.NestiChatMessage
import com.aaharnest.app.ui.NestiChatUiState
import com.aaharnest.app.ui.components.AssetImage
import com.aaharnest.app.ui.theme.AmberGold
import com.aaharnest.app.ui.theme.CharcoalText
import com.aaharnest.app.ui.theme.DangerRed
import com.aaharnest.app.ui.theme.DangerSurface
import com.aaharnest.app.ui.theme.DeepForest
import com.aaharnest.app.ui.theme.ForestGreen
import com.aaharnest.app.ui.theme.GlassFloatingBar
import com.aaharnest.app.ui.theme.GlassModalSurface
import com.aaharnest.app.ui.theme.GlassSurface
import com.aaharnest.app.ui.theme.GlassVariant
import com.aaharnest.app.ui.theme.HarvestGold
import com.aaharnest.app.ui.theme.MutedSageText
import com.aaharnest.app.ui.theme.PlayfairDisplay
import com.aaharnest.app.ui.theme.PureWhite
import com.aaharnest.app.ui.theme.SageSurface
import com.aaharnest.app.ui.theme.SoftSage
import com.aaharnest.app.ui.theme.WarmBorder
import com.aaharnest.app.ui.theme.WarmCream

@Composable
fun AiAssistantScreen(
    storeState: PersistedStoreState,
    nestiState: NestiChatUiState,
    onStartChat: (name: String, email: String, phone: String, consent: Boolean) -> Unit,
    onSendMessage: (String) -> Unit,
    onRetryLastMessage: () -> Unit,
    onChangeLanguage: (String) -> Unit,
    onResetChat: () -> Unit,
    onOpenSearch: (String) -> Unit,
    onOpenProduct: (String) -> Unit,
    onOpenRecipes: () -> Unit,
    onAddVerifiedProductToCart: (Product) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val activeLang = AppLanguage.fromCode(nestiState.chatLang)
    var showLangMenu by remember { mutableStateOf(false) }
    var quickSearchText by remember { mutableStateOf("") }
    var pendingAddProduct by remember { mutableStateOf<Product?>(null) }

    // Pre-fill verified user details from existing profile/session without forcing extra steps
    var nameInput by remember(storeState.profile.displayName) {
        mutableStateOf(
            storeState.profile.displayName.takeIf { it != "AaharNest Customer" }.orEmpty()
        )
    }
    var emailInput by remember(storeState.authSession.email, storeState.profile.email) {
        mutableStateOf(
            storeState.authSession.email.ifBlank {
                storeState.profile.email.takeIf { it != "customer@aaharnest.in" }.orEmpty()
            }
        )
    }
    var phoneInput by remember(storeState.profile.mobile) {
        mutableStateOf(storeState.profile.mobile)
    }
    var consentChecked by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    LaunchedEffect(nestiState.messages.size, nestiState.isSending) {
        if (nestiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(nestiState.messages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(WarmCream)
            .testTag("ai_assistant_screen")
    ) {
        // Glass Header
        GlassSurface(
            variant = GlassVariant.Forest,
            shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
            elevation = 8.dp,
            enableFrostLayer = true,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        color = HarvestGold.copy(alpha = 0.22f),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, HarvestGold.copy(alpha = 0.55f)),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.SupportAgent,
                                contentDescription = strings["ai.assistantTitle"],
                                tint = HarvestGold,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = strings["chat.title"],
                                color = PureWhite,
                                fontFamily = PlayfairDisplay,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            )
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = HarvestGold,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = strings["chat.subtitle"],
                            color = PureWhite.copy(alpha = 0.78f),
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Box {
                        Surface(
                            color = PureWhite.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(99.dp),
                            border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .clickable { showLangMenu = true }
                                .testTag("nesti_lang_selector")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Language,
                                    contentDescription = strings["chat.language"],
                                    tint = HarvestGold,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = activeLang.nativeLabel,
                                    color = PureWhite,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = showLangMenu,
                            onDismissRequest = { showLangMenu = false }
                        ) {
                            AppLanguage.entries.forEach { lang ->
                                DropdownMenuItem(
                                    text = { Text("${lang.nativeLabel} (${lang.englishName})") },
                                    onClick = {
                                        showLangMenu = false
                                        onChangeLanguage(lang.code)
                                    }
                                )
                            }
                        }
                    }

                    if (nestiState.chatId != null) {
                        TextButton(
                            onClick = onResetChat,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("nesti_new_chat_button")
                        ) {
                            Text(
                                text = strings["chat.newChat"],
                                color = SoftSage,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Quick catalogue & recipe lookup shortcut inside AI Assistant (preserving Search access)
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = PureWhite.copy(alpha = 0.94f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 12.dp, end = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = strings["header.search"],
                            tint = MutedSageText,
                            modifier = Modifier.size(18.dp)
                        )
                        androidx.compose.foundation.text.BasicTextField(
                            value = quickSearchText,
                            onValueChange = { quickSearchText = it },
                            singleLine = true,
                            textStyle = TextStyle(color = CharcoalText, fontSize = 12.5.sp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = { onOpenSearch(quickSearchText.trim()) }
                            ),
                            decorationBox = { inner ->
                                if (quickSearchText.isEmpty()) {
                                    Text(
                                        text = strings["ai.catalogDiscoverySub"],
                                        color = MutedSageText,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                inner()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_quick_search_input")
                        )
                        Surface(
                            color = DeepForest,
                            shape = RoundedCornerShape(99.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .clickable { onOpenSearch(quickSearchText.trim()) }
                                .testTag("ai_quick_search_button")
                        ) {
                            Text(
                                text = strings["header.search"],
                                color = PureWhite,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        if (nestiState.chatId == null) {
            // Website-matched pre-chat consent gate
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .padding(bottom = 86.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassSurface(
                    variant = GlassVariant.Light,
                    shape = RoundedCornerShape(20.dp),
                    enableFrostLayer = true,
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = strings["chat.gateTitle"],
                            fontFamily = PlayfairDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            color = DeepForest
                        )
                        Text(
                            text = strings["chat.gateSub"],
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = CharcoalText.copy(alpha = 0.8f)
                        )

                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            label = { Text(strings["chat.name"]) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = DeepForest,
                                unfocusedBorderColor = WarmBorder
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("nesti_gate_name")
                        )

                        OutlinedTextField(
                            value = emailInput,
                            onValueChange = { emailInput = it },
                            label = { Text(strings["chat.email"]) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = DeepForest,
                                unfocusedBorderColor = WarmBorder
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("nesti_gate_email")
                        )

                        OutlinedTextField(
                            value = phoneInput,
                            onValueChange = { phoneInput = it },
                            label = { Text(strings["chat.phone"]) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = DeepForest,
                                unfocusedBorderColor = WarmBorder
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("nesti_gate_phone")
                        )

                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { consentChecked = !consentChecked }
                                .padding(vertical = 4.dp)
                                .testTag("nesti_gate_consent_row")
                        ) {
                            Checkbox(
                                checked = consentChecked,
                                onCheckedChange = { consentChecked = it },
                                colors = CheckboxDefaults.colors(checkedColor = DeepForest)
                            )
                            Text(
                                text = strings["ai.consentText"],
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                color = CharcoalText,
                                modifier = Modifier.padding(top = 10.dp, end = 8.dp)
                            )
                        }

                        if (!nestiState.error.isNullOrBlank()) {
                            Surface(
                                color = DangerSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ErrorOutline,
                                        contentDescription = null,
                                        tint = DangerRed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = nestiState.error,
                                        fontSize = 12.5.sp,
                                        color = DangerRed,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                onStartChat(nameInput, emailInput, phoneInput, consentChecked)
                            },
                            enabled = !nestiState.isStarting && consentChecked,
                            shape = RoundedCornerShape(99.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = HarvestGold,
                                contentColor = DeepForest
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("nesti_gate_start")
                        ) {
                            if (nestiState.isStarting) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = DeepForest,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                text = strings["chat.startChat"],
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                tint = ForestGreen,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(14.dp)
                            )
                            Text(
                                text = strings["chat.privacyNote"],
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                color = MutedSageText
                            )
                        }
                    }
                }
            }
        } else {
            // Active conversation transcript
            var messageInput by remember { mutableStateOf("") }

            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                items(nestiState.messages, key = { it.id }) { msg ->
                    ChatMessageItem(
                        message = msg,
                        onOpenProduct = onOpenProduct,
                        onOpenRecipes = onOpenRecipes,
                        onRequestAddToCart = { verifiedProduct ->
                            pendingAddProduct = verifiedProduct
                        }
                    )
                }

                if (nestiState.suggestions.isNotEmpty() && !nestiState.isSending) {
                    item {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            items(nestiState.suggestions) { chip ->
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = PureWhite,
                                    border = BorderStroke(1.dp, WarmBorder),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(99.dp))
                                        .clickable { onSendMessage(chip) }
                                        .testTag("nesti_suggestion_chip")
                                ) {
                                    Text(
                                        text = chip,
                                        color = DeepForest,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (nestiState.isSending) {
                    item {
                        GlassSurface(
                            variant = GlassVariant.Subtle,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = DeepForest,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = strings["ai.typing"],
                                    fontSize = 12.5.sp,
                                    color = DeepForest
                                )
                            }
                        }
                    }
                }

                if (!nestiState.error.isNullOrBlank()) {
                    item {
                        Surface(
                            color = DangerSurface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Text(
                                    text = nestiState.error,
                                    color = DangerRed,
                                    fontSize = 12.5.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                if (!nestiState.lastFailedText.isNullOrBlank()) {
                                    OutlinedButton(
                                        onClick = onRetryLastMessage,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = strings["ai.retry"],
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(strings["ai.retry"], fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Glass Chat Composer (leaves bottom space above the floating nav pill)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 86.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GlassFloatingBar(
                    variant = GlassVariant.Light,
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        androidx.compose.foundation.text.BasicTextField(
                            value = messageInput,
                            onValueChange = { messageInput = it },
                            maxLines = 4,
                            textStyle = TextStyle(color = CharcoalText, fontSize = 13.5.sp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(
                                onSend = {
                                    if (messageInput.isNotBlank() && !nestiState.isSending) {
                                        onSendMessage(messageInput)
                                        messageInput = ""
                                    }
                                }
                            ),
                            decorationBox = { inner ->
                                Box(modifier = Modifier.padding(vertical = 8.dp)) {
                                    if (messageInput.isEmpty()) {
                                        Text(
                                            text = strings["chat.placeholder"],
                                            color = MutedSageText,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    inner()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("nesti_composer_input")
                        )

                        Surface(
                            shape = CircleShape,
                            color = if (messageInput.isNotBlank() && !nestiState.isSending) DeepForest else WarmBorder,
                            modifier = Modifier.size(40.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    if (messageInput.isNotBlank() && !nestiState.isSending) {
                                        onSendMessage(messageInput)
                                        messageInput = ""
                                    }
                                },
                                enabled = messageInput.isNotBlank() && !nestiState.isSending,
                                modifier = Modifier.testTag("nesti_send_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = strings["chat.send"],
                                    tint = PureWhite,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = strings["chat.disclaimer"],
                    fontSize = 10.5.sp,
                    color = MutedSageText,
                    lineHeight = 14.sp,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }

    // Explicit confirmation dialog before adding a backend-recommended product to Cart
    pendingAddProduct?.let { product ->
        AlertDialog(
            onDismissRequest = { pendingAddProduct = null },
            containerColor = PureWhite,
            title = {
                Text(
                    text = strings["ai.confirmAddTitle"],
                    fontFamily = PlayfairDisplay,
                    fontWeight = FontWeight.Bold,
                    color = DeepForest
                )
            },
            text = {
                Text(
                    text = "${product.name} (${product.packSize}) — ${formatInr(product.effectivePrice)}\n${strings["ai.confirmAddBody"]}",
                    fontSize = 13.5.sp,
                    color = CharcoalText
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddVerifiedProductToCart(product)
                        pendingAddProduct = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DeepForest, contentColor = PureWhite)
                ) {
                    Text(strings["ai.confirm"])
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingAddProduct = null }) {
                    Text(strings["ai.cancel"], color = MutedSageText)
                }
            }
        )
    }
}

@Composable
private fun ChatMessageItem(
    message: NestiChatMessage,
    onOpenProduct: (String) -> Unit,
    onOpenRecipes: () -> Unit,
    onRequestAddToCart: (Product) -> Unit
) {
    val isUser = message.role == "user"
    Column(
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (isUser) {
            Surface(
                color = DeepForest,
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 4.dp),
                modifier = Modifier.widthIn(max = 310.dp)
            ) {
                Text(
                    text = message.text,
                    color = PureWhite,
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        } else {
            GlassSurface(
                variant = GlassVariant.Light,
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 4.dp),
                elevation = 3.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier.widthIn(max = 326.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = message.text,
                        color = CharcoalText,
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp
                    )

                    if (!message.ticketNumber.isNullOrBlank()) {
                        Surface(
                            color = HarvestGold.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, HarvestGold.copy(alpha = 0.5f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ConfirmationNumber,
                                    contentDescription = null,
                                    tint = DeepForest,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = message.ticketNumber,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = DeepForest
                                )
                            }
                        }
                    }
                }
            }

            // Real order summaries returned directly from backend Nesti response
            if (message.orders.isNotEmpty()) {
                message.orders.forEach { order ->
                    VerifiedOrderCard(order)
                }
            }

            // Strict rule: structured recommendation cards only appear when backend returns verified lists
            if (message.recommendedProducts.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(message.recommendedProducts, key = { it.slug }) { dto ->
                        BackendRecommendedProductCard(
                            dto = dto,
                            onOpenProduct = onOpenProduct,
                            onRequestAddToCart = onRequestAddToCart
                        )
                    }
                }
            }

            if (message.recommendedRecipes.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(message.recommendedRecipes, key = { it.slug }) { recipeDto ->
                        BackendRecommendedRecipeCard(
                            dto = recipeDto,
                            onOpenRecipes = onOpenRecipes
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VerifiedOrderCard(order: ApiChatOrderSummaryDto) {
    GlassSurface(
        variant = GlassVariant.Subtle,
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(12.dp),
        modifier = Modifier.widthIn(max = 310.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.LocalShipping,
                contentDescription = null,
                tint = DeepForest,
                modifier = Modifier.size(18.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${order.orderNumber} · ${order.status}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    color = DeepForest
                )
                Text(
                    text = "${formatInr(order.grandTotal)} · ETA ${order.eta}",
                    fontSize = 11.5.sp,
                    color = MutedSageText
                )
            }
        }
    }
}

@Composable
private fun BackendRecommendedProductCard(
    dto: ApiChatRecommendedProductDto,
    onOpenProduct: (String) -> Unit,
    onRequestAddToCart: (Product) -> Unit
) {
    val verifiedLocalProduct = remember(dto.slug) { CatalogData.productBySlug(dto.slug) }
    val strings = LocalAppStrings.current

    GlassSurface(
        variant = GlassVariant.Light,
        shape = RoundedCornerShape(16.dp),
        elevation = 4.dp,
        contentPadding = PaddingValues(10.dp),
        onClick = { onOpenProduct(dto.slug) },
        modifier = Modifier.width(188.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (verifiedLocalProduct != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = PureWhite,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                ) {
                    AssetImage(
                        uri = verifiedLocalProduct.imageUri,
                        contentDescription = dto.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp)
                    )
                }
            }
            Text(
                text = dto.name.ifBlank { verifiedLocalProduct?.name ?: dto.slug },
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp,
                color = CharcoalText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val priceToDisplay = dto.price ?: verifiedLocalProduct?.effectivePrice
            if (priceToDisplay != null) {
                Text(
                    text = "${formatInr(priceToDisplay)} · ${dto.packSize.ifBlank { verifiedLocalProduct?.packSize.orEmpty() }}",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp,
                    color = DeepForest
                )
            }
            if (verifiedLocalProduct != null && dto.inStock != false) {
                Button(
                    onClick = { onRequestAddToCart(verifiedLocalProduct) },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DeepForest, contentColor = PureWhite),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddShoppingCart,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(strings["common.addToCart"], fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun BackendRecommendedRecipeCard(
    dto: ApiChatRecommendedRecipeDto,
    onOpenRecipes: () -> Unit
) {
    GlassSurface(
        variant = GlassVariant.GoldTint,
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(12.dp),
        onClick = onOpenRecipes,
        modifier = Modifier.width(196.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.RestaurantMenu,
                    contentDescription = null,
                    tint = DeepForest,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = dto.mealCategory.ifBlank { "Odia Kitchen" },
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = DeepForest
                )
            }
            Text(
                text = dto.title,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = CharcoalText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (dto.summary.isNotBlank()) {
                Text(
                    text = dto.summary,
                    fontSize = 11.5.sp,
                    color = MutedSageText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
