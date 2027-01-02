package com.hfutplus.companion

import android.content.Context
import android.util.Log
import com.hfutplus.companion.core.model.AssistantGateway
import com.hfutplus.companion.core.model.CampusCardGateway
import com.hfutplus.companion.core.model.DshBridgeGateway
import com.hfutplus.companion.core.model.LedgerGateway
import com.hfutplus.companion.data.assistant.AssistantContextBuilder
import com.hfutplus.companion.data.assistant.AssistantKeyStore
import com.hfutplus.companion.data.assistant.OpenAiCompatibleAssistantGateway
import com.hfutplus.companion.data.campuscard.CampusCardRepository
import com.hfutplus.companion.data.countdown.CountdownStore
import com.hfutplus.companion.data.local.AppDatabase
import com.hfutplus.companion.data.local.DatabaseSeeder
import com.hfutplus.companion.data.portal.PortalRepository
import com.hfutplus.companion.data.repository.CourseRepository
import com.hfutplus.companion.data.repository.TodoRepository
import com.hfutplus.companion.data.repository.UnconfiguredDshBridgeGateway
import com.hfutplus.companion.data.repository.UnconfiguredLedgerGateway
import com.hfutplus.companion.data.settings.OnboardingStore
import com.hfutplus.companion.data.settings.SettingsRepository
import com.hfutplus.companion.data.study.ChaoxingCookieJar
import com.hfutplus.companion.data.study.StudyRepository
import com.hfutplus.companion.data.study.StudySessionStore
import com.hfutplus.companion.data.study.YuketangManualLogStore
import com.hfutplus.companion.data.update.UpdateRepository
import com.hfutplus.companion.data.weather.WeatherRepository
import com.hfutplus.companion.data.yun.YunAccountStore
import com.hfutplus.companion.data.yun.YunCredentialStore
import com.hfutplus.companion.data.yun.YunLogStore
import com.hfutplus.companion.data.yun.YunRepository
import com.hfutplus.companion.data.yun.YunRouteStore
import com.hfutplus.companion.data.yun.YunSettingsRepository
import com.hfutplus.companion.feature.agenda.AgendaSectionRequestStore
import com.hfutplus.companion.feature.settings.SettingsFocusRequestStore
import com.hfutplus.companion.feature.study.StudyTabRequestStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 手写依赖容器。项目规模还不需要 Hilt；这样也能让学习者清楚看到依赖关系。
 * 将来拆模块时，把这里的构造按 feature 拆成多个 container 即可。
 */
class AppContainer(context: Context) {
    val database: AppDatabase = AppDatabase.get(context)
    val onboardingStore = OnboardingStore(context.applicationContext)
    val settingsRepository = SettingsRepository(context)
    val courseRepository = CourseRepository(database)
    val portalRepository = PortalRepository(context.applicationContext)
    val todoRepository = TodoRepository(database.todoDao())
    val agendaSectionRequestStore = AgendaSectionRequestStore()
    val settingsFocusRequestStore = SettingsFocusRequestStore()
    val studySessionStore = StudySessionStore(context.applicationContext)
    val studyRepository = StudyRepository(studySessionStore)
    val studyCookieJar = ChaoxingCookieJar()
    val studyTabRequestStore = StudyTabRequestStore()
    val yuketangManualLogStore = YuketangManualLogStore(context.applicationContext)

    val campusCardRepository = CampusCardRepository(
        context.applicationContext,
        settingsRepository,
        database.billDao(),
    )
    val campusCardGateway: CampusCardGateway = campusCardRepository
    val weatherRepository = WeatherRepository(context.applicationContext, settingsRepository)
    val updateRepository = UpdateRepository(context.applicationContext)
    val countdownStore = CountdownStore(context.applicationContext)
    val ledgerGateway: LedgerGateway = UnconfiguredLedgerGateway()
    val assistantKeyStore = AssistantKeyStore(context.applicationContext)
    val assistantGateway: AssistantGateway = OpenAiCompatibleAssistantGateway(
        settingsRepository,
        assistantKeyStore,
    )
    val assistantContextBuilder = AssistantContextBuilder(
        courseRepository,
        todoRepository,
        settingsRepository,
        campusCardRepository,
        weatherRepository,
    )
    val dshBridgeGateway: DshBridgeGateway = UnconfiguredDshBridgeGateway()

    val yunSettingsRepository = YunSettingsRepository(context.applicationContext)
    val yunCredentialStore = YunCredentialStore(context.applicationContext)
    val yunAccountStore = YunAccountStore(context.applicationContext)
    val yunLogStore = YunLogStore(context.applicationContext)
    val yunRouteStore = YunRouteStore(context.applicationContext)
    val yunRepository = YunRepository(
        context.applicationContext,
        yunSettingsRepository,
        yunAccountStore,
        yunCredentialStore,
        yunRouteStore,
        yunLogStore,
    )

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        appScope.launch {
            val settings = settingsRepository.settings.first()
            if (!settings.seeded) {
                val result = runCatching {
                    val imported = DatabaseSeeder.seedIfEmpty(database, context.applicationContext)
                    if (imported != null) {
                        settingsRepository.setSemester(
                            name = imported.semesterName,
                            start = imported.semesterStart,
                            totalWeeks = imported.totalWeeks,
                        )
                    }
                }
                if (result.isFailure) {
                    Log.e(
                        "HFUTPlus",
                        "课表初始化失败，保留空数据等待下次重试",
                        result.exceptionOrNull(),
                    )
                    return@launch
                }
                settingsRepository.setSeeded()
            }
        }
    }

    fun resetLocalData() {
        appScope.launch {
            courseRepository.clearAll()
            todoRepository.clearAll()
        }
    }
}
