package com.fearmikey.projectreporter.ui.screen

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import com.fearmikey.projectreporter.ui.component.VerticalScrollbar
import com.fearmikey.projectreporter.ui.viewmodel.MainViewModel
import com.fearmikey.projectreporter.util.RoleLabels

private const val PAGE_COUNT = 3
private const val SETUP_PAGE = PAGE_COUNT - 1

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProfileSetupScreen(
    onProfileCreated: () -> Unit,
    viewModel: MainViewModel = hiltViewModel()
) {
    val currentProfile by viewModel.profile.collectAsStateWithLifecycle()

    // Saveable, so typed details survive rotation and paging back and forth.
    var name by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var company by rememberSaveable { mutableStateOf("") }
    var role by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(currentProfile) {
        currentProfile?.let { p ->
            if (name.isEmpty() && p.engineerName.isNotBlank()) {
                name = p.engineerName
            }
            if (phone.isEmpty() && p.engineerPhone.isNotBlank()) {
                phone = p.engineerPhone
            }
            if (company.isEmpty() && p.company.isNotBlank()) {
                company = p.company
            }
            if (role.isEmpty() && p.role.isNotBlank()) {
                role = p.role
            }
        }
    }

    val pagerState = rememberPagerState(pageCount = { PAGE_COUNT })
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    fun goToPage(page: Int) {
        coroutineScope.launch { pagerState.animateScrollToPage(page) }
    }

    fun complete() {
        if (name.isNotBlank()) {
            viewModel.saveProfile(name, phone, company, role)
            onProfileCreated()
        }
    }

    // System Back steps back through the pages instead of leaving setup (and losing what was typed).
    BackHandler(enabled = pagerState.currentPage > 0) {
        goToPage(pagerState.currentPage - 1)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f)
        ) { page ->
            when (page) {
                0 -> WelcomePage()
                1 -> FeaturesPage()
                else -> SetupPage(
                    name = name,
                    onNameChange = { name = it },
                    phone = phone,
                    onPhoneChange = { phone = it },
                    company = company,
                    onCompanyChange = { company = it },
                    role = role,
                    onRoleChange = { role = it },
                    onBuyCoffeeClick = {
                        val intent = Intent(Intent.ACTION_VIEW, "https://buymeacoffee.com/ximw7nxi1j".toUri())
                        context.startActivity(intent)
                    }
                )
            }
        }

        HorizontalDivider()

        // Pager indicators
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .semantics { contentDescription = "Page ${pagerState.currentPage + 1} of $PAGE_COUNT" },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(PAGE_COUNT) { iteration ->
                val color = if (pagerState.currentPage == iteration) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)
                Box(
                    modifier = Modifier
                        .padding(4.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(color)
                )
            }
        }

        // Navigation buttons: always visible, including "Let's Go!" on the last page.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (pagerState.currentPage > 0) {
                TextButton(onClick = { goToPage(pagerState.currentPage - 1) }) {
                    Text("Back", maxLines = 1)
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            if (pagerState.currentPage < SETUP_PAGE) {
                Button(onClick = { goToPage(pagerState.currentPage + 1) }) {
                    Text("Next", maxLines = 1)
                }
            } else {
                Button(
                    onClick = ::complete,
                    enabled = name.isNotBlank()
                ) {
                    Text("Let's Go!", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** A page body that scrolls when large text makes it taller than the screen. */
@Composable
private fun ScrollingPage(content: @Composable ColumnScope.() -> Unit) {
    val scrollState = rememberScrollState()
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                // At least one screen tall, so short pages stay vertically centered.
                .heightIn(min = maxHeight)
                .padding(horizontal = 32.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            content = content
        )
        VerticalScrollbar(scrollState, Modifier.padding(vertical = 24.dp))
    }
}

@Composable
fun WelcomePage() {
    ScrollingPage {
        Icon(
            imageVector = Icons.Default.Lock,
            contentDescription = null,
            modifier = Modifier.size(100.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Welcome to ProjectReporter",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Your private, offline-first, completely Free and Open Source Software (FOSS) tool for creating site reports.",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun FeaturesPage() {
    ScrollingPage {
        Text(
            text = "Everything You Need",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(32.dp))

        FeatureRow(Icons.Default.CameraAlt, "Burn-in Watermarks", "Automatically stamp GPS, project name, and timestamps directly on your photos.")
        Spacer(modifier = Modifier.height(24.dp))
        FeatureRow(Icons.Default.Share, "Easy Exports", "Export directly to beautiful PDF or Word documents instantly.")
        Spacer(modifier = Modifier.height(24.dp))
        FeatureRow(Icons.Default.Lock, "No Tracking", "No proprietary dependencies. No cloud sync required. Your data stays on your device.")
    }
}

@Composable
fun FeatureRow(icon: ImageVector, title: String, desc: String) {
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(32.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
            Text(desc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun SetupPage(
    name: String,
    onNameChange: (String) -> Unit,
    phone: String = "",
    onPhoneChange: (String) -> Unit = {},
    company: String,
    onCompanyChange: (String) -> Unit,
    role: String,
    onRoleChange: (String) -> Unit,
    onBuyCoffeeClick: () -> Unit
) {
    ScrollingPage {
        Icon(
            imageVector = Icons.Default.Person,
            contentDescription = null,
            modifier = Modifier.size(80.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Who are you?",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Set your name and details to be used in reports.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(32.dp))
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text(RoleLabels.YOUR_NAME) },
            supportingText = { Text("Required") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = phone,
            onValueChange = onPhoneChange,
            label = { Text(RoleLabels.YOUR_PHONE) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone)
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
            value = role,
            onValueChange = onRoleChange,
            label = { Text("Your role or title") },
            placeholder = { Text("e.g. Inspector") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
            value = company,
            onValueChange = onCompanyChange,
            label = { Text("Company") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Spacer(modifier = Modifier.height(32.dp))

        // Buy me a coffee link
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onBuyCoffeeClick() },
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Coffee, contentDescription = null, tint = Color(0xFFFF813F))
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text("Support the Developer", fontWeight = FontWeight.Bold)
                    Text("Buy me a coffee if you like the app!", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
