package com.labelapp.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddProductSheet(vm: AppViewModel, onDone: () -> Unit) {
    val iconList by vm.iconList.collectAsState()
    val iconCache by vm.iconCache.collectAsState()
    val generatingIcon by vm.generatingIcon.collectAsState()
    val generatedFilename by vm.generatedIconFilename.collectAsState()

    LaunchedEffect(Unit) { vm.loadIconList() }

    var name by remember { mutableStateOf("") }
    var selectedIcon by remember { mutableStateOf("") }
    var quantityText by remember { mutableStateOf("1") }
    var calories by remember { mutableStateOf("") }
    var protein by remember { mutableStateOf("") }
    var iconDescription by remember { mutableStateOf("") }
    val quantity = quantityText.toIntOrNull() ?: 0
    val canCreate = name.isNotBlank() && selectedIcon.isNotEmpty() && quantity in 1..10

    // Auto-select generated icon when it arrives
    LaunchedEffect(generatedFilename) {
        if (generatedFilename != null) selectedIcon = generatedFilename!!
    }

    // Pre-select first icon when list loads
    LaunchedEffect(iconList) {
        if (selectedIcon.isEmpty() && iconList.isNotEmpty()) selectedIcon = iconList.first()
    }

    ModalBottomSheet(onDismissRequest = {
        vm.clearGeneratedIcon()
        onDone()
    }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {

            Text("Новая позиция", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Название продукта") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            Spacer(Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NutritionInput("Калорийность", calories, { calories = it }, Modifier.weight(1f))
                NutritionInput("Белок", protein, { protein = it }, Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Кол-во:", Modifier.weight(1f))
                TextButton(
                    onClick = { quantityText = (quantity - 1).toString() },
                    enabled = quantity > 1,
                    modifier = Modifier.semantics { contentDescription = "Уменьшить количество" },
                ) { Text("−") }
                OutlinedTextField(
                    value = quantityText,
                    onValueChange = { next ->
                        if (next.isEmpty()) quantityText = ""
                        else if (next.all { it in '0'..'9' }) {
                            quantityText = (next.toIntOrNull() ?: 10).coerceAtMost(10).toString()
                        }
                    },
                    modifier = Modifier.width(66.dp).semantics { contentDescription = "Количество" },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                )
                TextButton(
                    onClick = { quantityText = (quantity + 1).toString() },
                    enabled = quantity < 10,
                    modifier = Modifier.semantics { contentDescription = "Увеличить количество" },
                ) { Text("+") }
            }
            Spacer(Modifier.height(8.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { vm.clearGeneratedIcon(); onDone() }) { Text("Отмена") }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        if (canCreate) {
                            vm.addAndPrint(name.trim(), selectedIcon, quantity, calories.toIntOrNull(), protein.toIntOrNull())
                            vm.clearGeneratedIcon()
                            onDone()
                        }
                    },
                    enabled = canCreate,
                ) { Text("Создать и печатать") }
            }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            OutlinedTextField(
                value = iconDescription,
                onValueChange = { iconDescription = it },
                label = { Text("Опишите иконку") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Иконка", style = MaterialTheme.typography.labelMedium)
                OutlinedButton(
                    onClick = {
                        val description = iconDescription.trim().ifBlank { name.trim() }
                        if (iconDescription.isBlank()) iconDescription = description
                        vm.generateIcon(description)
                    },
                    enabled = (iconDescription.isNotBlank() || name.isNotBlank()) && !generatingIcon,
                ) {
                    if (generatingIcon) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(if (generatingIcon) "Генерация…" else "Создать иконку")
                }

            }
            Spacer(Modifier.height(4.dp))

            LazyVerticalGrid(
                columns = GridCells.Adaptive(64.dp),
                modifier = Modifier.fillMaxWidth().height(320.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                items(iconList) { filename ->
                    LaunchedEffect(filename) { vm.loadIcon(filename) }
                    val bitmap = iconCache[filename]?.asImageBitmap()
                    Box(
                        Modifier
                            .padding(4.dp)
                            .size(56.dp)
                            .border(2.dp, if (filename == selectedIcon) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable { selectedIcon = filename },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (bitmap != null) Image(bitmap, contentDescription = filename, modifier = Modifier.size(48.dp))
                        else Box(Modifier.size(48.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun NutritionInput(label: String, value: String, onValueChange: (String) -> Unit, modifier: Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { next ->
            if (next.isEmpty() || (next.length <= 10 && next.all { it in '0'..'9' } && next.toIntOrNull() != null)) {
                onValueChange(next)
            }
        },
        label = { Text(label) },
        modifier = modifier,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
    )
}
