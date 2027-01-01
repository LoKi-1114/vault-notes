package io.github.yashvanth1114.vaultnotes.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.yashvanth1114.vaultnotes.data.ListFilter

/** "Filter by lists": ticks list titles and shows the names that are in all (or any) of them, without those of excluded lists. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterSheet(
    filter: ListFilter.Filter, choice: ListFilter.Choice,
    onChoice: (ListFilter.Choice) -> Unit,
    /** Marks the names in the note; with a name: goes to that one. */
    onShow: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val names = filter.names(choice)
    val ticked = filter.categories.count { it.key in choice.ticked }
    val excluded = filter.categories.count { it.key in choice.excluded }

    @Composable
    fun Chips(list: List<ListFilter.Category>) = FlowRow(
        Modifier.padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        list.forEach { c ->
            val on = c.key in choice.ticked
            val n = filter.count(c, choice)
            FilterChip(
                on, onClick = { onChoice(choice.copy(ticked = if (on) choice.ticked - c.key else choice.ticked + c.key)) },
                // How many names are left with this list ticked too. None left: nothing to tick it for.
                enabled = on || n > 0,
                label = { Text(if (on) c.name else "${c.name} ($n)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        }
    }

    @Composable
    fun ExcludeChips(list: List<Pair<ListFilter.Category, Int>>) = FlowRow(
        Modifier.padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        list.forEach { (c, n) ->
            val on = c.key in choice.excluded
            FilterChip(
                on, onClick = { onChoice(choice.copy(excluded = if (on) choice.excluded - c.key else choice.excluded + c.key)) },
                // How many names it takes away. None, or all that are left: nothing to exclude it for.
                enabled = on || n in 1 until names.size,
                label = { Text(if (on) c.name else if (n == 0) "${c.name} (0)" else "${c.name} (−$n)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = if (on) ({ Icon(Icons.Outlined.Close, "Excluded", Modifier.size(FilterChipDefaults.IconSize)) }) else null,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = scheme.errorContainer, selectedLabelColor = scheme.onErrorContainer,
                    selectedLeadingIconColor = scheme.onErrorContainer,
                ),
            )
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(true)) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 12.dp)) {
            Text("Filter by lists", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
            if (filter.categories.isEmpty()) {
                Text(
                    "This note has no lists with a title yet. Write a title above each list, like “Cricket:” or “30s:”. " +
                        "A name can be in as many lists as you like.",
                    style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                )
                return@Column
            }
            LazyColumn(Modifier.weight(1f, fill = false)) {
                item { Chips(filter.own) }
                if (filter.more.isNotEmpty()) {
                    item {
                        Text(
                            "Lists in other notes", style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp),
                        )
                    }
                    item { Chips(filter.more) }
                }
                if (ticked > 0) item { // from the first one on: with "any", lists that share no name can be ticked together
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
                        listOf(false to "Match all", true to "Match any").forEachIndexed { i, (any, label) ->
                            SegmentedButton(choice.any == any, onClick = { onChoice(choice.copy(any = any)) }, shape = SegmentedButtonDefaults.itemShape(i, 2)) { Text(label) }
                        }
                    }
                }
                val exclude = filter.excludable(choice)
                if (exclude.isNotEmpty()) {
                    item {
                        Text(
                            "Exclude", style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp),
                        )
                    }
                    item { ExcludeChips(exclude) }
                }
                item {
                    HorizontalDivider(Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
                    Text(
                        when { ticked + excluded == 0 -> "Tick the lists a name has to be in"; names.isEmpty() -> if (excluded > 0) "No name is left" else "No name is in all of these"; names.size == 1 -> "1 name"; else -> "${names.size} names" },
                        style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                    )
                }
                items(names, key = { it.first }) { (key, name) ->
                    Text(
                        name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().clickable { onShow(key) }.heightIn(min = 48.dp)
                            .wrapContentHeight(Alignment.CenterVertically).padding(horizontal = 24.dp),
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp, Alignment.End)) {
                TextButton(onClick = { onChoice(ListFilter.Choice()) }, enabled = ticked + excluded > 0) { Text("Clear") }
                Button(onClick = { onShow(null) }, enabled = names.isNotEmpty()) { Text("Highlight in note") }
            }
        }
    }
}
