@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.cinnamon.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import com.sosauce.cinnamon.R

private const val PAGING_ERROR_KEY = "paging_error"
private const val PAGING_APPEND_KEY = "paging_append"

fun <T : Any> LazyListScope.pagingLoadStates(items: LazyPagingItems<T>) {
    if (items.loadState.refresh is LoadState.Error) {
        item(PAGING_ERROR_KEY) { PagingLoadError(items::retry) }
    }

    when (items.loadState.append) {
        is LoadState.Loading -> item(PAGING_APPEND_KEY) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator()
            }
        }

        is LoadState.Error -> item(PAGING_APPEND_KEY) { PagingLoadError(items::retry) }
        else -> Unit
    }
}

@Composable
private fun PagingLoadError(onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.generic_error),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMediumEmphasized
        )
        Button(onClick = onRetry, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(R.string.retry))
        }
    }
}
