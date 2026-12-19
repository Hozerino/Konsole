package ide.compose.ui.api

import ide.compose.ui.components.*

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ide.compose.domain.ApiEntry
import ide.compose.domain.apiEntries

@Composable
fun ApiScreen(
    selectedEntry: ApiEntry?,
    onSelectEntry: (ApiEntry) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(selectedEntry ?: apiEntries.first()) }
    var expandedGroups by remember {
        mutableStateOf(apiEntries.map(ApiEntry::category).toSet())
    }
    LaunchedEffect(selectedEntry) {
        selectedEntry?.let {
            selected = it
            expandedGroups = expandedGroups + it.category
        }
    }

    fun selectEntry(entry: ApiEntry) {
        selected = entry
        onSelectEntry(entry)
        expandedGroups = expandedGroups + entry.category
    }

    val filtered = remember(query) {
        apiEntries.filter { entry ->
            listOf(entry.category, entry.name, entry.signature, entry.description)
                .any { it.contains(query, ignoreCase = true) }
        }
    }
    val selectedEntry = apiEntries.firstOrNull { it == selected } ?: apiEntries.first()
    val groups = filtered.groupBy(ApiEntry::category)

    val colors = studioTheme.colors
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.Window)) {
        val narrowLayout = maxWidth < 720.dp
        if (narrowLayout) {
            Column(Modifier.fillMaxSize()) {
                ApiNavigation(
                    query = query,
                    onQueryChange = { query = it },
                    groups = groups,
                    selected = selectedEntry,
                    expandedGroups = expandedGroups,
                    onToggleGroup = { category ->
                        expandedGroups = if (category in expandedGroups) {
                            expandedGroups - category
                        } else {
                            expandedGroups + category
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(200.dp),
                    onSelect = ::selectEntry,
                )
                Box(Modifier.fillMaxWidth().height(2.dp).studioHorizontalGroove(colors))
                ApiDetails(selectedEntry, Modifier.weight(1f))
            }
        } else {
            Row(Modifier.fillMaxSize()) {
                ApiNavigation(
                    query = query,
                    onQueryChange = { query = it },
                    groups = groups,
                    selected = selectedEntry,
                    expandedGroups = expandedGroups,
                    onToggleGroup = { category ->
                        expandedGroups = if (category in expandedGroups) {
                            expandedGroups - category
                        } else {
                            expandedGroups + category
                        }
                    },
                    modifier = Modifier.width(280.dp).fillMaxHeight(),
                    onSelect = ::selectEntry,
                )
                Box(Modifier.width(2.dp).fillMaxHeight().studioVerticalGroove(colors))
                ApiDetails(selectedEntry, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ApiNavigation(
    query: String,
    onQueryChange: (String) -> Unit,
    groups: Map<String, List<ApiEntry>>,
    selected: ApiEntry,
    expandedGroups: Set<String>,
    onToggleGroup: (String) -> Unit,
    modifier: Modifier,
    onSelect: (ApiEntry) -> Unit,
) {
    val colors = studioTheme.colors
    Column(modifier.background(colors.Panel)) {
        Row(
            Modifier.fillMaxWidth()
                .height(StudioMetric.SectionHeader)
                .background(colors.Window)
                .studioHorizontalGroove(colors)
                .padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "API REFERENCE",
                Modifier.weight(1f),
                color = colors.Text,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
            )
            Text(
                apiEntries.size.toString().padStart(2, '0'),
                color = colors.Accent,
                fontFamily = studioTheme.type.mono,
                fontSize = 11.sp,
            )
        }
        StudioTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            placeholder = "Search API…",
            minHeight = 26.dp,
        )
        if (groups.isEmpty()) {
            Text(
                "No symbols match this search.",
                Modifier.padding(horizontal = 12.dp, vertical = 16.dp),
                color = colors.TextMuted,
                fontSize = 11.sp,
            )
        }
        LazyColumn(Modifier.fillMaxSize()) {
            groups.forEach { (category, entries) ->
                item(key = "group-$category") {
                    ApiGroupHeader(
                        category = category,
                        count = entries.size,
                        expanded = category in expandedGroups || query.isNotBlank(),
                        onClick = { onToggleGroup(category) },
                    )
                }
                if (category in expandedGroups || query.isNotBlank()) {
                    items(
                        items = entries,
                        key = { entry -> "entry-${entry.category}-${entry.name}-${entry.signature}" },
                    ) { entry ->
                        ApiEntryRow(entry, selected == entry) { onSelect(entry) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ApiGroupHeader(
    category: String,
    count: Int,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    val colors = studioTheme.colors
    val interaction = remember(category) { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction)
    val down = press > 0.001f
    val hoverFace = androidx.compose.ui.graphics.lerp(colors.Window, colors.BevelLight, 0.35f)
    val background = when {
        down -> colors.Pressed
        hovered -> hoverFace
        else -> colors.Window
    }
    Row(
        Modifier.fillMaxWidth()
            .height(StudioMetric.Row)
            .background(background)
            .studioPressedInset(press, colors.BevelDark, colors.BevelLight)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StudioGlyph(
            if (expanded) StudioGlyphKind.ChevronDown else StudioGlyphKind.ChevronRight,
            colors.Text,
            Modifier.size(9.dp),
        )
        Text(
            category.uppercase(),
            Modifier.weight(1f).padding(start = 6.dp),
            color = colors.Text,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(count.toString(), color = colors.TextMuted, fontFamily = studioTheme.type.mono, fontSize = 11.sp)
    }
}

@Composable
private fun ApiDetails(
    selected: ApiEntry,
    modifier: Modifier = Modifier,
) {
    val colors = studioTheme.colors
    Column(
        modifier.fillMaxSize()
            .background(colors.EditorBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        Text(
            selected.category.uppercase(),
            color = colors.Accent,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.9.sp,
        )
        Text(
            selected.name,
            color = colors.Text,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.sp,
        )
        SelectionContainer {
            Text(
                selected.signature,
                Modifier.fillMaxWidth()
                    .studioSunkenBevel(colors.InputBackground, colors)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                color = colors.Accent,
                fontFamily = studioTheme.type.mono,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
        }
        Text(
            selected.description,
            color = colors.Text,
            fontSize = 13.sp,
            lineHeight = 19.sp,
        )
        StudioSectionLabel("Example")
        SelectionContainer {
            Text(
                selected.example,
                Modifier.fillMaxWidth()
                    .studioSunkenBevel(colors.InputBackground, colors)
                    .padding(12.dp),
                color = colors.Text,
                fontFamily = studioTheme.type.mono,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
        }
    }
}

@Composable
private fun ApiEntryRow(entry: ApiEntry, selected: Boolean, onClick: () -> Unit) {
    val colors = studioTheme.colors
    val interaction = remember(entry) { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction)
    val down = press > 0.001f
    val hoverFace = androidx.compose.ui.graphics.lerp(colors.Panel, colors.BevelLight, 0.28f)
    val background = when {
        selected && down -> colors.PressedStrong
        selected -> colors.Selection
        down -> colors.Pressed
        hovered -> hoverFace
        else -> Color.Transparent
    }
    Row(
        Modifier.fillMaxWidth()
            .height(34.dp)
            .background(background)
            .studioPressedInset(press, colors.BevelDark, colors.BevelLight)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.width(2.dp)
                .fillMaxHeight()
                .background(
                    when {
                        selected -> colors.OnSelection
                        down -> colors.Accent
                        else -> Color.Transparent
                    },
                ),
        )
        Column(Modifier.weight(1f).padding(start = 8.dp, end = 8.dp)) {
            Text(
                entry.name,
                color = if (selected || down) colors.OnSelection else colors.Text,
                fontFamily = studioTheme.type.mono,
                fontSize = 12.sp,
                lineHeight = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                entry.signature,
                color = if (selected || down) colors.OnSelection.copy(alpha = 0.85f) else colors.TextMuted,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
