package zhiqiu.app.ui

sealed interface Route {
    data object Boot : Route
    data object Setup : Route
    data object Unlock : Route
    data object ResetPassword : Route
    data object Home : Route
    data object Settings : Route
    data class Detail(val id: String) : Route
    data class Edit(val id: String?) : Route
}

/** 导航层级：数值增大表示前进，减小表示回退。 */
internal val Route.rank: Int
    get() = when (this) {
        Route.Boot, Route.Setup, Route.Unlock -> 0
        Route.Home -> 1
        Route.Settings -> 2
        is Route.Detail -> 3
        is Route.Edit -> 4
        Route.ResetPassword -> 5
    }
