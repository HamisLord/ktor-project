package com.example

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class TaskRepository {
    private val tasks = ConcurrentHashMap<Int, Task>()
    private val nextId = AtomicInteger(1)

    fun all(): List<Task> = tasks.values.sortedBy { it.id }

    fun get(id: Int): Task? = tasks[id]

    fun add(title: String, done: Boolean): Task {
        val task = Task(nextId.getAndIncrement(), title, done)
        tasks[task.id] = task
        return task
    }

    fun delete(id: Int): Boolean = tasks.remove(id) != null
}
