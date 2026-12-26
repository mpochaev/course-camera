package com.example.coursecamera

import android.graphics.Color
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.video.VideoFrameDecoder
import com.example.coursecamera.storage.MediaRepository

class MainActivity : ComponentActivity() {
    private fun log(method: String) = Log.d(LIFECYCLE_TAG, "MainActivity: $method")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        log("onCreate")

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        // нужно для превью видео в галерее
        SingletonImageLoader.setSafe { context ->
            ImageLoader.Builder(context)
                .components { add(VideoFrameDecoder.Factory()) }
                .build()
        }

        val repository = MediaRepository(this)

        setContent {
            CourseCameraTheme {
                val nav = rememberNavController()

                DisposableEffect(nav) {
                    val listener = NavController.OnDestinationChangedListener { _, destination, args ->
                        var url = destination.route.orEmpty()
                        args?.keySet()?.forEach { key ->
                            @Suppress("DEPRECATION")
                            url = url.replace("{$key}", args.get(key)?.toString().orEmpty())
                        }
                        Log.d(ROUTE_TAG, "адрес: $url")
                    }
                    nav.addOnDestinationChangedListener(listener)
                    onDispose { nav.removeOnDestinationChangedListener(listener) }
                }

                NavHost(
                    navController = nav,
                    startDestination = Routes.Photo(),
                    enterTransition = { EnterTransition.None },
                    exitTransition = { ExitTransition.None }
                ) {
                    composable<Routes.Photo> {
                        PhotoScreen(
                            repository = repository,
                            onVideo = { lens -> nav.navigate(Routes.Video(lens)) { launchSingleTop = true } },
                            onGallery = { nav.navigate(Routes.Gallery) { launchSingleTop = true } }
                        )
                    }

                    composable<Routes.Video> {
                        VideoScreen(
                            repository = repository,
                            onPhoto = { lens ->
                                nav.navigate(Routes.Photo(lens)) { popUpTo<Routes.Photo> { inclusive = true } }
                            },
                            onGallery = { nav.navigate(Routes.Gallery) { launchSingleTop = true } }
                        )
                    }

                    composable<Routes.Gallery> {
                        val model: GalleryViewModel = viewModel { GalleryViewModel(repository) }
                        GalleryScreen(
                            model = model,
                            onOpen = { file -> nav.navigate(Routes.Viewer(file.uri.toString())) },
                            onPhoto = { nav.popBackStack<Routes.Photo>(inclusive = false) },
                            onVideo = { nav.navigate(Routes.Video()) { popUpTo<Routes.Photo>() } },
                            onBack = { nav.popBackStack() }
                        )
                    }

                    composable<Routes.Viewer> { entry ->
                        val route: Routes.Viewer = entry.toRoute()
                        val galleryEntry = remember(entry) { nav.getBackStackEntry<Routes.Gallery>() }
                        val model: GalleryViewModel = viewModel(galleryEntry) { GalleryViewModel(repository) }
                        ViewerScreen(model = model, uri = route.uri, onBack = { nav.popBackStack() })
                    }
                }
            }
        }
    }

    override fun onStart() { super.onStart(); log("onStart") }
    override fun onResume() { super.onResume(); log("onResume") }
    override fun onPause() { log("onPause"); super.onPause() }
    override fun onStop() { log("onStop"); super.onStop() }
    override fun onRestart() { super.onRestart(); log("onRestart") }
    override fun onDestroy() { log("onDestroy"); super.onDestroy() }

    companion object {
        const val ROUTE_TAG = "CAMERA_ROUTE"
    }
}
