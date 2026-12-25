package com.example.ui.screens.more

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Message
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.RequestQuote
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.company.AesoltecInfo
import com.example.domain.company.LegalSection
import com.example.ui.components.InfoPill
import com.example.ui.theme.JetBrainsMono

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InfoPageScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("info_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Retour",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        content = content,
    )
}

@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onOpenContact: () -> Unit,
    onOpenServices: () -> Unit,
    modifier: Modifier = Modifier,
) {
    InfoPageScaffold(title = "À propos", onBack = onBack, modifier = modifier) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = AesoltecInfo.APP_NAME,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                InfoPill(
                                    text = "v${AesoltecInfo.APP_VERSION}",
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                )
                            }
                            Text(
                                text = AesoltecInfo.SIGNATURE,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "Application Android hors ligne d'importation, de mise en page PDF A4, d'impression, de suivi des ventes et d'archivage sécurisé de tickets Wi-Fi.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                item {
                    InfoBlockCard(title = "Éditeur") {
                        Text(AesoltecInfo.COMPANY_NAME, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Outlined.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(AesoltecInfo.LOCATION, style = MaterialTheme.typography.bodyMedium)
                        }
                        Text(
                            text = "Tél. : ${AesoltecInfo.PHONE_PRIMARY} / ${AesoltecInfo.PHONE_SECONDARY}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                        )
                        Text(
                            text = "E-mail : ${AesoltecInfo.EMAIL}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                item {
                    InfoBlockCard(title = "Engagements techniques") {
                        Text("• 100 % hors ligne — aucune permission INTERNET.", style = MaterialTheme.typography.bodyMedium)
                        Text("• Police libre à chasse fixe (JetBrains Mono) avec ligatures désactivées pour la lisibilité des codes.", style = MaterialTheme.typography.bodyMedium)
                        Text("• Migrations Room préservant les données existantes et sauvegardes de sécurité avant restauration.", style = MaterialTheme.typography.bodyMedium)
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onOpenServices,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("about_services_button"),
                        ) {
                            Icon(Icons.Outlined.Business, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Nos services")
                        }
                        OutlinedButton(
                            onClick = onOpenContact,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("about_contact_button"),
                        ) {
                            Icon(Icons.Outlined.Call, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Contact")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ServicesScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    InfoPageScaffold(title = "Nos services", onBack = onBack, modifier = modifier) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text(
                        text = "${AesoltecInfo.COMPANY_NAME} — ${AesoltecInfo.LOCATION}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(AesoltecInfo.specialties) { item ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                RoundedCornerShape(16.dp),
                            ),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = item.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(
                                onClick = {
                                    val prefill = "Bonjour AESOLTEC AFRIQUE,\nJe souhaite un devis pour : ${item.title}.\nMerci de me recontacter."
                                    AesoltecInfo.openWhatsApp(context, AesoltecInfo.PHONE_PRIMARY_DIGITS, prefill)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("service_quote_${item.title.lowercase().take(12).replace(" ", "_")}"),
                            ) {
                                Icon(Icons.Outlined.RequestQuote, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Demander un devis")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ContactScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    InfoPageScaffold(title = "Contact", onBack = onBack, modifier = modifier) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    InfoBlockCard(title = AesoltecInfo.COMPANY_NAME) {
                        Text(AesoltecInfo.LOCATION, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "Ligne 1 : ${AesoltecInfo.PHONE_PRIMARY}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                        )
                        Text(
                            text = "Ligne 2 : ${AesoltecInfo.PHONE_SECONDARY}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                        )
                        Text(
                            text = "E-mail : ${AesoltecInfo.EMAIL}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                item {
                    InfoBlockCard(title = "Appeler ou envoyer un SMS") {
                        ContactActionRow(
                            label = "Appeler ${AesoltecInfo.PHONE_PRIMARY}",
                            icon = Icons.Outlined.Call,
                            onClick = { AesoltecInfo.dialPhone(context, AesoltecInfo.PHONE_PRIMARY) },
                            testTag = "contact_call_1",
                        )
                        ContactActionRow(
                            label = "Appeler ${AesoltecInfo.PHONE_SECONDARY}",
                            icon = Icons.Outlined.Call,
                            onClick = { AesoltecInfo.dialPhone(context, AesoltecInfo.PHONE_SECONDARY) },
                            testTag = "contact_call_2",
                        )
                        ContactActionRow(
                            label = "SMS ${AesoltecInfo.PHONE_PRIMARY}",
                            icon = Icons.Outlined.Sms,
                            onClick = { AesoltecInfo.sendSms(context, AesoltecInfo.PHONE_PRIMARY) },
                            testTag = "contact_sms_1",
                        )
                    }
                }

                item {
                    InfoBlockCard(title = "WhatsApp, E-mail & partage") {
                        ContactActionRow(
                            label = "WhatsApp (${AesoltecInfo.PHONE_PRIMARY})",
                            icon = Icons.Outlined.Chat,
                            onClick = { AesoltecInfo.openWhatsApp(context, AesoltecInfo.PHONE_PRIMARY_DIGITS) },
                            testTag = "contact_whatsapp_1",
                        )
                        ContactActionRow(
                            label = "WhatsApp (${AesoltecInfo.PHONE_SECONDARY})",
                            icon = Icons.AutoMirrored.Outlined.Message,
                            onClick = { AesoltecInfo.openWhatsApp(context, AesoltecInfo.PHONE_SECONDARY_DIGITS) },
                            testTag = "contact_whatsapp_2",
                        )
                        ContactActionRow(
                            label = "Envoyer un e-mail",
                            icon = Icons.Outlined.Email,
                            onClick = { AesoltecInfo.sendEmail(context) },
                            testTag = "contact_email",
                        )
                        Button(
                            onClick = {
                                AesoltecInfo.shareText(
                                    context,
                                    "Fiche ${AesoltecInfo.COMPANY_NAME}",
                                    AesoltecInfo.shareCardText,
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("contact_share_card"),
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Partager la fiche entreprise")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactActionRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    testTag: String,
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(testTag),
    ) {
        Icon(icon, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(label)
    }
}

@Composable
fun HelpScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    InfoPageScaffold(title = "Aide & FAQ", onBack = onBack, modifier = modifier) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text("Guide rapide", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                items(AesoltecInfo.helpSteps) { section ->
                    SectionCard(section = section)
                }
                item {
                    Text(
                        "Questions fréquentes & dépannage",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                items(AesoltecInfo.helpFaqs) { faq ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                RoundedCornerShape(16.dp),
                            ),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(faq.question, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = faq.answer,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LegalDocScreen(
    title: String,
    sections: List<LegalSection>,
    onBack: () -> Unit,
    showAcceptButton: Boolean = false,
    onAccept: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    InfoPageScaffold(title = title, onBack = onBack, modifier = modifier) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("legal_draft_notice"),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Gavel,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Text(
                                text = AesoltecInfo.LEGAL_DRAFT_NOTICE,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }

                items(sections) { section ->
                    SectionCard(section = section)
                }

                if (showAcceptButton && onAccept != null) {
                    item {
                        Button(
                            onClick = onAccept,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("legal_accept_button"),
                        ) {
                            Icon(Icons.Outlined.VerifiedUser, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("J'ai lu et j'accepte")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoBlockCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                RoundedCornerShape(18.dp),
            ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun SectionCard(section: LegalSection) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                RoundedCornerShape(16.dp),
            ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(section.heading, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                text = section.body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
