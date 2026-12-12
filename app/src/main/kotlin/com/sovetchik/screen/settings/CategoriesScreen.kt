package com.sovetchik.screen.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sovetchik.core.AppState
import com.sovetchik.core.policy.builtInCategories

@Composable
fun CategoriesScreen(
    state: AppState,
    onCategoryToggle: (Int) -> Unit,
    onCategoryDetail: (Int) -> Unit
) {
    val categoriesList = state.categories.ifEmpty { builtInCategories() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        itemsIndexed(categoriesList) { index, category ->
            val isEnabled = category.enabled
            val disabledSet = category.disabledTriggers.map { it.lowercase() }.toSet()
            val activeWords = (category.userTriggers + category.proposedTriggers)
                .filter { it.lowercase() !in disabledSet }
                .distinct()

            val wordsPreview = when {
                activeWords.isEmpty() -> "Нет активных слов — нажмите, чтобы добавить"
                activeWords.size <= 6 -> "Слова: " + activeWords.joinToString(", ")
                else -> "Слова: " + activeWords.take(6).joinToString(", ") + " и ещё ${activeWords.size - 6}"
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onCategoryDetail(index) },
                colors = CardDefaults.cardColors(
                    containerColor = if (isEnabled) {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                    }
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = category.titleRu,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isEnabled) MaterialTheme.colorScheme.onSurface else Color.Gray,
                            modifier = Modifier.weight(1f)
                        )

                        Switch(
                            checked = isEnabled,
                            onCheckedChange = { onCategoryToggle(index) },
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = wordsPreview,
                            fontSize = 16.sp,
                            lineHeight = 22.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            color = if (isEnabled) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                Color.Gray
                            },
                            modifier = Modifier.weight(1f)
                        )

                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Открыть слова категории",
                            tint = if (isEnabled) MaterialTheme.colorScheme.primary else Color.Gray,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
            }
        }
    }
}
