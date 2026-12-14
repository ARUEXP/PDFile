package com.smartpdf.reader.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.smartpdf.reader.engine.PdfAnnotationExporter
import com.smartpdf.reader.engine.PdfDocumentManager
import com.smartpdf.reader.engine.PdfFileItem
import com.smartpdf.reader.engine.PdfPasswordRequiredException
import com.smartpdf.reader.engine.StoragePdfScanner
import com.smartpdf.reader.model.DarkModeEngine
import com.smartpdf.reader.ui.components.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainReaderScreen(
    pdfManager: PdfDocumentManager,
    initialUri: Uri? = null,
    isOpenedFromExternalIntent: Boolean = false,
    volumeScrollEvent: Pair<Long, Int>? = null,
    onCloseApp: () -> Unit = {},
    onSetSystemBarsVisible: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var totalPages by remember { mutableStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    var showHomeSearchBar by remember { mutableStateOf(false) }

    // Themes: Smart OLED Dark (default) and Original Light
    var darkModeEngine by remember { mutableStateOf(DarkModeEngine.OFF) }

    // Shadow Removal filter toggle (removes shadows from scanned / photographed pages)
    var removeShadows by remember { mutableStateOf(false) }

    // Full screen toggle (tap anywhere on document to toggle)
    var isFullScreen by remember { mutableStateOf(false) }

    // System Status Bar visibility toggle in non-fullscreen mode
    var showStatusBar by remember { mutableStateOf(true) }

    // Update Android system status bar visibility whenever fullscreen or toggle changes
    LaunchedEffect(isFullScreen, showStatusBar) {
        val shouldShow = !isFullScreen && showStatusBar
        onSetSystemBarsVisible(shouldShow)
    }

    // Storage PDF Scanner state
    val scannedPdfs = remember { mutableStateListOf<PdfFileItem>() }
    var isScanningStorage by remember { mutableStateOf(false) }
    var hasScannedStorage by remember { mutableStateOf(false) }

    // Check if All Files Access is granted
    val hasStoragePermission = remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Environment.isExternalStorageManager()
            } else {
                androidx.core.content.ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.READ_EXTERNAL_STORAGE
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            }
        )
    }

    // Function to scan storage for PDFs
    val triggerStorageScan: () -> Unit = {
        coroutineScope.launch {
            isScanningStorage = true
            val results = StoragePdfScanner.scanStorageForPdfs(context)
            scannedPdfs.clear()
            scannedPdfs.addAll(results)
            isScanningStorage = false
            hasScannedStorage = true
        }
    }

    // Modern All-Files-Access launcher (Android 11 / API 30+)
    val manageStorageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            hasStoragePermission.value = Environment.isExternalStorageManager()
        }
        triggerStorageScan()
    }

    // Legacy Storage permission launcher (Android 10 and below)
    val legacyStoragePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasStoragePermission.value = granted
        triggerStorageScan()
    }

    val requestStoragePermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
                manageStorageLauncher.launch(intent)
            } catch (e: Exception) {
                val intent = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                manageStorageLauncher.launch(intent)
            }
        } else {
            legacyStoragePermissionLauncher.launch(android.Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    // Auto-scan or request on app start when no initial PDF is loaded
    LaunchedEffect(Unit) {
        if (initialUri == null && !hasScannedStorage) {
            if (hasStoragePermission.value) {
                triggerStorageScan()
            } else {
                requestStoragePermission()
            }
        }
    }

    // System Back Button handler when reading a PDF
    BackHandler(enabled = totalPages > 0) {
        if (isOpenedFromExternalIntent) {
            onCloseApp()
        } else {
            totalPages = 0
            pdfManager.close()
        }
    }

    // 3x2 Grid More Options Menu state
    var showMoreMenu by remember { mutableStateOf(false) }

    // Dialog states
    var showReorderDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showSearchDialog by remember { mutableStateOf(false) }
    var searchResults by remember { mutableStateOf<List<Int>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var passwordPromptUri by remember { mutableStateOf<Uri?>(null) }
    var wrongPasswordAttempt by remember { mutableStateOf(false) }
    var nightDimLevel by remember { mutableFloatStateOf(0f) }
    var showDimmerSlider by remember { mutableStateOf(false) }
    var isAutoScrolling by remember { mutableStateOf(false) }

    // Zoom & Pan state with fluid 1:1 finger tracking
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    val verticalListState = rememberLazyListState()

    // Hands-free Auto-Scroll loop
    LaunchedEffect(isAutoScrolling, totalPages) {
        if (isAutoScrolling && totalPages > 0) {
            while (isAutoScrolling) {
                verticalListState.dispatchRawDelta(1.8f)
                delay(16)
            }
        }
    }

    // Smart coverage tracking: find the page that occupies the most vertical space on screen!
    val currentMostVisiblePage by remember {
        derivedStateOf {
            val layoutInfo = verticalListState.layoutInfo
            val visibleItems = layoutInfo.visibleItemsInfo
            if (visibleItems.isEmpty()) {
                0
            } else {
                val viewportStart = layoutInfo.viewportStartOffset
                val viewportEnd = layoutInfo.viewportEndOffset

                var maxCoverage = -1
                var bestPageIndex = visibleItems.first().index

                for (item in visibleItems) {
                    val itemTop = item.offset
                    val itemBottom = item.offset + item.size
                    val visibleTop = Math.max(itemTop, viewportStart)
                    val visibleBottom = Math.min(itemBottom, viewportEnd)
                    val coverage = Math.max(0, visibleBottom - visibleTop)

                    if (coverage > maxCoverage) {
                        maxCoverage = coverage
                        bestPageIndex = item.index
                    }
                }
                bestPageIndex
            }
        }
    }

    // Save reading position when user leaves or scrolls
    LaunchedEffect(currentMostVisiblePage, totalPages) {
        if (totalPages > 0) {
            pdfManager.saveLastReadPage(currentMostVisiblePage)
        }
    }

    // Volume-key smooth scrolling
    LaunchedEffect(volumeScrollEvent) {
        if (volumeScrollEvent != null && totalPages > 0) {
            val dir = volumeScrollEvent.second
            verticalListState.animateScrollBy(dir * 650f)
        }
    }

    val loadPdfWithPassword: (Uri, String?) -> Unit = { targetUri, password ->
        coroutineScope.launch {
            isLoading = true
            val result = pdfManager.openDocument(targetUri, password)
            if (result.isSuccess) {
                passwordPromptUri = null
                wrongPasswordAttempt = false
                totalPages = result.getOrNull() ?: 0
                scale = 1f
                offset = Offset.Zero
                // Feature 1: Restore last saved reading position automatically!
                val lastPage = pdfManager.getLastReadPage()
                if (lastPage in 0 until totalPages && lastPage > 0) {
                    verticalListState.scrollToItem(lastPage)
                }
            } else {
                val err = result.exceptionOrNull()
                if (err is PdfPasswordRequiredException) {
                    passwordPromptUri = targetUri
                    wrongPasswordAttempt = err.wrongPassword
                } else {
                    Toast.makeText(context, "Cannot open PDF: ${err?.message}", Toast.LENGTH_LONG).show()
                }
            }
            isLoading = false
        }
    }

    val loadPdfFromUri: (Uri) -> Unit = { targetUri ->
        loadPdfWithPassword(targetUri, null)
    }

    LaunchedEffect(initialUri) {
        if (initialUri != null) {
            loadPdfFromUri(initialUri)
        }
    }

    val openPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            loadPdfFromUri(uri)
        }
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                isLoading = true
                val success = withContext(Dispatchers.IO) {
                    try {
                        val outputStream: OutputStream? = context.contentResolver.openOutputStream(uri)
                        if (outputStream != null) {
                            val renderedList = mutableListOf<Bitmap>()
                            for (i in 0 until totalPages) {
                                val bm = pdfManager.renderPage(i, 1600, 2600, DarkModeEngine.OFF)
                                if (bm != null) renderedList.add(bm)
                            }
                            val res = PdfAnnotationExporter.exportAnnotatedPdf(renderedList, emptyMap(), outputStream)
                            outputStream.close()
                            res
                        } else false
                    } catch (e: Exception) {
                        e.printStackTrace()
                        false
                    }
                }
                isLoading = false
                if (success) {
                    Toast.makeText(context, "PDF saved successfully!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Failed to save PDF", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Scaffold(
        topBar = {
            AnimatedVisibility(
                visible = !isFullScreen && totalPages > 0,
                enter = fadeIn(tween(250)) + expandVertically(tween(250)),
                exit = fadeOut(tween(200)) + shrinkVertically(tween(200))
            ) {
                TopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                if (isOpenedFromExternalIntent) {
                                    onCloseApp()
                                } else {
                                    // Return to in-app PDF browser
                                    totalPages = 0
                                    pdfManager.close()
                                }
                            }
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = if (isOpenedFromExternalIntent) "Exit" else "Back to Explorer",
                                tint = Color.White
                            )
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = pdfManager.documentTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 1
                            )
                            Text(
                                text = "${currentMostVisiblePage + 1} / $totalPages • ${darkModeEngine.displayName}${if (removeShadows) " • Shadows Off" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (darkModeEngine == DarkModeEngine.SMART_OLED) Color.White else Color.Gray
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            darkModeEngine = if (darkModeEngine == DarkModeEngine.SMART_OLED) {
                                DarkModeEngine.OFF
                            } else {
                                DarkModeEngine.SMART_OLED
                            }
                            pdfManager.clearCache()
                        }) {
                            Icon(
                                if (darkModeEngine == DarkModeEngine.SMART_OLED) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = if (darkModeEngine == DarkModeEngine.SMART_OLED) "Switch to Light Theme" else "Switch to Dark Theme",
                                tint = if (darkModeEngine == DarkModeEngine.SMART_OLED) Color(0xFF64B5F6) else Color.White
                            )
                        }
                        Box {
                            IconButton(onClick = { showMoreMenu = true }) {
                                Icon(
                                    Icons.Default.MoreVert,
                                    contentDescription = "More Options",
                                    tint = Color.White
                                )
                            }

                            // 2x2 Grid Popup Menu
                            MoreOptionsMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false },
                                isAutoScrolling = isAutoScrolling,
                                onSavePdf = {
                                    savePdfLauncher.launch(pdfManager.documentTitle)
                                },
                                onToggleAutoScroll = {
                                    isAutoScrolling = !isAutoScrolling
                                },
                                onOpenReorder = {
                                    showReorderDialog = true
                                },
                                onOpenSearch = {
                                    showSearchDialog = true
                                }
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color(0xFF000000)
                    )
                )
            }
        },
        containerColor = Color(0xFF000000)
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color(0xFF000000)),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = totalPages > 0,
                modifier = if (isLoading) Modifier.blur(14.dp) else Modifier,
                transitionSpec = {
                    fadeIn(animationSpec = tween(300)) togetherWith fadeOut(animationSpec = tween(200))
                },
                label = "docTransition"
            ) { hasDoc ->
                if (!hasDoc) {
                    // Device PDF Browser & Empty Screen
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 24.dp)
                    ) {
                        // Header Bar with Rescan and Open File Picker
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF141414))
                                        .border(1.dp, Color(0xFF262626), RoundedCornerShape(10.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.PictureAsPdf,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "PDFile",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        showHomeSearchBar = !showHomeSearchBar
                                        if (!showHomeSearchBar) {
                                            // Search cleared when collapsed
                                        }
                                    },
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(if (showHomeSearchBar) Color.White else Color(0xFF141414))
                                        .border(1.dp, if (showHomeSearchBar) Color.White else Color(0xFF262626), CircleShape)
                                ) {
                                    Icon(
                                        Icons.Default.Search,
                                        contentDescription = "Search PDFs",
                                        tint = if (showHomeSearchBar) Color.Black else Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                // Manual Open File Picker Button
                                IconButton(
                                    onClick = { openPdfLauncher.launch(arrayOf("application/pdf")) },
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                ) {
                                    Icon(
                                        Icons.Default.FolderOpen,
                                        contentDescription = "Browse Files",
                                        tint = Color.Black,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        if (isScanningStorage && scannedPdfs.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                SleekOledLoader(size = 52.dp, label = "Scanning device for PDFs...")
                            }
                        } else if (scannedPdfs.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = if (hasStoragePermission.value) "No PDFs found on device" else "Storage access needed to scan PDFs",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.Gray
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        if (!hasStoragePermission.value) {
                                            Button(
                                                onClick = requestStoragePermission,
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF64B5F6)),
                                                shape = RoundedCornerShape(14.dp)
                                            ) {
                                                Text("Grant Access", color = Color.Black)
                                            }
                                        }
                                        Button(
                                            onClick = { openPdfLauncher.launch(arrayOf("application/pdf")) },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                                            shape = RoundedCornerShape(14.dp)
                                        ) {
                                            Text("Browse Files", color = Color.Black)
                                        }
                                    }
                                }
                            }
                        } else {
                            // 3-Column Folder & PDF Grid Explorer with Folder Editing
                            var selectedFolder by remember { mutableStateOf<String?>(null) }
                            var homeSearchQuery by remember { mutableStateOf("") }
                            var sortMode by remember { mutableStateOf("Newest") }
                            var customFolders by remember { mutableStateOf(StoragePdfScanner.getCustomFolders(context)) }
                            var editingFolder by remember { mutableStateOf<String?>(null) }
                            var showNewFolderDialog by remember { mutableStateOf(false) }
                            var movingPdfItem by remember { mutableStateOf<PdfFileItem?>(null) }
                            var deletingPdfItem by remember { mutableStateOf<PdfFileItem?>(null) }

                            BackHandler(enabled = selectedFolder != null || homeSearchQuery.isNotEmpty()) {
                                if (homeSearchQuery.isNotEmpty()) {
                                    homeSearchQuery = ""
                                } else {
                                    selectedFolder = null
                                }
                            }

                            // Homescreen Search Bar (toggled by header search icon)
                            if (showHomeSearchBar) {
                                OutlinedTextField(
                                    value = homeSearchQuery,
                                    onValueChange = { homeSearchQuery = it },
                                    placeholder = { Text("Search all PDFs...", color = Color(0xFF777777), style = MaterialTheme.typography.bodyMedium) },
                                    leadingIcon = {
                                        Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFF888888), modifier = Modifier.size(20.dp))
                                    },
                                    trailingIcon = {
                                        IconButton(onClick = {
                                            if (homeSearchQuery.isNotEmpty()) {
                                                homeSearchQuery = ""
                                            } else {
                                                showHomeSearchBar = false
                                            }
                                        }) {
                                            Icon(Icons.Default.Close, contentDescription = "Close Search", tint = Color.White, modifier = Modifier.size(18.dp))
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White,
                                        focusedContainerColor = Color(0xFF0E0E0E),
                                        unfocusedContainerColor = Color(0xFF0E0E0E),
                                        focusedBorderColor = Color(0xFF333333),
                                        unfocusedBorderColor = Color(0xFF202020)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 12.dp)
                                )
                            }

                            PullToRefreshBox(
                                isRefreshing = isScanningStorage,
                                onRefresh = {
                                    if (hasStoragePermission.value) triggerStorageScan() else requestStoragePermission()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                if (homeSearchQuery.isNotBlank()) {
                                    val searchMatches = remember(homeSearchQuery, scannedPdfs.size) {
                                        val q = homeSearchQuery.trim()
                                        scannedPdfs.filter {
                                            it.displayTitle.contains(q, ignoreCase = true) ||
                                                it.name.contains(q, ignoreCase = true) ||
                                                it.folderName.contains(q, ignoreCase = true)
                                        }
                                    }
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(2),
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(searchMatches) { pdfItem ->
                                            PdfExplorerCard(
                                                pdfItem = pdfItem,
                                                onOpen = { loadPdfFromUri(pdfItem.uri) },
                                                onShare = { StoragePdfScanner.sharePdf(context, pdfItem.uri, pdfItem.displayTitle) },
                                                onMove = { movingPdfItem = pdfItem },
                                                onDelete = { deletingPdfItem = pdfItem }
                                            )
                                        }
                                    }
                                } else if (selectedFolder == null) {
                                    // Top-level 2-Column Folder Grid
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(2),
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                    items(customFolders) { folder ->
                                        val count = scannedPdfs.count { it.folderName == folder }
                                        Surface(
                                            onClick = { selectedFolder = folder },
                                            shape = RoundedCornerShape(16.dp),
                                            color = Color(0xFF0F0F0F),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF242424)),
                                            modifier = Modifier.aspectRatio(0.92f)
                                        ) {
                                            Box(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                                                IconButton(
                                                    onClick = { editingFolder = folder },
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .size(24.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Default.Edit,
                                                        contentDescription = "Edit Folder",
                                                        tint = Color(0xFF777777),
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                                Column(
                                                    modifier = Modifier.align(Alignment.Center),
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    Icon(
                                                        Icons.Default.Folder,
                                                        contentDescription = null,
                                                        tint = Color(0xFF64B5F6),
                                                        modifier = Modifier.size(34.dp)
                                                    )
                                                    Spacer(modifier = Modifier.height(6.dp))
                                                    Text(
                                                        text = folder,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = Color.White,
                                                        maxLines = 2
                                                    )
                                                    Text(
                                                        text = "$count PDFs",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color(0xFF777777)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Add New Folder Card
                                    item {
                                        Surface(
                                            onClick = { showNewFolderDialog = true },
                                            shape = RoundedCornerShape(16.dp),
                                            color = Color(0xFF0A0A0A),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF262626)),
                                            modifier = Modifier.aspectRatio(0.92f)
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxSize().padding(10.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Icon(
                                                    Icons.Default.CreateNewFolder,
                                                    contentDescription = "New Folder",
                                                    tint = Color(0xFF888888),
                                                    modifier = Modifier.size(28.dp)
                                                )
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(
                                                    text = "New Folder",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFF888888)
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                // Inside a Folder: Header + Sort Pill + 2-Column PDF Grid
                                val folderPdfs = remember(scannedPdfs.size, selectedFolder, sortMode) {
                                    val filtered = scannedPdfs.filter { it.folderName == selectedFolder }
                                    when (sortMode) {
                                        "Name" -> filtered.sortedBy { it.displayTitle.lowercase() }
                                        "Size" -> filtered.sortedByDescending { it.sizeBytes }
                                        else -> filtered.sortedByDescending { it.lastModified }
                                    }
                                }
                                Column(modifier = Modifier.fillMaxSize()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(onClick = { selectedFolder = null }) {
                                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                                        }
                                        Text(
                                            text = selectedFolder ?: "",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(
                                            onClick = {
                                                sortMode = when (sortMode) {
                                                    "Newest" -> "Name"
                                                    "Name" -> "Size"
                                                    else -> "Newest"
                                                }
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            color = Color(0xFF181818),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2C2C2C))
                                        ) {
                                            Text(
                                                text = "Sort: $sortMode",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }

                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(2),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(folderPdfs) { pdfItem ->
                                            PdfExplorerCard(
                                                pdfItem = pdfItem,
                                                onOpen = { loadPdfFromUri(pdfItem.uri) },
                                                onShare = { StoragePdfScanner.sharePdf(context, pdfItem.uri, pdfItem.displayTitle) },
                                                onMove = { movingPdfItem = pdfItem },
                                                onDelete = { deletingPdfItem = pdfItem }
                                            )
                                        }
                                    }
                                }
                            }
                            }

                            // Delete PDF Confirmation Dialog
                            deletingPdfItem?.let { pdfItem ->
                                AlertDialog(
                                    onDismissRequest = { deletingPdfItem = null },
                                    containerColor = Color(0xFF0F0F0F),
                                    title = { Text("Delete PDF?", color = Color.White) },
                                    text = {
                                        Text(
                                            "Permanently delete \"${pdfItem.displayTitle}\"?",
                                            color = Color(0xFFCCCCCC)
                                        )
                                    },
                                    confirmButton = {
                                        TextButton(onClick = {
                                            if (StoragePdfScanner.deletePdf(context, pdfItem.uri, pdfItem.path)) {
                                                scannedPdfs.remove(pdfItem)
                                                Toast.makeText(context, "Deleted", Toast.LENGTH_SHORT).show()
                                            } else {
                                                Toast.makeText(context, "Could not delete file", Toast.LENGTH_SHORT).show()
                                            }
                                            deletingPdfItem = null
                                        }) {
                                            Text("Delete", color = Color(0xFFFF5252))
                                        }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { deletingPdfItem = null }) {
                                            Text("Cancel", color = Color.Gray)
                                        }
                                    }
                                )
                            }

                            // Edit / Rename / Delete Folder Dialog
                            editingFolder?.let { folder ->
                                var newName by remember(folder) { mutableStateOf(folder) }
                                AlertDialog(
                                    onDismissRequest = { editingFolder = null },
                                    containerColor = Color(0xFF0F0F0F),
                                    title = { Text("Edit Folder", color = Color.White) },
                                    text = {
                                        OutlinedTextField(
                                            value = newName,
                                            onValueChange = { newName = it },
                                            singleLine = true,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedTextColor = Color.White,
                                                unfocusedTextColor = Color.White,
                                                focusedBorderColor = Color.White,
                                                unfocusedBorderColor = Color(0xFF333333)
                                            )
                                        )
                                    },
                                    confirmButton = {
                                        TextButton(onClick = {
                                            StoragePdfScanner.renameFolder(context, folder, newName)
                                            customFolders = StoragePdfScanner.getCustomFolders(context)
                                            editingFolder = null
                                            triggerStorageScan()
                                        }) {
                                            Text("Save", color = Color.White)
                                        }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = {
                                            StoragePdfScanner.deleteFolder(context, folder)
                                            customFolders = StoragePdfScanner.getCustomFolders(context)
                                            editingFolder = null
                                            triggerStorageScan()
                                        }) {
                                            Text("Delete", color = Color(0xFFFF5252))
                                        }
                                    }
                                )
                            }

                            // New Folder Dialog
                            if (showNewFolderDialog) {
                                var folderName by remember { mutableStateOf("") }
                                AlertDialog(
                                    onDismissRequest = { showNewFolderDialog = false },
                                    containerColor = Color(0xFF0F0F0F),
                                    title = { Text("New Folder", color = Color.White) },
                                    text = {
                                        OutlinedTextField(
                                            value = folderName,
                                            onValueChange = { folderName = it },
                                            placeholder = { Text("Folder name", color = Color.Gray) },
                                            singleLine = true,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedTextColor = Color.White,
                                                unfocusedTextColor = Color.White,
                                                focusedBorderColor = Color.White,
                                                unfocusedBorderColor = Color(0xFF333333)
                                            )
                                        )
                                    },
                                    confirmButton = {
                                        TextButton(onClick = {
                                            val trimmed = folderName.trim()
                                            if (trimmed.isNotBlank()) {
                                                val updated = (customFolders + trimmed).distinct()
                                                StoragePdfScanner.saveCustomFolders(context, updated)
                                                customFolders = StoragePdfScanner.getCustomFolders(context)
                                            }
                                            showNewFolderDialog = false
                                        }) {
                                            Text("Create", color = Color.White)
                                        }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { showNewFolderDialog = false }) {
                                            Text("Cancel", color = Color.Gray)
                                        }
                                    }
                                )
                            }

                            // Move PDF to Folder Dialog
                            movingPdfItem?.let { pdfItem ->
                                val pdfKey = if (pdfItem.path.isNotBlank()) pdfItem.path.lowercase() else "${pdfItem.name.lowercase()}_${pdfItem.sizeBytes}"
                                AlertDialog(
                                    onDismissRequest = { movingPdfItem = null },
                                    containerColor = Color(0xFF0F0F0F),
                                    title = { Text("Move to Folder", color = Color.White) },
                                    text = {
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            customFolders.forEach { target ->
                                                TextButton(
                                                    onClick = {
                                                        StoragePdfScanner.movePdfToFolder(context, pdfKey, target)
                                                        movingPdfItem = null
                                                        triggerStorageScan()
                                                    },
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(target, color = Color.White)
                                                }
                                            }
                                        }
                                    },
                                    confirmButton = {
                                        TextButton(onClick = { movingPdfItem = null }) {
                                            Text("Cancel", color = Color.Gray)
                                        }
                                    }
                                )
                            }
                        }
                    }
                } else {
                    // Pre-render pages in background (all pages if <= 32, or sliding window if > 32)
                    LaunchedEffect(totalPages, currentMostVisiblePage, darkModeEngine, removeShadows) {
                        if (totalPages > 0) {
                            pdfManager.preRenderPages(
                                startPage = currentMostVisiblePage,
                                targetWidth = 1600,
                                targetHeight = 2600,
                                darkModeEngine = darkModeEngine,
                                removeShadows = removeShadows
                            )
                        }
                    }

                    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
                    val pagePadding = 12.dp

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clipToBounds()
                            .onSizeChanged { viewportSize = it }
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = {
                                        isFullScreen = !isFullScreen
                                    },
                                    onDoubleTap = {
                                        if (scale > 1.2f) {
                                            scale = 1f
                                            offset = Offset.Zero
                                        } else {
                                            scale = 2.2f
                                        }
                                    }
                                )
                            }
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val pressedCount = event.changes.count { it.pressed }
                                        if (pressedCount == 0) break

                                        if (pressedCount >= 2) {
                                            // Multi-touch pinch-to-zoom (works in ANY direction: vertical, horizontal, diagonal)
                                            val zoomChange = event.calculateZoom()
                                            val panChange = event.calculatePan()

                                            val newScale = (scale * zoomChange).coerceIn(1f, 5f)
                                            scale = newScale

                                            if (newScale > 1.02f) {
                                                val maxPanX = (viewportSize.width * (newScale - 1f)) / 2f
                                                val maxPanY = (viewportSize.height * (newScale - 1f)) / 2f
                                                val newX = (offset.x + panChange.x).coerceIn(-maxPanX, maxPanX)
                                                val newY = (offset.y + panChange.y).coerceIn(-maxPanY, maxPanY)
                                                offset = Offset(newX, newY)
                                            } else {
                                                offset = Offset.Zero
                                            }
                                            event.changes.forEach { it.consume() }
                                        } else if (scale > 1.02f) {
                                            // 1-finger pan when zoomed in: pan freely in X/Y, and forward excess Y to LazyColumn scroll!
                                            val panChange = event.calculatePan()
                                            if (panChange != Offset.Zero) {
                                                val maxPanX = (viewportSize.width * (scale - 1f)) / 2f
                                                val maxPanY = (viewportSize.height * (scale - 1f)) / 2f

                                                val newX = (offset.x + panChange.x).coerceIn(-maxPanX, maxPanX)
                                                val targetY = offset.y + panChange.y
                                                val clampedY = targetY.coerceIn(-maxPanY, maxPanY)
                                                val excessY = targetY - clampedY

                                                offset = Offset(newX, clampedY)

                                                if (kotlin.math.abs(excessY) > 0.5f) {
                                                    verticalListState.dispatchRawDelta(-excessY / scale)
                                                }
                                                event.changes.forEach { it.consume() }
                                            }
                                        }
                                        // When pressedCount == 1 and scale <= 1.02f, do NOT consume: let LazyColumn scroll natively!
                                    }
                                }
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = offset.x
                                    translationY = offset.y
                                }
                        ) {
                            LazyColumn(
                                state = verticalListState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = pagePadding, vertical = pagePadding),
                                verticalArrangement = Arrangement.spacedBy(pagePadding),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                items(totalPages) { pageIndex ->
                                    PdfPageView(
                                        pageIndex = pageIndex,
                                        pdfManager = pdfManager,
                                        darkModeEngine = darkModeEngine,
                                        removeShadows = removeShadows
                                    )
                                }
                            }
                        }

                        // Thin Vertical Fast-Scrollbar on the right edge
                        // Only visible when user is scrolling (or dragging it), with a 3s auto-hide timeout!
                        var isDraggingScrollbar by remember { mutableStateOf(false) }
                        var showScrollbar by remember { mutableStateOf(false) }

                        LaunchedEffect(verticalListState.isScrollInProgress, isDraggingScrollbar) {
                            if (verticalListState.isScrollInProgress || isDraggingScrollbar) {
                                showScrollbar = true
                            } else {
                                delay(1000)
                                showScrollbar = false
                            }
                        }

                        AnimatedVisibility(
                            visible = !isFullScreen && totalPages > 1 && showScrollbar,
                            enter = fadeIn(tween(150)),
                            exit = fadeOut(tween(400)),
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxHeight()
                                .padding(vertical = 16.dp, horizontal = 4.dp)
                        ) {
                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(32.dp),
                                contentAlignment = Alignment.TopEnd
                            ) {
                                val density = LocalDensity.current
                                val trackHeightPx = constraints.maxHeight.toFloat()
                                val progress = if (totalPages > 1) {
                                    (currentMostVisiblePage.toFloat() / (totalPages - 1).toFloat()).coerceIn(0f, 1f)
                                } else 0f

                                val thumbHeightPx = with(density) { 48.dp.toPx() }
                                val thumbOffsetPx = progress * (trackHeightPx - thumbHeightPx)

                                // Transparent touch target area across full height
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .pointerInput(totalPages) {
                                            detectVerticalDragGestures(
                                                onDragStart = { startOffset ->
                                                    isDraggingScrollbar = true
                                                    val fraction = (startOffset.y / trackHeightPx).coerceIn(0f, 1f)
                                                    val targetPage = (fraction * (totalPages - 1)).toInt().coerceIn(0, totalPages - 1)
                                                    coroutineScope.launch {
                                                        verticalListState.scrollToItem(targetPage)
                                                    }
                                                },
                                                onVerticalDrag = { change, _ ->
                                                    change.consume()
                                                    val fraction = (change.position.y / trackHeightPx).coerceIn(0f, 1f)
                                                    val targetPage = (fraction * (totalPages - 1)).toInt().coerceIn(0, totalPages - 1)
                                                    coroutineScope.launch {
                                                        verticalListState.scrollToItem(targetPage)
                                                    }
                                                },
                                                onDragEnd = { isDraggingScrollbar = false },
                                                onDragCancel = { isDraggingScrollbar = false }
                                            )
                                        }
                                ) {
                                    // Thin track indicator line
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterEnd)
                                            .fillMaxHeight()
                                            .width(2.dp)
                                            .background(Color(0xFF222222).copy(alpha = 0.6f))
                                    )

                                    // Draggable thumb indicator
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(y = with(density) { thumbOffsetPx.toDp() })
                                            .width(if (isDraggingScrollbar) 6.dp else 3.5.dp)
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(if (isDraggingScrollbar) Color.White else Color(0xFFCCCCCC).copy(alpha = 0.85f))
                                    )

                                    // Page Number Floating Bubble when dragging
                                    if (isDraggingScrollbar) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = Color(0xFF161616),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF333333)),
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .offset(
                                                    x = (-40).dp,
                                                    y = with(density) { (thumbOffsetPx - 6f).coerceAtLeast(0f).toDp() }
                                                )
                                        ) {
                                            Text(
                                                text = "${currentMostVisiblePage + 1}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Night Dimmer Overlay (non-touch-blocking)
            if (nightDimLevel > 0.01f && totalPages > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = nightDimLevel))
                )
            }

            // Night Dimmer Slider Popup
            AnimatedVisibility(
                visible = showDimmerSlider && !isFullScreen && totalPages > 0,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(150)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF141414),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2C2C2C)),
                    modifier = Modifier.fillMaxWidth(0.82f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.BrightnessLow, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(18.dp))
                        Slider(
                            value = nightDimLevel,
                            onValueChange = { nightDimLevel = it },
                            valueRange = 0f..0.75f,
                            modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Color(0xFF64B5F6),
                                inactiveTrackColor = Color(0xFF333333)
                            )
                        )
                        IconButton(onClick = { showDimmerSlider = false }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.78f)),
                    contentAlignment = Alignment.Center
                ) {
                    SleekOledLoader(
                        size = 54.dp,
                        label = "Opening Document..."
                    )
                }
            }
        }
    }

    // PDF Password Unlock Dialog
    passwordPromptUri?.let { lockedUri ->
        var passwordInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { passwordPromptUri = null },
            containerColor = Color(0xFF0F0F0F),
            title = { Text("Password Protected PDF", color = Color.White) },
            text = {
                Column {
                    Text(
                        text = if (wrongPasswordAttempt) "Incorrect password. Please try again." else "Enter password to unlock this PDF.",
                        color = if (wrongPasswordAttempt) Color(0xFFFF6E6E) else Color(0xFFAAAAAA),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        singleLine = true,
                        placeholder = { Text("Password", color = Color.Gray) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = Color(0xFF333333)
                        )
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { loadPdfWithPassword(lockedUri, passwordInput) }) {
                    Text("Unlock", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { passwordPromptUri = null }) {
                    Text("Cancel", color = Color.Gray)
                }
            }
        )
    }

    // Feature 3: Text Search Dialog
    if (showSearchDialog) {
        SearchPdfDialog(
            onDismiss = { showSearchDialog = false },
            onSearch = { query ->
                coroutineScope.launch {
                    isSearching = true
                    searchResults = pdfManager.searchDocumentText(query)
                    isSearching = false
                }
            },
            searchResults = searchResults,
            isSearching = isSearching,
            onSelectPage = { selectedPage ->
                coroutineScope.launch {
                    verticalListState.animateScrollToItem(selectedPage)
                }
            }
        )
    }

    // Stutter-free Page Reorder Dialog
    if (showReorderDialog) {
        PageReorderDialog(
            pdfManager = pdfManager,
            darkModeEngine = darkModeEngine,
            onOrderChanged = {
                scale = 1f
                offset = Offset.Zero
            },
            onDismiss = { showReorderDialog = false }
        )
    }
}

