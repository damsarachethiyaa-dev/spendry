package dev.chethiya.spendry

import android.app.Application
import dev.chethiya.spendry.data.Store

class App : Application() {
    val store by lazy { Store.open(this) }
}
