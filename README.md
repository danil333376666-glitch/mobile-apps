# Mobile apps

Рабочее пространство для разработки мобильных приложений. Храните каждое приложение в отдельной папке внутри [`apps/`](apps/).

## Работа в GitHub Codespaces

1. На странице репозитория откройте **Code → Codespaces** и создайте рабочее пространство на ветке `main`. При первом запуске установятся Java 17 и Android SDK Command-Line Tools.
2. Для Android-проекта откройте терминал Codespaces, выполните `sdkmanager --licenses` и ознакомьтесь с условиями SDK.
3. Установите компоненты под `compileSdk` вашего проекта. Например, для API 36:

   ```sh
   sdkmanager "platform-tools" "platforms;android-36" "build-tools;36.0.0"
   ```

4. Перейдите в папку приложения с Gradle Wrapper и соберите отладочный APK:

   ```sh
   cd apps/my-android-app
   ./gradlew assembleDebug
   ```

   Для стандартного модуля `app` файл APK появится в `app/build/outputs/apk/debug/`.
