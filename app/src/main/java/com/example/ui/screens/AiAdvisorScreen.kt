package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.LocalPpsuStatusColors
import com.example.viewmodel.AiAdvisorUiState

private data class QuickAnalysisPreset(
    val title: String,
    val subtitle: String,
    val prompt: String,
    val icon: ImageVector
)

private val QUICK_PRESETS = listOf(
    QuickAnalysisPreset(
        title = "Audit Disiplin & Absensi",
        subtitle = "Analisis keterlambatan, alfa, dan rekomendasi perbaikan",
        prompt = "Lakukan audit mendalam terhadap rekap absensi periode aktif. Identifikasi pola risiko kedisiplinan, bandingkan rasio hadir/terlambat/alfa, dan berikan 5 langkah operasional konkret untuk koordinator lapangan Kelurahan Petamburan.",
        icon = Icons.Default.FactCheck
    ),
    QuickAnalysisPreset(
        title = "Evaluasi Perpanjangan Kontrak",
        subtitle = "Prioritas kontrak PJLP mendekati berakhir & kelengkapan berkas",
        prompt = "Evaluasi kesiapan perpanjangan kontrak PJLP berdasarkan sisa masa kontrak, status SP aktif, dan kelengkapan biodata KTP/KK/BPJS. Susun prioritas tindakan administratif untuk 30 hari ke depan.",
        icon = Icons.Default.Description
    ),
    QuickAnalysisPreset(
        title = "Pemerataan Beban Zona RW",
        subtitle = "Deteksi zona RW kekurangan/kelebihan personil",
        prompt = "Analisis distribusi personil di seluruh zona RW Kelurahan Petamburan terhadap target kebutuhan. Rekomendasikan skema rotasi atau relokasi personil agar seluruh RW dan Posko tertangani seimbang.",
        icon = Icons.Default.Map
    ),
    QuickAnalysisPreset(
        title = "Draf Pembinaan & Evaluasi SP",
        subtitle = "Susun rekomendasi tindak lanjut SP1–SP3 secara objektif",
        prompt = "Tinjau seluruh Surat Peringatan (SP) aktif yang tercatat. Berikan panduan langkah pembinaan terukur, poin konseling bagi koordinator, serta draf singkat catatan evaluasi resmi untuk arsip Kelurahan Petamburan.",
        icon = Icons.Default.ReportProblem
    )
)

@Composable
fun AiAdvisorScreen(
    uiState: AiAdvisorUiState,
    onRunAnalysis: (title: String, question: String) -> Unit,
    onReset: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalPpsuStatusColors.current
    val clipboard = LocalClipboardManager.current
    var customQuestion by remember { mutableStateOf("") }
    val isBusy = uiState is AiAdvisorUiState.Loading || uiState is AiAdvisorUiState.Streaming

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, statusColors.cardBorder)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.secondary,
                                    MaterialTheme.colorScheme.primary
                                )
                            )
                        )
                        .padding(18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Psychology,
                                contentDescription = "Asisten AI SDM",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Asisten AI Analisis SDM",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = Color.White
                                )
                                Surface(
                                    color = Color.White.copy(alpha = 0.22f),
                                    contentColor = Color.White,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "High Thinking",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Penalaran mendalam berbasis data nyata personil, absensi, zona RW, kontrak, dan SP Kelurahan Petamburan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.92f)
                            )
                        }
                    }
                }
            }
        }

        // Quick Analysis Presets
        item {
            Text(
                text = "Analisis Cepat Berbasis Data Cloud",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                QUICK_PRESETS.forEachIndexed { idx, preset ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, statusColors.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isBusy) {
                                onRunAnalysis(preset.title, preset.prompt)
                            }
                            .testTag("ai_preset_$idx")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = preset.icon,
                                    contentDescription = preset.title,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = preset.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Custom Question Input
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, statusColors.cardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Tanya Khusus SDM Petamburan",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    OutlinedTextField(
                        value = customQuestion,
                        onValueChange = { customQuestion = it },
                        placeholder = { Text("Contoh: Buatkan draf laporan bulanan PPSU Petamburan untuk Lurah...") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_custom_question_input")
                    )
                    Button(
                        onClick = {
                            val q = customQuestion.trim()
                            if (q.isNotEmpty()) {
                                onRunAnalysis("Konsultasi SDM Kustom", q)
                            }
                        },
                        enabled = !isBusy && customQuestion.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("ai_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Analisis Mendalam Sekarang")
                    }
                }
            }
        }

        // Live Output Card
        when (uiState) {
            AiAdvisorUiState.Idle -> Unit
            is AiAdvisorUiState.Loading -> {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 3.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = uiState.promptTitle,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Sedang melakukan penalaran mendalam (High Thinking) pada data SDM Petamburan...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            is AiAdvisorUiState.Streaming -> {
                item {
                    AiOutputCard(
                        title = uiState.promptTitle,
                        badgeText = "Menulis...",
                        content = uiState.text,
                        onCopy = {
                            clipboard.setText(AnnotatedString(uiState.text))
                            onNotify("Hasil analisis disalin ke clipboard.")
                        },
                        onClear = null
                    )
                }
            }
            is AiAdvisorUiState.Success -> {
                item {
                    AiOutputCard(
                        title = uiState.promptTitle,
                        badgeText = if (uiState.usedFallback) "Mode Cepat" else "High Thinking",
                        content = uiState.text,
                        onCopy = {
                            clipboard.setText(AnnotatedString(uiState.text))
                            onNotify("Hasil analisis disalin ke clipboard.")
                        },
                        onClear = onReset
                    )
                }
            }
            is AiAdvisorUiState.Error -> {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = statusColors.dangerBg),
                        border = BorderStroke(1.dp, statusColors.danger)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Analisis Gagal — ${uiState.promptTitle}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = statusColors.dangerOnBg
                            )
                            Text(
                                text = uiState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = statusColors.dangerOnBg
                            )
                            Button(onClick = onReset) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Tutup")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiOutputCard(
    title: String,
    badgeText: String,
    content: String,
    onCopy: () -> Unit,
    onClear: (() -> Unit)?
) {
    val statusColors = LocalPpsuStatusColors.current
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    StatusPillBadge(
                        text = badgeText,
                        containerColor = statusColors.purpleBg,
                        contentColor = statusColors.purple
                    )
                }
                Row {
                    IconButton(onClick = onCopy) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Salin hasil")
                    }
                    if (onClear != null) {
                        IconButton(onClick = onClear) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reset analisis")
                        }
                    }
                }
            }
            Text(
                text = content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
