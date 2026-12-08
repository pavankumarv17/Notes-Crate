package com.notevalut.app

data class ResourceItem(
    val id: String,
    val title: String,
    val description: String,
    val category: String,
    val fileName: String,
    val storagePath: String,
    val uploaderId: String,
    val status: String = "approved"
)

data class Session(val accessToken: String, val userId: String, val email: String)
