package com.muzrc.vplayermy.ui.navigation

import android.net.Uri
import android.util.Base64
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.muzrc.vplayermy.core.locale.AppLanguage
import com.muzrc.vplayermy.core.prefs.AppPreferences
import com.muzrc.vplayermy.data.repository.VideoRepository
import com.muzrc.vplayermy.ui.screens.folders.FoldersScreen
import com.muzrc.vplayermy.ui.screens.folders.FoldersViewModel
import com.muzrc.vplayermy.ui.screens.player.PlayerPlaceholderScreen
import com.muzrc.vplayermy.ui.screens.settings.SettingsScreen
import com.muzrc.vplayermy.ui.screens.videos.VideoListScreen
import com.muzrc.vplayermy.ui.screens.videos.VideoListViewModel

private object RouteCodec {
    fun encode(value: String): String =
        Base64.encodeToString(
            value.toByteArray(Charsets.UTF_8),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )

    fun decode(value: String): String =
        try {
            String(
                Base64.decode(value, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING),
                Charsets.UTF_8
            )
        } catch (_: Exception) {
            value
        }
}

private object Routes {
    const val FOLDERS = "folders"
    const val VIDEOS = "videos/{folderId}/{folderName}"
    const val PLAYER = "player/{uri}/{title}"
    const val SETTINGS = "settings"

    fun videos(folderId: String, folderName: String): String =
        "videos/${RouteCodec.encode(folderId)}/${RouteCodec.encode(folderName)}"

    fun player(uri: String, title: String): String =
        "player/${RouteCodec.encode(uri)}/${RouteCodec.encode(title.ifBlank { "Video" })}"
}

@Composable
fun VPlayerNavGraph(
    preferences: AppPreferences,
    repository: VideoRepository,
    currentLanguage: AppLanguage,
    externalVideoUri: Uri?,
    onConsumeExternalUri: () -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit
) {
    val navController = rememberNavController()
    val context = LocalContext.current

    LaunchedEffect(externalVideoUri) {
        val uri = externalVideoUri
        if (uri != null) {
            val title = uri.lastPathSegment?.substringAfterLast('/') ?: "Video"
            navController.navigate(Routes.player(uri.toString(), title)) {
                launchSingleTop = true
            }
            onConsumeExternalUri()
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.FOLDERS
    ) {
        composable(Routes.FOLDERS) {
            val viewModel: FoldersViewModel = viewModel(
                factory = FoldersViewModel.Factory(context, repository, preferences)
            )
            FoldersScreen(
                viewModel = viewModel,
                onFolderClick = { folder ->
                    navController.navigate(Routes.videos(folder.id, folder.name))
                },
                onPlayVideo = { uri, title, _ ->
                    navController.navigate(Routes.player(uri, title))
                },
                onSettingsClick = {
                    navController.navigate(Routes.SETTINGS)
                }
            )
        }

        composable(
            route = Routes.VIDEOS,
            arguments = listOf(
                navArgument("folderId") { type = NavType.StringType },
                navArgument("folderName") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val folderId = RouteCodec.decode(backStackEntry.arguments?.getString("folderId").orEmpty())
            val folderName = RouteCodec.decode(backStackEntry.arguments?.getString("folderName").orEmpty())
            val viewModel: VideoListViewModel = viewModel(
                key = "videos_$folderId",
                factory = VideoListViewModel.Factory(folderId, repository, preferences)
            )
            VideoListScreen(
                folderName = folderName,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onPlayVideo = { video ->
                    navController.navigate(Routes.player(video.uri, video.title))
                }
            )
        }

        composable(
            route = Routes.PLAYER,
            arguments = listOf(
                navArgument("uri") { type = NavType.StringType },
                navArgument("title") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val uri = RouteCodec.decode(backStackEntry.arguments?.getString("uri").orEmpty())
            val title = RouteCodec.decode(backStackEntry.arguments?.getString("title").orEmpty())
            PlayerPlaceholderScreen(
                uriString = uri,
                fallbackTitle = title,
                repository = repository,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                preferences = preferences,
                repository = repository,
                currentLanguage = currentLanguage,
                onLanguageSelected = onLanguageSelected,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
