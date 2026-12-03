package ru.samlib.client.di

import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module
import ru.samlib.client.ui.home.FollowedUpdateTrigger
import ru.samlib.client.ui.work.DefaultTtsServiceLauncher
import ru.samlib.client.ui.work.TtsServiceLauncher
import ru.samlib.client.work.FollowedUpdateWorker

val appModule =
    module {
        single<TtsServiceLauncher> { DefaultTtsServiceLauncher(androidContext()) }
        single<FollowedUpdateTrigger> {
            val ctx = androidContext()
            FollowedUpdateTrigger { FollowedUpdateWorker.checkNow(ctx) }
        }
    }
