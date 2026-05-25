package com.example.data.api

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Url
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.random.Random

interface SubsonicApiService {
    @GET
    suspend fun ping(
        @Url url: String,
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("v") version: String = "1.16.1",
        @Query("c") client: String = "NavidromePlayer",
        @Query("f") format: String = "json"
    ): SubsonicResponseWrapper

    @GET
    suspend fun getArtists(
        @Url url: String,
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("v") version: String = "1.16.1",
        @Query("c") client: String = "NavidromePlayer",
        @Query("f") format: String = "json"
    ): SubsonicResponseWrapper

    @GET
    suspend fun getAlbumList2(
        @Url url: String,
        @Query("type") type: String,
        @Query("size") size: Int = 60,
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("v") version: String = "1.16.1",
        @Query("c") client: String = "NavidromePlayer",
        @Query("f") format: String = "json"
    ): SubsonicResponseWrapper

    @GET
    suspend fun getAlbum(
        @Url url: String,
        @Query("id") albumId: String,
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("v") version: String = "1.16.1",
        @Query("c") client: String = "NavidromePlayer",
        @Query("f") format: String = "json"
    ): SubsonicResponseWrapper

    @GET
    suspend fun getRandomSongs(
        @Url url: String,
        @Query("size") size: Int = 40,
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("v") version: String = "1.16.1",
        @Query("c") client: String = "NavidromePlayer",
        @Query("f") format: String = "json"
    ): SubsonicResponseWrapper

    @GET
    suspend fun search3(
        @Url url: String,
        @Query("query") query: String,
        @Query("u") username: String,
        @Query("t") token: String,
        @Query("s") salt: String,
        @Query("v") version: String = "1.16.1",
        @Query("c") client: String = "NavidromePlayer",
        @Query("f") format: String = "json"
    ): SubsonicResponseWrapper
}

object SubsonicClient {
    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    val service: SubsonicApiService by lazy {
        Retrofit.Builder()
            // Retofit requires a non-empty, valid base URL initially even if we use @Url dynamic paths.
            .baseUrl("https://demo.navidrome.org/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(SubsonicApiService::class.java)
    }

    // Cryptographic helpers for Subsonic Protocol Authentication (MD5 based Token + Salt)
    fun generateSalt(): String {
        val charPool: List<Char> = ('a'..'z') + ('A'..'Z') + ('0'..'9')
        return (1..12)
            .map { Random.nextInt(0, charPool.size).let { charPool[it] } }
            .joinToString("")
    }

    fun md5(input: String): String {
        val md = MessageDigest.getInstance("MD5")
        return md.digest(input.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }

    fun generateToken(password: String, salt: String): String {
        return md5(password + salt)
    }
}
