package com.printlab.slicer

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PrintLabApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrintLabApp() {
    var modelUri by remember { mutableStateOf<Uri?>(null) }
    var modelName by remember { mutableStateOf("No model selected") }
    var imageName by remember { mutableStateOf("No image selected") }

    val modelPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            modelUri = uri
            modelName = uri.lastPathSegment ?: "Model selected"
        }
    }
    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        imageName = uri?.lastPathSegment ?: if (uri != null) "Image selected" else "No image selected"
    }

    MaterialTheme {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("PrintLab Slicer")
                            Text("3D printing workspace", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("Your next print starts here", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Import a model to begin. This starter build can select files; 3D preview and slicing still need to be integrated.",
                    style = MaterialTheme.typography.bodyMedium
                )

                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Model workspace", style = MaterialTheme.typography.titleMedium)
                        Surface(
                            modifier = Modifier.fillMaxWidth().height(190.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.large
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(42.dp))
                                    Spacer(Modifier.height(8.dp))
                                    Text("3D preview will appear here")
                                }
                            }
                        }
                        Text(modelName, style = MaterialTheme.typography.bodySmall)
                        Button(
                            onClick = { modelPicker.launch(arrayOf("model/stl", "application/octet-stream", "model/3mf", "*/*")) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Import STL / 3MF")
                        }
                    }
                }

                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Image to 3D", style = MaterialTheme.typography.titleMedium)
                        Text("Choose a reference image. AI conversion is not connected in this starter build.")
                        Text(imageName, style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(
                            onClick = { imagePicker.launch("image/*") },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Choose image")
                        }
                    }
                }

                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Slicing", style = MaterialTheme.typography.titleMedium)
                        Text("Slicing engine not yet integrated. No G-code is generated by this version.")
                        LinearProgressIndicator(progress = { 0f }, modifier = Modifier.fillMaxWidth())
                        Text("Not sliced", color = MaterialTheme.colorScheme.secondary)
                    }
                }

                Text(
                    "Next development steps: real model rendering, slicing engine, multicolor toolpaths, then Bambu A1 connectivity.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}