@Composable
private fun PdfExplorerCard(
    pdfItem: PdfFileItem,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val cacheKey = remember(pdfItem.path, pdfItem.sizeBytes) {
        if (pdfItem.path.isNotBlank()) pdfItem.path else "${pdfItem.name}_${pdfItem.sizeBytes}"
    }
    var thumb by remember(cacheKey) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(cacheKey) {
        thumb = StoragePdfScanner.loadPdfThumbnail(context, pdfItem.uri, cacheKey)
    }

    val formattedSize = remember(pdfItem.sizeBytes) {
        val mb = pdfItem.sizeBytes / (1024f * 1024f)
        if (mb >= 1f) String.format("%.1f MB", mb) else "${pdfItem.sizeBytes / 1024} KB"
    }

    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF0F0F0F),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF222222)),
        modifier = Modifier.aspectRatio(0.76f)
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF050505)),
                contentAlignment = Alignment.Center
            ) {
                thumb?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } ?: Icon(
                    Icons.Default.PictureAsPdf,
                    contentDescription = null,
                    tint = Color(0xFF555555),
                    modifier = Modifier.size(32.dp)
                )

                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 2.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(onClick = onShare, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Share, contentDescription = "Share", tint = Color.White, modifier = Modifier.size(13.dp))
                    }
                    IconButton(onClick = onMove, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.DriveFileMove, contentDescription = "Move", tint = Color.White, modifier = Modifier.size(13.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = Color(0xFFFF6E6E), modifier = Modifier.size(13.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = pdfItem.displayTitle,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                maxLines = 2
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = formattedSize,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF777777)
            )
        }
    }
}

@Composable
private fun PdfPageView(
    pageIndex: Int,
    pdfManager: PdfDocumentManager,
    darkModeEngine: DarkModeEngine,
    removeShadows: Boolean = false
) {
    var pageBitmap by remember(pageIndex, darkModeEngine, removeShadows) {
        mutableStateOf(pdfManager.getCachedPage(pageIndex, 1600, 2600, darkModeEngine, removeShadows))
    }

    LaunchedEffect(pageIndex, darkModeEngine, removeShadows) {
        if (pageBitmap == null) {
            withContext(Dispatchers.IO) {
                val bm = pdfManager.renderPage(pageIndex, 1600, 2600, darkModeEngine, removeShadows)
                withContext(Dispatchers.Main) {
                    pageBitmap = bm
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .wrapContentSize()
            .clip(RoundedCornerShape(2.dp)),
        contentAlignment = Alignment.Center
    ) {
        pageBitmap?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Page ${pageIndex + 1}",
                contentScale = ContentScale.Fit,
                modifier = Modifier.wrapContentSize()
            )
        } ?: Box(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .height(450.dp)
                .background(Color(0xFF080808)),
            contentAlignment = Alignment.Center
        ) {
            SleekOledLoader(size = 28.dp)
        }
    }
}
