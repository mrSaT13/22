package com.example.data.api

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class SubsonicResponseWrapper(
    @Json(name = "subsonic-response") val response: SubsonicResponse
)

@JsonClass(generateAdapter = true)
data class SubsonicResponse(
    val status: String,
    val version: String,
    val error: SubsonicError? = null,
    val ping: Any? = null,
    val artists: ArtistsList? = null,
    val albumList2: AlbumList2? = null,
    val album: AlbumDetail? = null,
    val randomSongs: RandomSongsList? = null,
    val searchResult3: SearchResult3? = null
)

@JsonClass(generateAdapter = true)
data class SubsonicError(
    val code: Int,
    val message: String
)

@JsonClass(generateAdapter = true)
data class ArtistsList(
    val index: List<ArtistIndex>? = null
)

@JsonClass(generateAdapter = true)
data class ArtistIndex(
    val name: String,
    val artist: List<SubsonicArtist>? = null
)

@JsonClass(generateAdapter = true)
data class SubsonicArtist(
    val id: String,
    val name: String,
    val albumCount: Int? = 0,
    val artistImageUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class AlbumList2(
    val album: List<SubsonicAlbum>? = null
)

@JsonClass(generateAdapter = true)
data class SubsonicAlbum(
    val id: String,
    val name: String, // Note: In Subsonic it is 'name' or 'title' depending on version; 'name' is safer for albums
    val title: String? = null, // fallback
    val artist: String? = null,
    val artistId: String? = null,
    val coverArt: String? = null,
    val songCount: Int? = 0,
    val year: Int? = null,
    val genre: String? = null
) {
    val displayTitle: String get() = title ?: name
}

@JsonClass(generateAdapter = true)
data class AlbumDetail(
    val id: String,
    val name: String,
    val artist: String? = null,
    val coverArt: String? = null,
    val songCount: Int? = 0,
    val song: List<SubsonicSong>? = null
)

@JsonClass(generateAdapter = true)
data class RandomSongsList(
    val song: List<SubsonicSong>? = null
)

@JsonClass(generateAdapter = true)
data class SearchResult3(
    val artist: List<SubsonicArtist>? = null,
    val album: List<SubsonicAlbum>? = null,
    val song: List<SubsonicSong>? = null
)

@JsonClass(generateAdapter = true)
data class SubsonicSong(
    val id: String,
    val title: String,
    val album: String? = null,
    val artist: String? = null,
    val albumId: String? = null,
    val artistId: String? = null,
    val coverArt: String? = null,
    val duration: Int? = 0, // In seconds
    val bitRate: Int? = null,
    val contentType: String? = null,
    val suffix: String? = null,
    val size: Long? = null,
    val track: Int? = null,
    val year: Int? = null,
    val genre: String? = null
)
