package com.sovetchik.screen.settings
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sovetchik.core.Constants
import com.sovetchik.core.Category
import com.sovetchik.core.TriggerHit

@Composable
fun CategoryDetail(
    category: Category,
    onBack: () -> Unit,
    onTriggerAdded: (String) -> Unit,
    onTriggerRemoved: (String) -> Unit
) {
    val (inputText, setInputText) = remember { mutableStateOf("") }
    val (triggers, setTriggers) = remember(category) { 
        mutableStateOf(category.userTriggers + category.proposedTriggers) 
    }
    
    LaunchedEffect(category) {
        setTriggers(category.userTriggers + category.proposedTriggers)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.Top,
        horizontalAlignment = Alignment.Start
    ) {
        // Header with back button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = androidx.compose.material.icons.Icons.Default.ArrowBack,
                    contentDescription = "Назад"
                )
            }
            
            Text(
                text = category.titleRu,
                style = MaterialTheme.typography.titleLarge
            )
            
            Spacer(modifier = Modifier.size(48.dp)) // For alignment
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Proposed triggers section
        if (category.proposedTriggers.isNotEmpty()) {
            Text(
                text = "Предложенные слова",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            
            if (!category.isHard) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                ) {
                    items(category.proposedTriggers) { trigger ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = triggers.contains(trigger),
                                onCheckedChange = { isChecked ->
                                    if (isChecked) {
                                        // Add to user triggers
                                        if (category.userTriggers.size < Constants.MAX_USER_TRIGGERS_PER_CATEGORY) {
                                            onTriggerAdded(trigger)
                                        }
                                    } else {
                                        // Remove from user triggers
                                        onTriggerRemoved(trigger)
                                    }
                                }
                            )
                            Text(
                                text = trigger,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = "Эти слова проверяются всегда и не отключаются",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier.padding(bottom = 16.dp)
                )
                
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                ) {
                    items(category.proposedTriggers) { trigger ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = true, onCheckedChange = null,
                                enabled = false
                            )
                            Text(
                                text = trigger,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(24.dp))
        }

        // User triggers section
        Text(
            text = "Свои слова",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        val maxTriggers = Constants.MAX_USER_TRIGGERS_PER_CATEGORY
        val currentCount = category.userTriggers.size
        
        Text(
            text = "$currentCount/$maxTriggers",
            style = MaterialTheme.typography.bodyMedium,
            color = if (currentCount >= maxTriggers) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            modifier = Modifier.padding(bottom = 8.dp)
        )

        // Input for adding new triggers
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { setInputText(it) },
                label = { Text("Добавить слово") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            )
            
            Button(
                onClick = {
                    if (inputText.isNotBlank() && 
                        !category.userTriggers.contains(inputText) &&
                        category.userTriggers.size < maxTriggers) {
                        onTriggerAdded(inputText)
                        setInputText("")
                    }
                },
                enabled = inputText.isNotBlank() && 
                         !category.userTriggers.contains(inputText) &&
                         category.userTriggers.size < maxTriggers
            ) {
                Text("Добавить")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // User triggers list
        if (category.userTriggers.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
            ) {
                items(category.userTriggers) { trigger ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = trigger,
                            modifier = Modifier.weight(1f)
                        )
                        
                        IconButton(onClick = { onTriggerRemoved(trigger) }) {
                            Icon(
                                imageVector = androidx.compose.material.icons.Icons.Filled.Delete,
                                contentDescription = "Удалить"
                            )
                        }
                    }
                }
            }
        } else {
            Text(
                text = "Список пуст",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}
