package com.lumi.chat.data

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface Api {

    @POST("api/auth/login")
    suspend fun login(@Body body: LoginReq): AuthRes

    @POST("api/auth/register")
    suspend fun register(@Body body: RegisterReq): AuthRes

    @GET("api/me")
    suspend fun me(): MeRes

    @PATCH("api/me")
    suspend fun updateMe(@Body body: UpdateReq): MeRes

    @GET("api/friends")
    suspend fun friends(): FriendsRes

    @POST("api/friends")
    suspend fun addFriend(@Body body: UserIdReq): AddFriendRes

    @GET("api/users/suggest")
    suspend fun suggest(): FriendsRes

    @GET("api/users/search")
    suspend fun search(@Query("q") q: String): FriendsRes

    @GET("api/chats")
    suspend fun chats(): ChatsRes

    @POST("api/chats/direct")
    suspend fun direct(@Body body: UserIdReq): ChatRes

    @POST("api/chats/group")
    suspend fun group(@Body body: GroupReq): ChatRes

    @GET("api/chats/{id}/messages")
    suspend fun messages(
        @Path("id") chatId: Int,
        @Query("limit") limit: Int = 50
    ): MessagesRes

    @POST("api/chats/{id}/messages")
    suspend fun send(@Path("id") chatId: Int, @Body body: SendReq): MsgRes

    @POST("api/chats/{id}/read")
    suspend fun read(@Path("id") chatId: Int): OkRes

    @POST("api/upload")
    suspend fun upload(@Body body: UploadReq): UploadRes
}
