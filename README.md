# CourseCamera

Курсовой проект по дисциплине «Разработка мобильных приложений».
Приложение для Android, которое снимает фото и видео, показывает их в галерее и позволяет удалять.

Kotlin, Jetpack Compose, CameraX 1.6.2, MediaStore, Media3 ExoPlayer, Coil.

| Запись видео | Галерея | Просмотр |
|---|---|---|
| ![Запись видео](docs/video.png) | ![Галерея](docs/gallery.png) | ![Просмотр](docs/viewer.png) |

Скриншоты сделаны на эмуляторе, поэтому вместо камеры на них виртуальная комната.

## Что умеет

- фото основной и фронтальной камерой, фокус по касанию, масштаб щипком;
- видео со звуком или без звука, если доступ к микрофону не выдан;
- переключение камеры прямо во время записи, всё пишется в один файл;
- галерея с фото и видео приложения, просмотр, плеер, удаление с подтверждением;
- файлы хранятся в общей медиатеке: `Pictures/CourseCamera` и `Movies/CourseCamera`.

## Установка

Готовый APK лежит в [Releases](../../releases). Нужен Android 10 или новее.

## Сборка

Нужны JDK 17 и Android SDK 36. Проект открывается в Android Studio, либо из консоли:

```
gradlew.bat assembleDebug     (Windows)
./gradlew assembleDebug       (Linux / macOS)
```

APK появится в `app/build/outputs/apk/debug`.

## Структура

Код лежит в `app/src/main/java/com/example/coursecamera`.

- `MainActivity.kt`, `Routes.kt`: навигация между экранами
- `PhotoScreen.kt`, `VideoScreen.kt`, `GalleryScreen.kt`, `ViewerScreen.kt`: экраны
- `CameraViewModel.kt`, `GalleryViewModel.kt`: состояние экранов
- `Permissions.kt`: запрос разрешений
- `camera/`: видоискатель, съёмка фото, запись видео
- `storage/MediaRepository.kt`: работа с MediaStore

События пишутся в Logcat с тегами `CAMERA`, `CAMERA_MEDIA`, `CAMERA_PERMISSION`, `CAMERA_ROUTE`, `CAMERA_LIFECYCLE`.
