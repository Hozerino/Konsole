package ide.compose.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ide.compose.domain.ApiEntry
import ide.compose.domain.apiEntries

@Composable
fun ApiScreen(onInsertExample: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(apiEntries.first()) }
    var expandedGroups by remember {
        mutableStateOf(apiEntries.map(ApiEntry::category).toSet())
    }
    val filtered = remember(query) {
        apiEntries.filter { entry ->
            listOf(entry.category, entry.name, entry.signature, entry.description)
                .any { it.contains(query, ignoreCase = true) }
        }
    }
    val selectedEntry = apiEntries.firstOrNull { it == selected } ?: apiEntries.first()
    val groups = filtered.groupBy(ApiEntry::category)

    BoxWithConstraints(
        Modifier.fillMaxSize()
            .background(StudioTheme.Panel, RoundedCornerShape(8.dp))
            .border(1.dp, StudioTheme.Border, RoundedCornerShape(8.dp))
            .padding(8.dp),
    ) {
        val narrowLayout = maxWidth < 700.dp
        if (narrowLayout) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ApiNavigation(
                    query, { query = it }, groups, selectedEntry, expandedGroups,
                    { category ->
                        expandedGroups = if (category in expandedGroups) {
                            expandedGroups - category
                        } else {
                            expandedGroups + category
                        }
                    },
                    Modifier.fillMaxWidth().height(170.dp),
                ) {
                    selected = it
                    expandedGroups = expandedGroups + it.category
                }
                ApiDetails(selectedEntry, onInsertExample, Modifier.weight(1f))
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ApiNavigation(
                    query, { query = it }, groups, selectedEntry, expandedGroups,
                    { category ->
                        expandedGroups = if (category in expandedGroups) {
                            expandedGroups - category
                        } else {
                            expandedGroups + category
                        }
                    },
                    Modifier.width(250.dp).fillMaxHeight(),
                ) {
                    selected = it
                    expandedGroups = expandedGroups + it.category
                }
                ApiDetails(selectedEntry, onInsertExample, Modifier.weight(1f))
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
    Column(
        modifier
                .background(StudioTheme.EditorBackground, RoundedCornerShape(6.dp))
                .padding(8.dp),
    ) {
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth()
                    .background(StudioTheme.InputBackground, RoundedCornerShape(5.dp))
                    .padding(9.dp),
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(color = StudioTheme.Text, fontSize = 12.sp),
                decorationBox = { inner ->
                    Box {
                        if (query.isEmpty()) Text("Search API…", color = StudioTheme.TextMuted, fontSize = 12.sp)
                        inner()
                    }
                },
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(3.dp)) {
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
    Row(
        Modifier.fillMaxWidth()
            .background(StudioTheme.InputBackground, RoundedCornerShape(5.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (expanded) "▾" else "▸",
            color = StudioTheme.Accent,
            fontSize = 11.sp,
        )
        Text(
            category,
            Modifier.weight(1f).padding(start = 7.dp),
            color = StudioTheme.Text,
            fontSize = 11.sp,
        )
        Text(count.toString(), color = StudioTheme.TextMuted, fontSize = 10.sp)
    }
}

@Composable
private fun ApiDetails(
    selected: ApiEntry,
    onInsertExample: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth().fillMaxHeight()
                .background(StudioTheme.EditorBackground, RoundedCornerShape(6.dp))
                .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
            Text(selected.name, color = StudioTheme.TextBright, fontSize = 18.sp)
            Text(selected.signature, color = StudioTheme.Accent, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            Text(selected.description, color = StudioTheme.Text, fontSize = 13.sp, lineHeight = 19.sp)
            Text("Example", color = StudioTheme.TextMuted, fontSize = 11.sp)
            Text(
                selected.example,
                Modifier.fillMaxWidth().weight(1f)
                    .background(StudioTheme.Panel, RoundedCornerShape(5.dp))
                    .padding(10.dp),
                color = StudioTheme.Text,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
            Button(onClick = { onInsertExample(selected.example) }) {
                Text("Insert example into Code")
            }
    }
}

@Composable
private fun ApiEntryRow(entry: ApiEntry, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .background(if (selected) StudioTheme.Selection else Color.Transparent, RoundedCornerShape(5.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
    ) {
        Text(entry.name, color = if (selected) StudioTheme.TextBright else StudioTheme.Text, fontSize = 12.sp)
        Text(entry.signature, color = StudioTheme.TextMuted, fontSize = 10.sp)
    }
}
