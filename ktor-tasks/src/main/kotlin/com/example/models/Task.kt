package com.example.models

import kotlinx.serialization.Serializable

@Serializable
data class Task(val id: Int, val title: String, val done: Boolean, val ownerId: Int)

/** Тело POST /tasks и PUT /tasks/{id}. */
@Serializable
data class NewTask(val title: String, val done: Boolean = false)
