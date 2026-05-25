package com.example.data.api

import android.util.Log
import com.example.BuildConfig
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class GeminiRequest(
    val contents: List<GeminiContent>,
    val generationConfig: GeminiGenerationConfig? = null,
    val systemInstruction: GeminiContent? = null
)

@JsonClass(generateAdapter = true)
data class GeminiContent(
    val parts: List<GeminiPart>
)

@JsonClass(generateAdapter = true)
data class GeminiPart(
    val text: String
)

@JsonClass(generateAdapter = true)
data class GeminiGenerationConfig(
    val responseMimeType: String? = "application/json",
    val temperature: Float? = 0.7f
)

@JsonClass(generateAdapter = true)
data class GeminiResponse(
    val candidates: List<GeminiCandidate>? = null
)

@JsonClass(generateAdapter = true)
data class GeminiCandidate(
    val content: GeminiContent? = null
)

interface GeminiApiService {
    @POST("v1beta/models/gemini-3.5-flash:generateContent")
    suspend fun generateContent(
        @Query("key") apiKey: String,
        @Body request: GeminiRequest
    ): GeminiResponse
}

object GeminiClient {
    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(45, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .build()

    val service: GeminiApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://generativelanguage.googleapis.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GeminiApiService::class.java)
    }

    /**
     * Parse structured output representing a smart mix
     */
    @JsonClass(generateAdapter = true)
    data class SmartMixResponse(
        val title: String,
        val explanation: String,
        val songIds: List<String>
    )

    private val responseAdapter = moshi.adapter(SmartMixResponse::class.java)

    suspend fun generateSmartMix(
        userPrompt: String,
        availableSongsListJson: String
    ): SmartMixResponse? {
        val apiKey = try {
            BuildConfig.GEMINI_API_KEY
        } catch (e: Exception) {
            ""
        }

        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            Log.w("GeminiClient", "Gemini API key is not set, using mock generation fallback")
            return null
        }

        val prompt = """
            You are a professional music DJ and intelligent playlist generator for Navidrome.
            The user wants a playlist based on this vibe/mood prompt: "$userPrompt"
            
            Here is the list of available songs they have on their server as a JSON-formatted list of items with keys: "id", "title", "artist", "genre", "year":
            $availableSongsListJson
            
            Your job: Select up to 10 of the most matching songs from this list to form a smart themed playlist.
            If none of the songs directly match the genre, select songs that fit the feel or choose a diverse set of tracks.
            
            Return ONLY a raw JSON object matching the following structure without any markdown backticks, explanations, or whitespace wrappers:
            {
               "title": "A short engaging playlist title representing the vibe (max 4 words)",
               "explanation": "A 2-sentence explanation of why these songs were parsed and selected for the prompt.",
               "songIds": ["list", "of", "selected", "ids", "from", "the", "provided", "json"]
            }
            Do not include any field not in this JSON skeleton. Feel free to be creative but only pick ids that ACTUALLY exist in the provided JSON data!
        """.trimIndent()

        val request = GeminiRequest(
            contents = listOf(
                GeminiContent(parts = listOf(GeminiPart(text = prompt)))
            ),
            generationConfig = GeminiGenerationConfig(
                responseMimeType = "application/json",
                temperature = 0.7f
            )
        )

        return try {
            val response = service.generateContent(apiKey, request)
            val jsonText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
            if (jsonText != null) {
                responseAdapter.fromJson(jsonText)
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e("GeminiClient", "Failed to contact Gemini API", e)
            null
        }
    }
}
