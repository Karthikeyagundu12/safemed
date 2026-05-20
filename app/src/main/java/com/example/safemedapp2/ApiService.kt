package com.example.safemedapp2
import retrofit2.Call
import retrofit2.http.POST

interface ApiService {
    @POST("verify_and_store")
    fun checkMedicine(): Call<ApiResponse>
}