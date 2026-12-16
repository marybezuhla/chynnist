package ua.chynnist.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import ua.chynnist.R
import ua.chynnist.data.DocRow
import ua.chynnist.data.Laws
import ua.chynnist.data.Library

/** The most results shown: the best matches come first, and a longer list is better narrowed by more words. */
private const val RESULTS = 100

/** How long typing pauses before the search runs. */
private const val PAUSE_MS = 300L

/**
 * Search in every document on the phone, without the internet: all the words, each as a word's beginning
 * ("трудов догов" finds "трудового договору"); the best matches first.
 */
@Composable
fun SearchSection(info: Library.Info, query: String, onQuery: (String) -> Unit, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val results by produceState<List<DocRow>?>(emptyList(), info, query) {
        if (query.isBlank()) {
            value = emptyList()
            return@produceState
        }
        delay(PAUSE_MS)
        value = null
        value = try {
            Library.read { s -> Laws.byPaths(s.db, s.search(query, RESULTS).map { it.first }) }
        } catch (_: Exception) {
            emptyList()
        }
    }
    SearchList(query, onQuery, results, rememberNames(info.fields), onOpen, modifier)
}

/** The field and what it found; [results] is null while the search runs. */
@Composable
fun SearchList(query: String, onQuery: (String) -> Unit, results: List<DocRow>?, names: Names, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = READING_WIDTH).fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "field") {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQuery,
                    label = { Text(stringResource(R.string.search_field)) },
                    placeholder = { Text(stringResource(R.string.search_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { onQuery("") }) {
                                Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.clear))
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item(key = "status") {
                val text = when {
                    query.isBlank() -> stringResource(R.string.search_about)
                    results == null -> stringResource(R.string.search_running)
                    results.isEmpty() -> stringResource(R.string.search_nothing)
                    results.size >= RESULTS -> stringResource(R.string.search_best, results.size)
                    else -> pluralStringResource(R.plurals.documents_count, results.size, results.size)
                }
                // Said by TalkBack when the results change
                Text(
                    text,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            items(results.orEmpty(), key = { it.path }) { DocCard(it, names, onOpen) }
        }
    }
}

/** The documents followed, newest first; tapping one opens it. */
@Composable
fun FollowedSection(info: Library.Info, followed: List<String>, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val rows by produceState<List<DocRow>?>(null, info, followed) {
        value = try {
            Library.read { Laws.byPaths(it.db, followed) }
        } catch (_: Exception) {
            emptyList()
        }
    }
    val names = rememberNames(info.fields)
    val found = rows
    when {
        followed.isEmpty() -> Empty(stringResource(R.string.empty_followed), modifier, title = false)
        found == null -> Empty(stringResource(R.string.list_reading), modifier, title = false)
        else -> FollowedList(found, names, onOpen, modifier)
    }
}

@Composable
fun FollowedList(rows: List<DocRow>, names: Names, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = READING_WIDTH).fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "about") {
                Text(stringResource(R.string.followed_about), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
            }
            items(rows, key = { it.path }) { DocCard(it, names, onOpen) }
        }
    }
}
