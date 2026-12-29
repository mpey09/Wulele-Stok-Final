package com.example.data

import android.content.Context
import com.example.data.local.PosPreferences
import com.example.data.local.WuleleDatabase
import com.example.data.repository.PosRepository

class AppContainer(context: Context) {
    val database: WuleleDatabase = WuleleDatabase.getInstance(context)
    val repository: PosRepository = PosRepository(database)
    val preferences: PosPreferences = PosPreferences(context)

    companion object {
        @Volatile
        private var INSTANCE: AppContainer? = null

        fun getInstance(context: Context): AppContainer {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AppContainer(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
