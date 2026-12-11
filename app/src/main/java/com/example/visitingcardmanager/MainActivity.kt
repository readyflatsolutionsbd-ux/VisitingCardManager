package com.example.visitingcardmanager

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = CardDatabase.get(this).cardDao()
        setContent { MaterialTheme { Surface(Modifier.fillMaxSize()) { CardManagerScreen(dao) } } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardManagerScreen(dao: CardDao) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    val cards by (if (query.isBlank()) dao.observeAll() else dao.search(query))
        .collectAsState(initial = emptyList())
    var editing by remember { mutableStateOf<VisitingCard?>(null) }
    var status by remember { mutableStateOf("") }
    var pendingSide by remember { mutableStateOf("front") }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var showAddMenu by remember { mutableStateOf(false) }

    fun applyImage(path: String, side: String) {
        if (side == "back" && editing != null) {
            editing = editing!!.copy(backImagePath = path)
            status = "Back image attached. Save the card to keep the change."
            return
        }
        val image = InputImage.fromFilePath(context, Uri.fromFile(File(path)))
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(image)
            .addOnSuccessListener { result ->
                val parsed = parseText(result.text)
                val scanned = VisitingCard(imagePath = path, rawText = result.text,
                    name = parsed.name, company = parsed.company, phone = parsed.phone,
                    email = parsed.email, website = parsed.website, address = parsed.address)
                if (result.text.isBlank()) {
                    editing = scanned
                    status = "No readable text found. Please enter the details manually."
                } else {
                    scope.launch {
                        if (dao.count() >= 1000) {
                            editing = scanned
                            status = "Storage limit reached (1,000 cards). Export or delete a card before adding another."
                        } else {
                            val duplicate = dao.findDuplicate(scanned.phone.trim(), scanned.email.trim())
                            if (duplicate != null) {
                                editing = scanned
                                status = "Possible duplicate of ${duplicate.name.ifBlank { duplicate.company }}. Check the details before saving."
                            } else {
                                val newId = dao.insert(scanned)
                                status = "Card scanned and saved automatically (ID $newId). Tap the saved card to review or edit details."
                            }
                        }
                    }
                }
            }
            .addOnFailureListener {
                editing = VisitingCard(imagePath = path)
                status = "OCR could not read the card. Enter details manually."
            }
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) scope.launch {
            try {
                val path = withContext(Dispatchers.IO) {
                    val input = context.contentResolver.openInputStream(uri)!!
                    val bitmap = BitmapFactory.decodeStream(input)
                    input.close()
                    saveBitmap(context, bitmap)
                }
                applyImage(path, pendingSide)
            } catch (e: Exception) { status = "Could not open image: ${e.message}" }
        }
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val file = pendingCameraFile
        if (ok && file != null) scope.launch {
            try {
                val saved = withContext(Dispatchers.IO) {
                    val bitmap = BitmapFactory.decodeFile(file.absolutePath)
                    saveBitmap(context, bitmap)
                }
                applyImage(saved, pendingSide)
            } catch (e: Exception) { status = "Could not save camera image: ${e.message}" }
        }
    }

    val csvExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch {
            try {
                val all = dao.observeAll()
                val snapshot = withContext(Dispatchers.IO) { all.first() }
                val csv = buildString {
                    appendLine("ID,Name,Company,Phone,Email,Tag,Photo URL,Created At")
                    snapshot.forEach { c ->
                        appendLine(listOf(c.id.toString(), c.name, c.company, c.phone, c.email, c.tag,
                            c.imagePath, SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(c.createdAt)))
                            .joinToString(",") { csvEscape(it) })
                    }
                }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(csv) }
                }
                status = "CSV contact export completed."
            } catch (e: Exception) { status = "Export failed: ${e.message}" }
        }
    }

    fun launchCamera(side: String) {
        pendingSide = side
        val file = File(context.cacheDir, "capture_${System.currentTimeMillis()}.jpg")
        pendingCameraFile = file
        val uri = FileProvider.getUriForFile(context, context.packageName + ".provider", file)
        camera.launch(uri)
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Visiting Card Manager") },
            actions = { TextButton(onClick = { csvExport.launch("visiting_cards.csv") }) { Text("Export CSV") } }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddMenu = true }) { Icon(Icons.Default.Add, contentDescription = "Add card") }
        }
    ) { padding ->
        Column(Modifier.padding(padding).padding(16.dp)) {
            Text("${cards.size} / 1,000 cards saved", style = MaterialTheme.typography.titleMedium)
            LinearProgressIndicator(progress = { (cards.size / 1000f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
            OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(),
                label = { Text("Search name, company, phone, email or designation") },
                leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true)
            Spacer(Modifier.height(12.dp))
            if (cards.isEmpty()) Text("No cards yet. Tap + to scan or import a card.")
            else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(cards, key = { it.id }) { card ->
                    Card(Modifier.fillMaxWidth().clickable { editing = card }) {
                        Column(Modifier.padding(12.dp)) {
                            Text(card.name.ifBlank { "Name not recognized" }, style = MaterialTheme.typography.titleMedium)
                            if (card.company.isNotBlank()) Text(card.company)
                            if (card.designation.isNotBlank()) Text(card.designation)
                            if (card.phone.isNotBlank()) Text(card.phone)
                            if (card.email.isNotBlank()) Text(card.email)
                            Text(if (card.backImagePath.isNotBlank()) "Front + back images" else "Front image",
                                style = MaterialTheme.typography.labelSmall)
                            Text("Tap to edit", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }

    if (showAddMenu) AlertDialog(onDismissRequest = { showAddMenu = false },
        title = { Text("Add visiting card") },
        text = { Text("Choose how to add the FRONT of the card.") },
        confirmButton = { TextButton(onClick = { showAddMenu = false; launchCamera("front") }) { Text("Use camera") } },
        dismissButton = { TextButton(onClick = { showAddMenu = false; pendingSide = "front"; gallery.launch("image/*") }) { Text("Choose image") } })

    editing?.let { card ->
        CardEditor(card, onDismiss = { editing = null }, onAddBackGallery = {
            pendingSide = "back"; gallery.launch("image/*")
        }, onAddBackCamera = { launchCamera("back") }, onSave = { updated ->
            scope.launch {
                if (updated.id == 0L && dao.count() >= 1000) status = "Storage limit reached (1,000 cards)."
                else {
                    val duplicate = dao.findDuplicate(updated.phone.trim(), updated.email.trim())
                    if (duplicate != null && duplicate.id != updated.id) {
                        status = "Possible duplicate found: ${duplicate.name.ifBlank { duplicate.company }}. Check your saved list before adding."
                    } else {
                        if (updated.id == 0L) dao.insert(updated) else dao.update(updated)
                        editing = null
                        status = "Card saved on this phone."
                    }
                }
            }
        }, onDelete = { scope.launch { dao.delete(card); editing = null } })
    }
    if (status.isNotBlank()) AlertDialog(onDismissRequest = { status = "" },
        confirmButton = { TextButton(onClick = { status = "" }) { Text("OK") } }, text = { Text(status) })
}

@Composable
fun CardEditor(card: VisitingCard, onDismiss: () -> Unit,
    onAddBackGallery: () -> Unit, onAddBackCamera: () -> Unit,
    onSave: (VisitingCard) -> Unit, onDelete: () -> Unit) {
    var name by remember(card.id) { mutableStateOf(card.name) }
    var company by remember(card.id) { mutableStateOf(card.company) }
    var designation by remember(card.id) { mutableStateOf(card.designation) }
    var phone by remember(card.id) { mutableStateOf(card.phone) }
    var whatsapp by remember(card.id) { mutableStateOf(card.whatsapp) }
    var email by remember(card.id) { mutableStateOf(card.email) }
    var website by remember(card.id) { mutableStateOf(card.website) }
    var address by remember(card.id) { mutableStateOf(card.address) }
    var tag by remember(card.id) { mutableStateOf(card.tag) }
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text(if (card.id == 0L) "Review new card" else "Edit visiting card") },
        text = {
            Column(Modifier.heightIn(max = 540.dp)) {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    item { Field("Name", name) { name = it } }
                    item { Field("Company", company) { company = it } }
                    item { Field("Designation", designation) { designation = it } }
                    item { Field("Phone", phone, KeyboardType.Phone) { phone = it } }
                    item { Field("WhatsApp", whatsapp, KeyboardType.Phone) { whatsapp = it } }
                    item { Field("Email", email, KeyboardType.Email) { email = it } }
                    item { Field("Website", website) { website = it } }
                    item { Field("Address", address) { address = it } }
                    item { Field("Tag", tag) { tag = it } }
                    item { Text(if (card.backImagePath.isBlank()) "Back image not added" else "Back image attached") }
                    item { Row {
                        TextButton(onClick = onAddBackCamera) { Text("Capture back") }
                        TextButton(onClick = onAddBackGallery) { Text("Choose back image") }
                    } }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(card.copy(name=name, company=company,
            designation=designation, phone=phone, whatsapp=whatsapp, email=email,
            website=website, address=address, tag=tag)) }) { Text("Save") } },
        dismissButton = { Row {
            if (card.id != 0L) TextButton(onClick = onDelete) { Text("Delete") }
            TextButton(onClick = onDismiss) { Text("Cancel") }
        } })
}

@Composable
fun Field(label: String, value: String, type: KeyboardType = KeyboardType.Text, onValue: (String) -> Unit) {
    OutlinedTextField(value, onValue, label = { Text(label) }, modifier = Modifier.fillMaxWidth(),
        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = type))
}

data class Parsed(val name: String = "", val company: String = "", val phone: String = "",
    val email: String = "", val website: String = "", val address: String = "")

fun parseText(text: String): Parsed {
    val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
    val email = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}").find(text)?.value.orEmpty()
    val website = Regex("(?i)(https?://)?(www\\.)?[a-z0-9-]+\\.[a-z]{2,}(/[\\w./-]*)?").find(text)?.value.orEmpty()
    val phone = Regex("(\\+?\\d[\\d ()-]{7,}\\d)").find(text)?.value.orEmpty()
    val name = lines.firstOrNull { it.length in 3..45 && !it.contains("@") && !it.matches(Regex(".*\\d{5,}.*")) }.orEmpty()
    val company = lines.drop(1).firstOrNull { it != name && it.length < 65 }.orEmpty()
    val address = lines.firstOrNull { it.contains(",") || it.contains("Road", true) ||
        it.contains("Street", true) || it.contains("Dhaka", true) }.orEmpty()
    return Parsed(name, company, phone, email, website, address)
}

fun saveBitmap(context: android.content.Context, bitmap: Bitmap): String {
    val dir = File(context.filesDir, "card_images").apply { mkdirs() }
    val file = File(dir, "card_${System.currentTimeMillis()}.jpg")
    FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
    return file.absolutePath
}

fun csvEscape(value: String): String = "\"" + value.replace("\"", "\"\"") + "\""
