package com.example.powertracker.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.powertracker.models.Token
import com.example.powertracker.navigation.Routes
import com.example.powertracker.ui.components.AddButton
import com.example.powertracker.ui.components.EmptyState
import com.example.powertracker.ui.components.ErrorMessage
import com.example.powertracker.ui.components.Group
import com.example.powertracker.ui.components.GroupDivider
import com.example.powertracker.ui.components.ScreenHeader
import com.example.powertracker.ui.components.ScreenMargin
import com.example.powertracker.ui.components.SectionTitle
import com.example.powertracker.ui.components.formatDay
import com.example.powertracker.ui.components.formatGhs
import com.example.powertracker.ui.components.formatKwh
import com.example.powertracker.ui.components.formatMonth
import com.example.powertracker.ui.components.formatTokenCode
import com.example.powertracker.ui.components.parseIsoDate
import com.example.powertracker.ui.theme.tabular
import com.example.powertracker.viewmodel.TokenScreenViewModel

@Composable
fun TokenHistoryScreen(navController: NavController) {
    val viewModel: TokenScreenViewModel = viewModel { TokenScreenViewModel() }

    // Runs again on return from "Add token", so the new token shows up.
    LaunchedEffect(Unit) { viewModel.loadTokens() }

    TokensContent(
        tokens = viewModel.tokens,
        isLoading = viewModel.isLoading.value,
        error = viewModel.error.value,
        onRefresh = viewModel::loadTokens,
        onAddToken = { navController.navigate(Routes.ADD_TOKEN) }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TokensContent(
    tokens: List<Token>,
    isLoading: Boolean,
    error: String?,
    onRefresh: () -> Unit,
    onAddToken: () -> Unit,
) {
    val snapshot = tokens.toList()
    val months = remember(snapshot) {
        snapshot.groupBy { token -> parseIsoDate(token.purchaseDate)?.let(::formatMonth) ?: "No date" }
            .toList()
    }

    Scaffold(
        topBar = { ScreenHeader("Tokens") },
        floatingActionButton = {
            if (tokens.isNotEmpty()) AddButton("Add token", onAddToken)
        }
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = isLoading,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize().padding(padding)
        ) {
            if (tokens.isEmpty() && !isLoading && error == null) {
                EmptyState(
                    icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                    title = "No tokens yet",
                    message = "Each time you buy power, add the token here. It tops up your balance and keeps a record of what you spent.",
                    actionText = "Add token",
                    onAction = onAddToken
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    // Leaves room to scroll the last row clear of the add button.
                    contentPadding = PaddingValues(
                        start = ScreenMargin, end = ScreenMargin, top = 4.dp, bottom = 96.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    if (error != null) {
                        item { ErrorMessage(error, onRetry = onRefresh) }
                    }
                    months.forEach { (month, monthTokens) ->
                        item { MonthOfTokens(month, monthTokens) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthOfTokens(month: String, tokens: List<Token>) {
    Column {
        // These rows wrap instead of colliding when the text size is turned up.
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SectionTitle(month, Modifier.padding(end = 16.dp))
            Text(
                formatGhs(tokens.sumOf { it.amount }),
                style = MaterialTheme.typography.titleMedium.tabular
            )
        }
        Group {
            tokens.forEachIndexed { index, token ->
                if (index > 0) GroupDivider()
                TokenItem(token)
            }
        }
    }
}

@Composable
private fun TokenItem(token: Token) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.padding(16.dp)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                formatKwh(token.units),
                style = MaterialTheme.typography.titleMedium.tabular,
                modifier = Modifier.padding(end = 16.dp)
            )
            Text(
                formatGhs(token.amount),
                style = MaterialTheme.typography.bodyLarge.tabular
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                formatTokenCode(token.tokenCode),
                style = MaterialTheme.typography.bodySmall.tabular,
                color = muted,
                modifier = Modifier.weight(1f)
            )
            Text(
                parseIsoDate(token.purchaseDate)?.let(::formatDay) ?: token.purchaseDate,
                style = MaterialTheme.typography.bodySmall,
                color = muted
            )
        }
    }
}
