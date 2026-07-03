package com.example.api

import com.example.model.FootballResponse
import com.example.model.StandingsResponse
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query

interface FootballApi {
    @GET("fixtures")
    suspend fun getLiveScores(
        @Header("x-rapidapi-key") apiKey: String,
        @Header("x-rapidapi-host") host: String = "v3.football.api-sports.io",
        @Query("live") live: String = "all"
    ): FootballResponse

    @GET("standings")
    suspend fun getStandings(
        @Header("x-rapidapi-key") apiKey: String,
        @Query("league") leagueId: Int,
        @Query("season") season: Int,
        @Header("x-rapidapi-host") host: String = "v3.football.api-sports.io"
    ): StandingsResponse
}

