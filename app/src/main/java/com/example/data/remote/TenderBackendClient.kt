package com.example.data.remote

import com.example.data.model.TenderFeedItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class TenderBackendClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build(),
) {

    suspend fun fetchTendersFromCustomBackend(
        endpointUrl: String,
        bearerToken: String = "",
    ): Result<List<TenderFeedItem>> = withContext(Dispatchers.IO) {
        val cleanUrl = endpointUrl.trim()
        if (cleanUrl.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("آدرس سرور بک‌اند در تنظیمات وارد نشده است.")
            )
        }
        if (!cleanUrl.startsWith("https://") && !cleanUrl.startsWith("http://")) {
            return@withContext Result.failure(
                IllegalArgumentException("آدرس سرور باید با https:// یا http:// شروع شود.")
            )
        }

        try {
            val reqBuilder = Request.Builder()
                .url(cleanUrl)
                .get()
                .header("Accept", "application/json")
            if (bearerToken.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer ${bearerToken.trim()}")
            }

            client.newCall(reqBuilder.build()).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("خطای سرور (${response.code}): ${response.message}")
                    )
                }
                if (body.isBlank()) {
                    return@withContext Result.success(emptyList())
                }

                val array = when {
                    body.trimStart().startsWith("[") -> JSONArray(body)
                    body.trimStart().startsWith("{") -> {
                        val root = JSONObject(body)
                        root.optJSONArray("tenders")
                            ?: root.optJSONArray("items")
                            ?: root.optJSONArray("data")
                            ?: JSONArray()
                    }
                    else -> return@withContext Result.failure(
                        IllegalStateException("پاسخ سرور فرمت JSON معتبر ندارد.")
                    )
                }

                val items = buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val code = obj.optString("tenderCode", obj.optString("code", "T-${i + 1}"))
                        val title = obj.optString("title", "محدوده مزایده‌ای $code")
                        val province = obj.optString("province", "نامشخص")
                        val mineral = obj.optString("targetMineral", obj.optString("mineral", "مس و طلا"))
                        val lat = obj.optDouble("centerLat", obj.optDouble("lat", 32.0))
                        val lon = obj.optDouble("centerLon", obj.optDouble("lon", 54.0))
                        val hectares = obj.optDouble("areaHectares", obj.optDouble("area", 500.0))
                        val deadline = obj.optString("deadline", "")
                        val noticeUrl = obj.optString("noticeUrl", "")
                        val notes = obj.optString("notes", "")
                        add(
                            TenderFeedItem(
                                tenderCode = code,
                                title = title,
                                province = province,
                                targetMineral = mineral,
                                centerLat = lat,
                                centerLon = lon,
                                areaHectares = hectares,
                                deadline = deadline,
                                noticeUrl = noticeUrl,
                                notes = notes,
                            )
                        )
                    }
                }
                Result.success(items)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
