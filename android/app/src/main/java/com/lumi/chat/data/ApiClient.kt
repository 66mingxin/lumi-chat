package com.lumi.chat.data

import android.content.Context
import com.google.gson.Gson
import com.lumi.chat.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

class ApiException(override val message: String) : Exception(message)

object ApiClient {
    const val BASE: String = BuildConfig.API_BASE

    @Volatile
    var token: String? = null

    private val gson = Gson()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val builder = chain.request().newBuilder()
                token?.let { builder.addHeader("Authorization", "Bearer $it") }
                val response = chain.proceed(builder.build())
                if (!response.isSuccessful) {
                    val raw = response.body?.string().orEmpty()
                    val msg = try {
                        gson.fromJson(raw, ApiError::class.java)?.error
                    } catch (e: Exception) {
                        null
                    }
                    throw ApiException(
                        when {
                            !msg.isNullOrBlank() -> msg
                            response.code == 401 -> "登录已失效，请重新登录"
                            else -> "请求失败(${response.code})"
                        }
                    )
                }
                response
            }
            .addInterceptor(
                HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }
            )
            .build()
    }

    val api: Api by lazy {
        Retrofit.Builder()
            .baseUrl(BASE)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(Api::class.java)
    }

    fun mediaUrl(path: String?): String? {
        if (path.isNullOrBlank()) return null
        return if (path.startsWith("http")) path else BASE.trimEnd('/') + path
    }

    fun wsUrl(token: String): String {
        val ws = BASE.replace("https://", "wss://").replace("http://", "ws://")
        return ws.trimEnd('/') + "/ws?token=" + java.net.URLEncoder.encode(token, "UTF-8")
    }

    private data class ApiError(val error: String? = null)
}

/** 本地保存登录态，避免引入 DataStore */
class Session(context: Context) {
    private val sp = context.getSharedPreferences("lumi_session", Context.MODE_PRIVATE)

    var token: String?
        get() = sp.getString("token", null)
        set(value) {
            sp.edit().apply {
                if (value == null) remove("token") else putString("token", value)
            }.apply()
        }

    var userId: Int
        get() = sp.getInt("uid", 0)
        set(value) {
            sp.edit().putInt("uid", value).apply()
        }
}
