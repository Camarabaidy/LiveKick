package com.example.repository

import com.example.api.FootballApi
import com.example.db.FavoriteMatchDao
import com.example.db.FavoriteMatchEntity
import com.example.model.*
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

class FootballRepository(private val favoriteMatchDao: FavoriteMatchDao) {

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.HEADERS
    }

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(loggingInterceptor)
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl("https://v3.football.api-sports.io/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    private val api = retrofit.create(FootballApi::class.java)

    val favoriteMatchIds: Flow<List<Int>> = favoriteMatchDao.getFavoriteMatchIdsFlow()

    suspend fun getLiveScores(apiKey: String): List<MatchFixture> {
        if (apiKey.isBlank() || apiKey == "YOUR_FOOTBALL_API_KEY" || apiKey == "MY_FOOTBALL_API_KEY" || apiKey.length < 5) {
            throw IllegalArgumentException("API Key is missing or invalid")
        }
        val response = api.getLiveScores(apiKey)
        return response.response
    }

    suspend fun getStandings(apiKey: String, leagueId: Int, season: Int): List<StandingsLeagueContainer> {
        if (apiKey.isBlank() || apiKey == "YOUR_FOOTBALL_API_KEY" || apiKey == "MY_FOOTBALL_API_KEY" || apiKey.length < 5) {
            throw IllegalArgumentException("API Key is missing or invalid")
        }
        val response = api.getStandings(apiKey, leagueId, season)
        return response.response
    }


    suspend fun toggleFavorite(matchId: Int) {
        if (favoriteMatchDao.isFavoriteMatch(matchId)) {
            favoriteMatchDao.removeFavoriteMatch(matchId)
        } else {
            favoriteMatchDao.addFavoriteMatch(FavoriteMatchEntity(matchId))
        }
    }
}
