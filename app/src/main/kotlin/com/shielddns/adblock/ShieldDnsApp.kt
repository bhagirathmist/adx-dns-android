package com.shielddns.adblock

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.UserManager
import com.shielddns.adblock.core.BlocklistManager
import com.shielddns.adblock.core.DnsFilterEngine
import com.shielddns.adblock.data.AppPreferences
import com.shielddns.adblock.data.ShieldStateHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ShieldDnsApp : Application() {
    @Volatile
    private var initialized = false

    lateinit var prefs: AppPreferences
        private set

    lateinit var filterEngine: DnsFilterEngine
        private set

    lateinit var stateHolder: ShieldStateHolder
        private set

    lateinit var blocklistManager: BlocklistManager
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        if (isUserUnlocked(this)) {
            ensureInitialized()
        }
    }

    @Synchronized
    fun ensureInitialized(): Boolean {
        if (initialized) return true
        if (!isUserUnlocked(this)) return false
        prefs = AppPreferences(this)
        filterEngine = DnsFilterEngine()
        stateHolder = ShieldStateHolder(prefs, filterEngine)
        blocklistManager = BlocklistManager(this, prefs, filterEngine)
        initialized = true

        appScope.launch {
            val count = blocklistManager.reloadActiveRules()
            stateHolder.setActiveRuleCount(count)
            stateHolder.refreshFilterListsFromPrefs()
            // Quietly refresh community blocklists once every 24h when enabled
            if (blocklistManager.maybeAutoUpdateLists()) {
                stateHolder.setActiveRuleCount(filterEngine.totalBlockedDomains)
                stateHolder.refreshFilterListsFromPrefs()
            }
        }
        return true
    }

    companion object {
        fun from(context: Context): ShieldDnsApp =
            context.applicationContext as ShieldDnsApp

        fun isUserUnlocked(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                val um = context.getSystemService(Context.USER_SERVICE) as? UserManager
                um?.isUserUnlocked ?: true
            } else {
                true
            }
        }
    }
}
