package com.smp.droidready.data.remote

import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Query
import retrofit2.http.Streaming

interface ContentApi {
    @Headers("Cache-Control: no-cache")
    @GET("version.json")
    suspend fun version(): VersionDto

    /**
     * Downloaded as bytes so the checksum can be verified before parsing. The version is
     * in the URL so that a cache can't answer with an older file.
     */
    @Streaming
    @GET("questions.json")
    suspend fun content(@Query("v") version: Int): ResponseBody
}
