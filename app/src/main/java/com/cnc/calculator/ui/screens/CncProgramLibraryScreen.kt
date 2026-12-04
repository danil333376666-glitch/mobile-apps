package com.cnc.calculator.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cnc.calculator.R
import com.cnc.calculator.revisor.model.CncProgram
import com.cnc.calculator.ui.screens.workshop.WorkshopPalette
import kotlinx.coroutines.launch

private enum class LibraryTab(val title: String, @DrawableRes val icon: Int) {
    PROGRAMS("Программы", R.drawable.rev_ic_tab_programs),
    AUDIT("Аудит", R.drawable.rev_ic_tab_audit),
    COMPARE("Сравнение", R.drawable.rev_ic_tab_compare),
    EXPORT("Экспорт", R.drawable.rev_ic_export)
}

internal data class LibraryProgram(val machine: Int, val program: CncProgram)
internal data class ProgramPair(val left: LibraryProgram, val right: LibraryProgram)

@Composable
internal fun CncProgramLibraryScreen(
    palette: WorkshopPalette,
    liquidGlassEnabled: Boolean,
    hapticsEnabled: Boolean,
    onBack: () -> Unit,
    model: CncProgramLibraryViewModel = viewModel()
) {
    val state = model.state
    val focus = LocalFocusManager.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val tabState = rememberSaveableStateHolder()
    var tab by rememberSaveable { mutableStateOf(LibraryTab.PROGRAMS) }
    var machine by rememberSaveable { mutableIntStateOf(1) }
    var showMachines by remember { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var detail by remember { mutableStateOf<LibraryProgram?>(null) }
    var comparison by remember { mutableStateOf<ProgramPair?>(null) }

    val importFirst = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) model.importFile(1, uri)
    }
    val importSecond = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) model.importFile(2, uri)
    }
    val saveNc = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream"), model::finishExport)
    val saveText = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain"), model::finishExport)

    fun importFile(target: Int) {
        if (model.busy) return
        focus.clearFocus()
        val picker = if (target == 1) importFirst else importSecond
        picker.launch(arrayOf("*/*"))
    }

    fun goBack() {
        when {
            comparison != null -> comparison = null
            detail != null -> detail = null
            else -> onBack()
        }
    }

    fun copyText(text: String) {
        clipboard.setText(AnnotatedString(text))
        scope.launch { snackbar.showSnackbar("Скопировано") }
    }

    val message = model.message
    LaunchedEffect(message) {
        if (message != null) {
            snackbar.showSnackbar(message)
            model.dismissMessage()
        }
    }
    BackHandler(enabled = detail != null || comparison != null, onBack = ::goBack)

    val detailPage = detail
    val diffPage = comparison
    val isRoot = detailPage == null && diffPage == null
    val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val showDock = isRoot && !keyboardOpen

    Box(Modifier.fillMaxSize().background(palette.bg).imePadding()) {
        Column(Modifier.fillMaxSize()) {
            LibraryHeader(
                title = when {
                    diffPage != null -> "Сравнение кода"
                    detailPage != null -> detailPage.program.programId
                    else -> "Программы"
                },
                subtitle = when {
                    diffPage != null -> "${diffPage.left.program.programId} ↔ ${diffPage.right.program.programId}"
                    detailPage != null -> state.machineNames[detailPage.machine - 1]
                    tab == LibraryTab.COMPARE -> "Резервные копии"
                    tab == LibraryTab.EXPORT -> state.machineNames[0]
                    else -> state.machineNames[machine - 1]
                },
                palette = palette,
                onBack = ::goBack,
                onSubtitleClick = if (isRoot && tab in listOf(LibraryTab.PROGRAMS, LibraryTab.AUDIT))
                    ({ showMachines = true }) else null,
                subtitleMenu = {
                    DropdownMenu(expanded = showMachines, onDismissRequest = { showMachines = false }) {
                        state.machineNames.forEachIndexed { index, name ->
                            DropdownMenuItem(
                                text = { Text(name) },
                                leadingIcon = if (machine == index + 1) {
                                    { LibraryIcon(R.drawable.ic_program_selected, null, palette.accent) }
                                } else null,
                                onClick = {
                                    focus.clearFocus()
                                    machine = index + 1
                                    showMachines = false
                                }
                            )
                        }
                    }
                },
                actions = {
                    if (isRoot) {
                        if (tab != LibraryTab.COMPARE) {
                            IconButton(enabled = !model.busy, onClick = {
                                importFile(if (tab == LibraryTab.EXPORT) 1 else machine)
                            }) {
                                LibraryIcon(R.drawable.rev_ic_folder, "Импорт файла", palette.accent)
                            }
                        }
                        IconButton(enabled = !model.busy, onClick = { showSettings = true }) {
                            LibraryIcon(R.drawable.rev_ic_settings, "Настройки библиотеки", palette.textSecondary)
                        }
                    }
                }
            )
            if (model.busy) LinearProgressIndicator(Modifier.fillMaxWidth())

            when {
                diffPage != null -> CncLineComparison(diffPage, state, palette)
                detailPage != null -> CncProgramDetail(
                    selection = detailPage,
                    state = state,
                    palette = palette,
                    busy = model.busy,
                    onFavorite = { model.toggleFavorite(detailPage.machine, detailPage.program) },
                    onMark = { model.toggleMark(detailPage.program) },
                    onCopy = ::copyText,
                    onCompare = { comparison = ProgramPair(detailPage, it) }
                )
                else -> AnimatedContent(
                    targetState = tab,
                    modifier = Modifier.weight(1f).padding(bottom = if (showDock) 80.dp else 0.dp),
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "cnc_program_library_tab"
                ) { page ->
                    tabState.SaveableStateProvider(page.name) {
                        val bottom = 10.dp
                        when (page) {
                            LibraryTab.PROGRAMS -> CncProgramsPage(
                                state, machine, palette, model.busy, bottom,
                                onImport = { importFile(machine) },
                                onDemo = { model.loadDemo(machine) },
                                onOpen = { detail = it },
                                onFavorite = { model.toggleFavorite(it.machine, it.program) }
                            )
                            LibraryTab.AUDIT -> CncAuditPage(
                                state, machine, palette, bottom, model.busy,
                                onImport = { importFile(machine) },
                                onDemo = { model.loadDemo(machine) },
                                onOpen = { detail = it },
                                onCompare = { comparison = it }
                            )
                            LibraryTab.COMPARE -> CncComparePage(
                                state, palette, model.busy, bottom,
                                onImport = ::importFile,
                                onRemoveSecond = model::clearSecondMachine,
                                onOpen = { detail = it },
                                onCompare = { comparison = it }
                            )
                            LibraryTab.EXPORT -> CncExportPage(
                                state, palette, model.busy, bottom,
                                onOpen = { detail = it },
                                onDone = model::setDone,
                                onMark = model::toggleMark,
                                onRecommended = model::markRecommended,
                                onClearMarks = model::clearMarks,
                                onCopyChecklist = { model.checklist()?.let(::copyText) },
                                onExport = { export ->
                                    model.prepareExport(export)?.let { filename ->
                                        if (filename.endsWith(".nc")) saveNc.launch(filename)
                                        else saveText.launch(filename)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter)
                .padding(start = 12.dp, end = 12.dp, bottom = if (showDock) 86.dp else 12.dp)
        )
        AnimatedVisibility(
            visible = showDock,
            modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = CncLibraryGutter, vertical = 10.dp),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            LiquidGlassBottomBar(
                tabs = LibraryTab.entries,
                selectedTab = tab,
                isDarkTheme = palette.isDark,
                liquidGlassEnabled = liquidGlassEnabled,
                hapticsEnabled = hapticsEnabled,
                onSelectTab = {
                    focus.clearFocus()
                    tab = it
                },
                title = { it.title }
            ) { page, tint, _ ->
                LibraryIcon(page.icon, null, tint, Modifier.size(21.dp))
            }
        }
    }

    if (showSettings) {
        LibrarySettings(
            machineNames = state.machineNames,
            onDismiss = { showSettings = false },
            onSave = { names ->
                names.forEachIndexed { index, name -> model.renameMachine(index + 1, name) }
                showSettings = false
            }
        )
    }
}

@Composable
private fun LibraryHeader(
    title: String,
    subtitle: String,
    palette: WorkshopPalette,
    onBack: () -> Unit,
    onSubtitleClick: (() -> Unit)?,
    subtitleMenu: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(painterResource(R.drawable.rev_ic_back), "Назад", Modifier.size(21.dp), palette.textPrimary)
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = palette.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (onSubtitleClick != null) {
                Box {
                    Text("$subtitle ▾", color = palette.accent, fontSize = 13.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable(onClick = onSubtitleClick).padding(vertical = 5.dp))
                    subtitleMenu()
                }
            } else {
                Text(subtitle, color = palette.textSecondary, fontSize = 12.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        actions()
    }
}

@Composable
internal fun LibraryIcon(
    @DrawableRes id: Int,
    description: String?,
    tint: Color,
    modifier: Modifier = Modifier.size(20.dp)
) {
    Icon(painterResource(id), description, modifier, tint)
}

@Composable
private fun LibrarySettings(
    machineNames: List<String>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    var first by rememberSaveable { mutableStateOf(machineNames[0]) }
    var second by rememberSaveable { mutableStateOf(machineNames[1]) }
    val valid = first.isNotBlank() && second.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Настройки библиотеки") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(first, { first = it.take(40) }, label = { Text("Станок 1") }, singleLine = true)
                OutlinedTextField(second, { second = it.take(40) }, label = { Text("Станок 2") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = { onSave(listOf(first.trim(), second.trim())) }
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}
