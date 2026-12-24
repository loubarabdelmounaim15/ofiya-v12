package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import com.example.localization.LocalLanguage
import com.example.localization.LocalStrings
import com.example.model.ChatMessage
import com.example.model.MessageSendStatus
import com.example.ui.components.OfiYaBrandLogo
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.Charcoal850
import com.example.ui.theme.Charcoal900
import com.example.ui.theme.Cream200
import com.example.ui.theme.Cream50
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.StatusError
import com.example.v5.ChatAttachmentHelper
import com.example.v5.PreparedPhotoAttachment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    chatTitle: String,
    chatSubtitle: String,
    phoneNumber: String,
    messages: List<ChatMessage>,
    currentUserId: String,
    currentUserName: String,
    hasMoreMessages: Boolean = false,
    isLoading: Boolean = false,
    isRealtimeConnected: Boolean = false,
    onBackClick: () -> Unit,
    onSendMessage: (String) -> Unit,
    onSendPhotoMessage: (suspend (caption: String, photo: PreparedPhotoAttachment) -> Result<Unit>)? = null,
    onLoadOlderMessages: () -> Unit = {},
    onRetryMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val language = LocalLanguage.current
    val timeLocale = remember(language.code) { Locale.forLanguageTag(language.code) }
    val scope = rememberCoroutineScope()
    val reducedMotion = LocalReducedMotion.current
    var textInput by remember { mutableStateOf("") }
    var pendingPhoto by remember { mutableStateOf<PreparedPhotoAttachment?>(null) }
    var isPreparingPhoto by remember { mutableStateOf(false) }
    var isUploadingPhoto by remember { mutableStateOf(false) }
    var photoErrorMsg by remember { mutableStateOf<String?>(null) }
    var enlargedPhotoUrl by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isPreparingPhoto = true
                val prepared = withContext(Dispatchers.IO) {
                    ChatAttachmentHelper.preparePickedPhoto(context, uri)
                }
                isPreparingPhoto = false
                if (prepared.isSuccess) {
                    pendingPhoto = prepared.getOrNull()
                    photoErrorMsg = null
                } else {
                    val reason = prepared.exceptionOrNull()?.message
                    val msg = when (reason) {
                        "too_large" -> strings.photoTooLargeError
                        "unsupported_mime" -> strings.photoUnsupportedFormatError
                        else -> strings.photoUploadError
                    }
                    photoErrorMsg = msg
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val hasFailedMessages = messages.any { it.sendStatus == MessageSendStatus.FAILED }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = chatTitle,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isRealtimeConnected) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(Color(0xFF4ADE80), CircleShape)
                                )
                            }
                        }
                        if (chatSubtitle.isNotEmpty()) {
                            Text(
                                text = chatSubtitle,
                                fontSize = 11.sp,
                                color = Cream200,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag("chat_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.back,
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    if (phoneNumber.isNotEmpty()) {
                        IconButton(onClick = {
                            val cleanPhone = phoneNumber.filter { it.isDigit() || it == '+' }
                            if (cleanPhone.isNotEmpty()) {
                                runCatching {
                                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleanPhone"))
                                    context.startActivity(intent)
                                }
                            }
                        }) {
                            Icon(
                                imageVector = Icons.Default.Phone,
                                contentDescription = strings.callCraftsman,
                                tint = AmberPrimary
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Charcoal900)
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (isPreparingPhoto) {
                        LinearProgressIndicator(
                            color = AmberPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                        )
                    }
                    photoErrorMsg?.let { err ->
                        Text(
                            text = err,
                            fontSize = 11.sp,
                            color = StatusError,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                        )
                    }
                    pendingPhoto?.let { attachment ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, top = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddAPhoto,
                                    contentDescription = null,
                                    tint = AmberPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.photoPreviewLabel,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${attachment.fileName} · ${ChatAttachmentHelper.formatFileSizeLabel(attachment.sizeBytes)}",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { pendingPhoto = null },
                                    enabled = !isUploadingPhoto
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = strings.cancel,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (onSendPhotoMessage != null) {
                            IconButton(
                                onClick = {
                                    photoPickerLauncher.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                                },
                                enabled = !isUploadingPhoto && !isPreparingPhoto,
                                modifier = Modifier.testTag("chat_attach_photo_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddAPhoto,
                                    contentDescription = strings.attachPhotoBtn,
                                    tint = AmberPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                        }

                        OutlinedTextField(
                            value = textInput,
                            onValueChange = { textInput = it },
                            placeholder = {
                                Text(
                                    text = strings.typeMessage,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_input"),
                            shape = RoundedCornerShape(20.dp),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                focusedIndicatorColor = AmberPrimary
                            ),
                            singleLine = true
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        IconButton(
                            onClick = {
                                val photoToSend = pendingPhoto
                                if (photoToSend != null && onSendPhotoMessage != null && !isUploadingPhoto) {
                                    val caption = textInput.trim()
                                    scope.launch {
                                        isUploadingPhoto = true
                                        photoErrorMsg = null
                                        val res = onSendPhotoMessage(caption, photoToSend)
                                        isUploadingPhoto = false
                                        if (res.isSuccess) {
                                            pendingPhoto = null
                                            textInput = ""
                                        } else {
                                            photoErrorMsg = strings.photoUploadError
                                        }
                                    }
                                } else if (textInput.isNotBlank() && !isUploadingPhoto) {
                                    onSendMessage(textInput.trim())
                                    textInput = ""
                                }
                            },
                            enabled = !isUploadingPhoto && !isPreparingPhoto && (textInput.isNotBlank() || pendingPhoto != null),
                            modifier = Modifier
                                .size(48.dp)
                                .background(AmberPrimary, CircleShape)
                                .testTag("chat_send_button")
                        ) {
                            if (isUploadingPhoto) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = strings.send,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
        ) {
            if (hasFailedMessages) {
                Surface(
                    color = StatusError.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.offlineQueueBanner,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = StatusError,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (hasMoreMessages) {
                    item(key = "load_older_header") {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            OutlinedButton(
                                onClick = onLoadOlderMessages,
                                enabled = !isLoading,
                                shape = RoundedCornerShape(14.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("chat_load_older_button")
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        color = AmberPrimary,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text(
                                    text = strings.loadOlderMessagesBtn,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                if (messages.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            OfiYaBrandLogo(
                                size = 72.dp,
                                borderWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = strings.emptyChat,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                items(messages, key = { it.id }, contentType = { "message" }) { msg ->
                    val isMe = msg.senderId == currentUserId && currentUserId.isNotBlank()
                    val timeStr = remember(msg.timestampMillis, timeLocale) {
                        if (msg.timestampMillis <= 0L) ""
                        else SimpleDateFormat("HH:mm", timeLocale).format(Date(msg.timestampMillis))
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (!reducedMotion) Modifier.animateItem() else Modifier),
                        horizontalAlignment = if (isMe) Alignment.End else Alignment.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(
                                topStart = 16.dp,
                                topEnd = 16.dp,
                                bottomStart = if (isMe) 16.dp else 4.dp,
                                bottomEnd = if (isMe) 4.dp else 16.dp
                            ),
                            color = when {
                                msg.sendStatus == MessageSendStatus.FAILED -> Color(0xFFB91C1C)
                                isMe -> AmberPrimary
                                else -> Charcoal850
                            },
                            shadowElevation = 1.dp,
                            modifier = Modifier.widthIn(max = 285.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                if (!isMe && msg.senderName.isNotBlank()) {
                                    Text(
                                        text = msg.senderName,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AmberPrimary
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                }
                                if (msg.attachmentUrl.isNotBlank()) {
                                    val imageModel = remember(msg.attachmentUrl) {
                                        ChatAttachmentHelper.cachedImageRequest(context, msg.attachmentUrl)
                                    }
                                    SubcomposeAsyncImage(
                                        model = imageModel,
                                        contentDescription = strings.photoViewFullDesc,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 120.dp, max = 210.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { enlargedPhotoUrl = msg.attachmentUrl }
                                    )
                                    if (msg.text.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                    }
                                }
                                if (msg.text.isNotBlank()) {
                                    Text(
                                        text = msg.text,
                                        fontSize = 13.sp,
                                        color = if (isMe) Color.White else Cream50,
                                        lineHeight = 17.sp
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.align(Alignment.End),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (timeStr.isNotBlank()) {
                                        Text(
                                            text = timeStr,
                                            fontSize = 10.sp,
                                            color = if (isMe) Color.White.copy(alpha = 0.8f) else Cream200.copy(alpha = 0.8f),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    if (isMe) {
                                        when (msg.sendStatus) {
                                            MessageSendStatus.SENDING -> {
                                                Text(
                                                    text = strings.sendingLabel,
                                                    fontSize = 10.sp,
                                                    color = Color.White.copy(alpha = 0.8f)
                                                )
                                            }
                                            MessageSendStatus.SENT -> {
                                                Icon(
                                                    imageVector = if (msg.isRead) Icons.Default.DoneAll else Icons.Default.Done,
                                                    contentDescription = if (msg.isRead) strings.readReceiptRead else strings.readReceiptSent,
                                                    tint = if (msg.isRead) Color(0xFFDCFCE7) else Color.White.copy(alpha = 0.85f),
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                            MessageSendStatus.FAILED -> Unit
                                        }
                                    }
                                }
                            }
                        }

                        if (isMe && msg.sendStatus == MessageSendStatus.FAILED) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFFEE2E2),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { onRetryMessage(msg.id) }
                                    .testTag("chat_retry_${msg.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = strings.retrySendBtn,
                                        tint = StatusError,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "${strings.sendFailedLabel} • ${strings.retrySendBtn}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = StatusError,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    enlargedPhotoUrl?.let { url ->
        Dialog(
            onDismissRequest = { enlargedPhotoUrl = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f))
                    .clickable { enlargedPhotoUrl = null },
                contentAlignment = Alignment.Center
            ) {
                SubcomposeAsyncImage(
                    model = ChatAttachmentHelper.cachedImageRequest(context, url),
                    contentDescription = strings.photoViewFullDesc,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .padding(16.dp)
                )
                IconButton(
                    onClick = { enlargedPhotoUrl = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = strings.close,
                        tint = Color.White
                    )
                }
            }
        }
    }
}
