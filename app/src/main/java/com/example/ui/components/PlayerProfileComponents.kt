package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.LocalProfilePhotoStore
import com.example.data.PlayerProfile
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CreamMuted
import com.example.ui.theme.CreamText
import com.example.ui.theme.DividerSubtle
import com.example.ui.theme.EmeraldPositive
import com.example.ui.theme.FeltCard
import com.example.ui.theme.FeltDeep
import com.example.ui.theme.OnBrass
import com.example.ui.theme.ScoreNumberStyle
import com.example.ui.theme.TeakDark
import com.example.ui.theme.TeakMid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ProfileAvatarView(
    profile: PlayerProfile,
    size: Dp,
    borderColor: Color = BrassGoldBright,
    modifier: Modifier = Modifier,
) {
    val photoBitmap by produceState<Bitmap?>(initialValue = null, key1 = profile.localPhotoPath) {
        value = withContext(Dispatchers.IO) {
            LocalProfilePhotoStore.loadBitmap(profile.localPhotoPath)
        }
    }

    val presetRes = when (profile.avatarPresetId) {
        1 -> R.drawable.img_avatar_siti
        2 -> R.drawable.img_avatar_raka
        3 -> R.drawable.img_avatar_budi
        else -> null
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(TeakDark)
            .border(2.dp, borderColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        when {
            photoBitmap != null -> Image(
                bitmap = photoBitmap!!.asImageBitmap(),
                contentDescription = "Foto profil ${profile.displayName}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size).clip(CircleShape),
            )

            presetRes != null -> Image(
                painter = painterResource(id = presetRes),
                contentDescription = "Avatar ${profile.displayName}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size).clip(CircleShape),
            )

            else -> Text(
                text = profile.displayName.firstOrNull()?.uppercase() ?: "P",
                style = MaterialTheme.typography.titleLarge.copy(
                    color = BrassGoldBright,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = (size.value * 0.42f).sp,
                ),
            )
        }
    }
}

@Composable
fun PlayerProfileCard(
    profile: PlayerProfile,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = FeltCard.copy(alpha = 0.92f),
        border = BorderStroke(1.2.dp, BrassGold.copy(alpha = 0.42f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onEditClick),
            ) {
                ProfileAvatarView(profile = profile, size = 50.dp)
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = profile.displayName,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = BrassGoldBright,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = FeltDeep.copy(alpha = 0.8f),
                        border = BorderStroke(1.dp, EmeraldPositive.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                if (profile.playerCode.isNotBlank()) {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Kode Pemain", profile.playerCode))
                                    copied = true
                                }
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = profile.playerCode.ifBlank { "DG-..." },
                                style = ScoreNumberStyle.copy(
                                    fontSize = 11.sp,
                                    color = EmeraldPositive,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "Salin kode unik",
                                tint = EmeraldPositive,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                    }
                    if (copied) {
                        Text(
                            text = "Tersalin",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = EmeraldPositive,
                                fontSize = 10.sp,
                            ),
                        )
                    }
                }
            }

            IconButton(
                onClick = onEditClick,
                modifier = Modifier.testTag("edit_profile_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = "Ubah nama & foto",
                    tint = BrassGoldBright,
                )
            }
        }
    }
}

@Composable
fun EditPlayerProfileDialog(
    profile: PlayerProfile,
    onSave: (nickname: String, avatarPresetId: Int, localPhotoPath: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var nameInput by remember(profile.nickname) { mutableStateOf(profile.nickname.ifBlank { "Pemain" }) }
    var selectedPreset by remember(profile.avatarPresetId) { mutableIntStateOf(profile.avatarPresetId) }
    var photoPath by remember(profile.localPhotoPath) { mutableStateOf(profile.localPhotoPath) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = LocalProfilePhotoStore.saveFromUri(context, uri)
                if (saved != null) {
                    photoPath = saved
                }
            }
        }
    }

    val previewProfile = PlayerProfile(
        nickname = nameInput,
        playerCode = profile.playerCode,
        avatarPresetId = selectedPreset,
        localPhotoPath = photoPath,
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = FeltCard,
            border = BorderStroke(1.5.dp, BrassGold.copy(alpha = 0.6f)),
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Profil Pemain",
                        style = MaterialTheme.typography.titleLarge.copy(color = BrassGoldBright),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Tutup", tint = CreamMuted)
                    }
                }

                ProfileAvatarView(profile = previewProfile, size = 78.dp)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            }
                            .testTag("pick_profile_photo_button"),
                        shape = RoundedCornerShape(12.dp),
                        color = TeakMid,
                        border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.6f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Filled.AddAPhoto, null, tint = BrassGoldBright, modifier = Modifier.size(16.dp))
                            Text("Pilih Foto", color = BrassGoldBright, style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    if (photoPath.isNotBlank()) {
                        TextButton(
                            onClick = {
                                LocalProfilePhotoStore.clear(context)
                                photoPath = ""
                            },
                        ) {
                            Icon(Icons.Filled.DeleteOutline, null, tint = CoralAlert, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Hapus", color = CoralAlert, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                // Preset avatars row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    val labels = listOf("Inisial", "Siti", "Raka", "Budi")
                    labels.forEachIndexed { id, label ->
                        val active = photoPath.isBlank() && selectedPreset == id
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    selectedPreset = id
                                    photoPath = ""
                                }
                                .padding(4.dp),
                        ) {
                            ProfileAvatarView(
                                profile = PlayerProfile(nickname = nameInput, avatarPresetId = id),
                                size = 40.dp,
                                borderColor = if (active) BrassGoldBright else DividerSubtle,
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (active) BrassGoldBright else CreamMuted,
                                    fontSize = 10.sp,
                                ),
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it.take(20) },
                    label = { Text("Nama Panggilan", color = CreamMuted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BrassGoldBright,
                        unfocusedBorderColor = BrassGold.copy(alpha = 0.4f),
                        focusedTextColor = CreamText,
                        unfocusedTextColor = CreamText,
                        cursorColor = BrassGoldBright,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_name_input"),
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = FeltDeep.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, EmeraldPositive.copy(alpha = 0.4f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "Kode Unik Aplikasi",
                                style = MaterialTheme.typography.labelMedium.copy(color = CreamMuted),
                            )
                            Text(
                                text = profile.playerCode.ifBlank { "DG-..." },
                                style = ScoreNumberStyle.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldPositive,
                                ),
                            )
                        }
                        Text(
                            text = "Tetap",
                            style = MaterialTheme.typography.labelMedium.copy(color = CreamMuted),
                        )
                    }
                }

                Button(
                    onClick = {
                        onSave(nameInput.trim().ifBlank { "Pemain" }, selectedPreset, photoPath)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_profile_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = OnBrass),
                ) {
                    Text("Simpan Profil", fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}
