/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace.dagger

import co.aospa.systemui.smartspace.BcSmartspaceDataProvider
import co.aospa.systemui.smartspace.DateSmartspaceDataProvider
import co.aospa.systemui.smartspace.KeyguardSmartspaceStartable
import co.aospa.systemui.smartspace.WeatherSmartspaceDataProvider
import com.android.systemui.CoreStartable
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.flags.FeatureFlags
import com.android.systemui.plugins.BcSmartspaceConfigPlugin
import com.android.systemui.plugins.BcSmartspaceDataPlugin
import com.android.systemui.smartspace.config.BcSmartspaceConfigProvider
import com.android.systemui.smartspace.dagger.SmartspaceModule.Companion.DATE_SMARTSPACE_DATA_PLUGIN
import com.android.systemui.smartspace.dagger.SmartspaceModule.Companion.DREAM_SMARTSPACE_DATA_PLUGIN
import com.android.systemui.smartspace.dagger.SmartspaceModule.Companion.DREAM_WEATHER_SMARTSPACE_DATA_PLUGIN
import com.android.systemui.smartspace.dagger.SmartspaceModule.Companion.GLANCEABLE_HUB_SMARTSPACE_DATA_PLUGIN
import com.android.systemui.smartspace.dagger.SmartspaceModule.Companion.WEATHER_SMARTSPACE_DATA_PLUGIN
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.multibindings.ClassKey
import dagger.multibindings.IntoMap
import javax.inject.Named

@Module
abstract class ParanoidSmartspaceModule {

    @Binds
    @IntoMap
    @ClassKey(KeyguardSmartspaceStartable::class)
    abstract fun bindKeyguardSmartspaceStartable(impl: KeyguardSmartspaceStartable): CoreStartable

    companion object {
        @Provides
        @SysUISingleton
        fun provideBcSmartspaceDataPlugin(): BcSmartspaceDataPlugin = BcSmartspaceDataProvider()

        @Provides
        @SysUISingleton
        @Named(DATE_SMARTSPACE_DATA_PLUGIN)
        fun provideDateSmartspaceDataPlugin(): BcSmartspaceDataPlugin = DateSmartspaceDataProvider()

        @Provides
        @SysUISingleton
        @Named(WEATHER_SMARTSPACE_DATA_PLUGIN)
        fun provideWeatherSmartspaceDataPlugin(): BcSmartspaceDataPlugin =
            WeatherSmartspaceDataProvider()

        @Provides
        @SysUISingleton
        @Named(DREAM_SMARTSPACE_DATA_PLUGIN)
        fun provideDreamSmartspaceDataPlugin(): BcSmartspaceDataPlugin = BcSmartspaceDataProvider()

        @Provides
        @SysUISingleton
        @Named(DREAM_WEATHER_SMARTSPACE_DATA_PLUGIN)
        fun provideDreamWeatherSmartspaceDataPlugin(): BcSmartspaceDataPlugin =
            WeatherSmartspaceDataProvider()

        @Provides
        @SysUISingleton
        @Named(GLANCEABLE_HUB_SMARTSPACE_DATA_PLUGIN)
        fun provideGlanceableHubSmartspaceDataPlugin(): BcSmartspaceDataPlugin =
            BcSmartspaceDataProvider()

        @Provides
        @SysUISingleton
        fun provideBcSmartspaceConfigPlugin(featureFlags: FeatureFlags): BcSmartspaceConfigPlugin =
            BcSmartspaceConfigProvider(featureFlags)
    }
}
