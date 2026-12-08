package com.notevalut.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { MaterialTheme { NoteValutApp() } } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun NoteValutApp() {
    val context= LocalContext.current
    val api= remember { SupabaseClient(context) }
    val scope= rememberCoroutineScope()
    var session by remember { mutableStateOf(api.session) }
    var email by remember { mutableStateOf("") }; var password by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }; var description by remember { mutableStateOf("") }; var category by remember { mutableStateOf("Notes") }
    var query by remember { mutableStateOf("") }; var items by remember { mutableStateOf<List<ResourceItem>>(emptyList()) }
    var message by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }; var tab by remember { mutableStateOf(0) }
    var selectedUri by remember { mutableStateOf<Uri?>(null) }; var selectedName by remember { mutableStateOf("resource.pdf") }
    val picker= rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> selectedUri=uri; uri?.let { selectedName=it.lastPathSegment ?: "resource.bin" } }
    fun runTask(block: suspend () -> Unit) { scope.launch { busy=true; message=""; try { block() } catch(e: Exception) { message=e.message ?: "Something went wrong" } finally { busy=false } } }
    LaunchedEffect(session) { if(session!=null) runTask { items=api.resources() } }
    Scaffold(topBar={ TopAppBar(title={Text("Note Valut")}, actions={ if(session!=null) TextButton(onClick={api.signOut();session=null;items= emptyList()}) { Text("Sign out") } }) }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).fillMaxSize(), verticalArrangement=Arrangement.spacedBy(10.dp)) {
            if(!api.configured()) {
                Text("Backend configuration required", style=MaterialTheme.typography.headlineSmall)
                Text("Add SUPABASE_URL and SUPABASE_ANON_KEY as GitHub Actions secrets/variables, then run the Android build workflow. Also apply the SQL migration in backend/supabase/migrations.")
            } else if(session==null) {
                Text("Share learning resources with your campus", style=MaterialTheme.typography.titleMedium)
                OutlinedTextField(email,{email=it},label={Text("Email")}, modifier=Modifier.fillMaxWidth())
                OutlinedTextField(password,{password=it},label={Text("Password")}, modifier=Modifier.fillMaxWidth())
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Button(enabled=!busy,onClick={runTask { api.signIn(email.trim(),password);session=api.session }}) { Text("Sign in") }
                    OutlinedButton(enabled=!busy,onClick={runTask { api.signUp(email.trim(),password);session=api.session }}) { Text("Create account") }
                }
            } else {
                TabRow(selectedTabIndex=tab) { listOf("Browse","Upload","Request").forEachIndexed { i,s -> Tab(selected=tab==i,onClick={tab=i},text={Text(s)}) } }
                when(tab) {
                    0 -> {
                        OutlinedTextField(query,{query=it},label={Text("Search resources")},modifier=Modifier.fillMaxWidth())
                        Button(enabled=!busy,onClick={runTask { items=api.resources(query) }}) { Text("Search") }
                        LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)) { items(items) { r -> Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp), verticalArrangement=Arrangement.spacedBy(4.dp)) { Text(r.title,style=MaterialTheme.typography.titleMedium); Text(r.description); Text("${r.category} • ${r.fileName}",style=MaterialTheme.typography.labelSmall); Text("Approved resource"); TextButton(onClick={runTask { val url=api.downloadUrl(r.storagePath); context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url))) }) { Text("Download") } } } } } }
                    }
                    1 -> {
                        OutlinedTextField(title,{title=it},label={Text("Resource title")},modifier=Modifier.fillMaxWidth())
                        OutlinedTextField(description,{description=it},label={Text("Description")},modifier=Modifier.fillMaxWidth())
                        OutlinedTextField(category,{category=it},label={Text("Category")},modifier=Modifier.fillMaxWidth())
                        OutlinedButton(onClick={picker.launch("*/*")}) { Text(if(selectedUri==null) "Choose file" else selectedName) }
                        Button(enabled=!busy && title.isNotBlank() && selectedUri!=null,onClick={runTask { val uri=selectedUri!!; val bytes=context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("Cannot read selected file"); if(bytes.size>15*1024*1024) error("File exceeds 15 MB limit"); api.submitResource(title,description,category,selectedName,bytes); title="";description="";selectedUri=null;message="Submitted for moderator approval" } }) { Text("Submit resource") }
                        Text("Uploads are pending until a moderator approves them.",style=MaterialTheme.typography.bodySmall)
                    }
                    else -> {
                        var requestTitle by remember { mutableStateOf("") }; var details by remember { mutableStateOf("") }
                        OutlinedTextField(requestTitle,{requestTitle=it},label={Text("What resource do you need?")},modifier=Modifier.fillMaxWidth())
                        OutlinedTextField(details,{details=it},label={Text("Details")},modifier=Modifier.fillMaxWidth())
                        Button(enabled=!busy && requestTitle.isNotBlank(),onClick={runTask { api.requestResource(requestTitle,details);requestTitle="";details="";message="Request submitted" }}) { Text("Submit request") }
                    }
                }
            }
            if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if(message.isNotBlank()) Text(message,color=MaterialTheme.colorScheme.primary)
        }
    }
}
