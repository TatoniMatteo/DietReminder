package it.matato.dietreminder.client

import it.matato.dietreminder.common.model.*
import retrofit2.http.*

interface SharedResourceApi {
    @GET("api/shared-resources") suspend fun list(): List<SharedResourceDto>
    @GET("api/shared-resources/{id}") suspend fun get(@Path("id") id: String): SharedResourceDto
    @GET("api/shared-resources/{id}/members") suspend fun members(@Path("id") id: String): List<SharedMemberDto>
    @GET("api/shared-resources/{id}/preferences") suspend fun preferences(@Path("id") id: String): SharedPreferencesDto
    @PUT("api/shared-resources/{id}/preferences") suspend fun preferences(@Path("id") id: String, @Body request: SharedPreferencesRequest): SharedPreferencesDto
    @PATCH("api/shared-resources/{id}/members/{member}") suspend fun member(@Path("id") id: String, @Path("member") member: String, @Body request: SharedMemberRequest)
    @DELETE("api/shared-resources/{id}/members/{member}") suspend fun revoke(@Path("id") id: String, @Path("member") member: String)
    @POST("api/shared-resources/{id}/leave") suspend fun leave(@Path("id") id: String)
    @POST("api/shared-resources/{id}/make-private") suspend fun makePrivate(@Path("id") id: String)
    @DELETE("api/shared-resources/{id}") suspend fun delete(@Path("id") id: String)
    @POST("api/shared-resources/{id}/operations") suspend fun operations(@Path("id") id: String, @Body request: SharedOperationsRequest): SharedOperationsAck
}
