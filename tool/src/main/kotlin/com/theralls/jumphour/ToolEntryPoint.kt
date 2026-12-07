package com.theralls.jumphour

import com.thelightphone.sdk.EntryPoint
import com.thelightphone.sdk.LightEntryPoint
import com.thelightphone.sdk.shared.LightServerData
import kotlinx.coroutines.flow.StateFlow

@EntryPoint
object ToolEntryPoint : LightEntryPoint {
    override val enablePushNotifications: Boolean = false
    override val enableRecentsScreenshots: Boolean = false

    override suspend fun onToolCreate(serverData: StateFlow<LightServerData?>) = Unit
}
