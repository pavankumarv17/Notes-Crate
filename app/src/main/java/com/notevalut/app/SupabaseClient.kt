package com.notevalut.app

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class SupabaseClient(context: Context) {
    private val prefs = context.getSharedPreferences("note_valut", Context.MODE_PRIVATE)
    private val http = OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
    private val base = BuildConfig.SUPABASE_URL.trimEnd('/')
    private val anon = BuildConfig.SUPABASE_ANON_KEY
    var session: Session? = null
        private set

    init {
        val token = prefs.getString("token", null)
        val uid = prefs.getString("uid", null)
        val email = prefs.getString("email", null)
        if (token != null && uid != null && email != null) session = Session(token, uid, email)
    }
    fun configured() = base.startsWith("https://") && anon.isNotBlank()
    private fun request(path: String, token: String? = session?.accessToken): Request.Builder {
        val b = Request.Builder().url("$base$path").header("apikey", anon).header("Accept", "application/json")
        if (token != null) b.header("Authorization", "Bearer $token") else b.header("Authorization", "Bearer $anon")
        return b
    }
    private suspend fun call(req: Request): String = withContext(Dispatchers.IO) {
        http.newCall(req).execute().use { r -> val body = r.body?.string().orEmpty(); if (!r.isSuccessful) error("Server ${r.code}: ${body.take(350)}"); body }
    }
    suspend fun signIn(email: String, password: String) {
        val body = JSONObject().put("email", email).put("password", password).toString().toRequestBody("application/json".toMediaType())
        val json = JSONObject(call(request("/auth/v1/token?grant_type=password", null).post(body).build()))
        saveSession(json, email)
    }
    suspend fun signUp(email: String, password: String) {
        val body = JSONObject().put("email", email).put("password", password).toString().toRequestBody("application/json".toMediaType())
        val json = JSONObject(call(request("/auth/v1/signup", null).post(body).build()))
        if (json.has("access_token")) saveSession(json, email) else error("Account created. Check your email to confirm, then sign in.")
    }
    private fun saveSession(j: JSONObject, email: String) {
        val token = j.optString("access_token"); val uid = j.optJSONObject("user")?.optString("id") ?: ""
        if (token.isBlank() || uid.isBlank()) error("No active session. Confirm your email, then sign in.")
        session = Session(token, uid, email)
        prefs.edit().putString("token", token).putString("uid", uid).putString("email", email).apply()
    }
    fun signOut() { session = null; prefs.edit().clear().apply() }
    suspend fun resources(search: String = ""): List<ResourceItem> {
        val q = if (search.isBlank()) "" else "&or=(title.ilike.*${Uri.encode(search)}*,description.ilike.*${Uri.encode(search)}*)"
        val raw = call(request("/rest/v1/resources?select=id,title,description,category,file_name,storage_path,uploader_id,status&status=eq.approved&order=created_at.desc$q").get().build())
        val a = JSONArray(raw); return (0 until a.length()).map { i -> val o=a.getJSONObject(i); ResourceItem(o.getString("id"),o.getString("title"),o.optString("description"),o.optString("category"),o.optString("file_name"),o.getString("storage_path"),o.getString("uploader_id"),o.optString("status")) }
    }
    suspend fun submitResource(title: String, description: String, category: String, fileName: String, bytes: ByteArray) {
        val s = session ?: error("Please sign in first")
        val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_").take(100)
        val path = "${s.userId}/${System.currentTimeMillis()}_$safeName"
        val upload = request("/storage/v1/object/resource-files/$path").header("Content-Type", "application/octet-stream").header("x-upsert", "false").post(bytes.toRequestBody("application/octet-stream".toMediaType())).build()
        call(upload)
        val row = JSONObject().put("title",title).put("description",description).put("category",category).put("file_name",fileName).put("storage_path",path).put("uploader_id",s.userId).put("status","pending")
        val insert = request("/rest/v1/resources").header("Content-Type","application/json").header("Prefer","return=minimal").post(row.toString().toRequestBody("application/json".toMediaType())).build()
        call(insert)
    }
    suspend fun requestResource(title: String, details: String) {
        val s=session ?: error("Please sign in first")
        val row=JSONObject().put("title",title).put("details",details).put("requester_id",s.userId)
        call(request("/rest/v1/resource_requests").header("Content-Type","application/json").post(row.toString().toRequestBody("application/json".toMediaType())).build())
    }
    suspend fun downloadUrl(path: String): String {
        val raw=call(request("/storage/v1/object/sign/resource-files/${path.split('/').joinToString("/") { Uri.encode(it) }}").header("Content-Type","application/json").post(JSONObject().put("expiresIn",600).toString().toRequestBody("application/json".toMediaType())).build())
        return base + "/storage/v1" + JSONObject(raw).getString("signedURL")
    }
}
