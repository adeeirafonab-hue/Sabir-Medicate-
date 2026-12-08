package com.example.data.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class AppsScriptSyncService {

    private val client = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun syncFullBackup(
        scriptUrl: String,
        ownerEmail: String,
        storeName: String,
        summary: String,
        dataJson: JSONObject,
        sendEmail: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = scriptUrl.trim()
            require(cleanUrl.startsWith("https://script.google.com/")) {
                "Please enter a valid Google Apps Script Web App URL (https://script.google.com/...)."
            }
            val payload = JSONObject().apply {
                put("storeName", storeName)
                put("type", "FullBackup")
                put("ownerEmail", ownerEmail.trim())
                put("sendEmail", sendEmail && ownerEmail.isNotBlank())
                put("summary", summary)
                put("data", dataJson)
            }
            val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url(cleanUrl)
                .post(body)
                .build()

            client.newCall(request).execute().use { response ->
                val respText = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("Sync failed (HTTP ${response.code}). Verify Web App access is set to 'Anyone'.")
                }
                val parsed = runCatching { JSONObject(respText) }.getOrNull()
                if (parsed?.optString("status") == "error") {
                    throw IllegalStateException(parsed.optString("message", "Apps Script returned an error."))
                }
                val emailNote = if (sendEmail && ownerEmail.isNotBlank()) " & Gmail summary sent" else ""
                "Backed up to Google Sheets$emailNote!"
            }
        }
    }

    suspend fun sendGmailOtp(
        scriptUrl: String,
        ownerEmail: String,
        otpCode: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = scriptUrl.trim()
            require(cleanUrl.startsWith("https://script.google.com/")) {
                "Configure your Google Apps Script Web App URL in Admin Settings first."
            }
            require(ownerEmail.contains("@")) {
                "Configure your Owner Gmail address in Admin Settings first."
            }
            val payload = JSONObject().apply {
                put("type", "SendOtp")
                put("ownerEmail", ownerEmail.trim())
                put("otp", otpCode)
                put("storeName", "Sabir Medicate (Challyan)")
            }
            val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url(cleanUrl)
                .post(body)
                .build()

            client.newCall(request).execute().use { response ->
                val respText = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("OTP request failed (HTTP ${response.code}).")
                }
                val parsed = runCatching { JSONObject(respText) }.getOrNull()
                if (parsed?.optString("status") == "error") {
                    throw IllegalStateException(parsed.optString("message", "Apps Script error sending OTP."))
                }
                "6-digit OTP sent to ${ownerEmail.trim()}!"
            }
        }
    }

    suspend fun fetchLatestCloudBackup(scriptUrl: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = scriptUrl.trim()
            require(cleanUrl.startsWith("https://script.google.com/")) {
                "Enter a valid Google Apps Script Web App URL first."
            }
            val request = Request.Builder()
                .url(cleanUrl)
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val respText = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("Cloud restore failed (HTTP ${response.code}).")
                }
                val root = JSONObject(respText)
                if (root.optString("status") == "error") {
                    throw IllegalStateException(root.optString("message", "No backup found in Sheet."))
                }
                val dataStr = root.optString("data")
                require(dataStr.isNotBlank()) { "No backup snapshot found in Google Sheet yet." }
                dataStr
            }
        }
    }

    companion object {
        val GOOGLE_APPS_SCRIPT_SNIPPET: String = """
function doPost(e) {
  try {
    var sheet = SpreadsheetApp.getActiveSpreadsheet().getActiveSheet();
    var payload = JSON.parse(e.postData.contents);
    var timestamp = new Date();

    if (payload.type === "SendOtp" && payload.ownerEmail && payload.otp) {
      MailApp.sendEmail({
        to: payload.ownerEmail,
        subject: "Sabir Medicate — Owner Verification OTP: " + payload.otp,
        body: "Your 6-digit Owner PIN Verification OTP for Sabir Medicate (Challyan) is: " + payload.otp + "\n\nDo not share this code with anyone."
      });
      return ContentService.createTextOutput(JSON.stringify({ status: "success", time: timestamp }))
        .setMimeType(ContentService.MimeType.JSON);
    }

    sheet.appendRow([
      timestamp,
      payload.storeName || "All Stores",
      payload.type || "FullBackup",
      JSON.stringify(payload.data)
    ]);

    if (payload.sendEmail && payload.ownerEmail) {
      MailApp.sendEmail({
        to: payload.ownerEmail,
        subject: "Sabir Medicate Backup — " + timestamp.toDateString(),
        body: "Automatic backup completed for Sabir Medicate (Challyan).\nTotal Records Synced: " + (payload.summary || "Updated")
      });
    }

    return ContentService.createTextOutput(JSON.stringify({ status: "success", time: timestamp }))
      .setMimeType(ContentService.MimeType.JSON);
  } catch (err) {
    return ContentService.createTextOutput(JSON.stringify({ status: "error", message: err.toString() }))
      .setMimeType(ContentService.MimeType.JSON);
  }
}

function doGet(e) {
  try {
    var sheet = SpreadsheetApp.getActiveSpreadsheet().getActiveSheet();
    var lastRow = sheet.getLastRow();
    if (lastRow < 1) {
      return ContentService.createTextOutput(JSON.stringify({ status: "error", message: "Sheet is empty." }))
        .setMimeType(ContentService.MimeType.JSON);
    }
    var dataCell = sheet.getRange(lastRow, 4).getValue();
    return ContentService.createTextOutput(JSON.stringify({ status: "success", data: dataCell }))
      .setMimeType(ContentService.MimeType.JSON);
  } catch (err) {
    return ContentService.createTextOutput(JSON.stringify({ status: "error", message: err.toString() }))
      .setMimeType(ContentService.MimeType.JSON);
  }
}
        """.trimIndent()
    }
}
