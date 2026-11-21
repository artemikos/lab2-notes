# Лабораторная работа #2. Разрешения, компоненты и IPC

## Фиксированные идентификаторы

Их нельзя менять: по ним работают `scripts/check.sh` и клиент преподавателя.

| Что | Значение |
|---|---|
| applicationId «Заметок» | `edu.androidsec.notes` |
| applicationId клиента | `edu.androidsec.notes.client` |
| Deep link | `notes://note/<id>` |
| Authority FileProvider | `edu.androidsec.notes.files` |
| Authority провайдера заголовков | `edu.androidsec.notes.provider`, путь `/notes` |
| Signature-разрешение | `edu.androidsec.notes.permission.READ_NOTES` |
| Класс ресивера | `edu.androidsec.notes.reminder.ReminderActionReceiver` |
| Действие ресивера | `edu.androidsec.notes.action.DONE` |
| Id канала уведомлений | `reminders` |

## Что где доделывать

Каждый пункт задания помечен в коде комментарием `TODO(ipc-N)`. В комментарии написано, что
сделать, к какому блоку лекции это относится и каким шагом чек-листа проверяется.

| TODO | Файлы | Состояние в заготовке |
|---|---|---|
| ipc-1 | `notes/src/main/AndroidManifest.xml` | закомментированный блок разрешений: нужные и ненужные; `exported` только у лаунчера |
| ipc-2 | `reminder/ReminderPermission.kt`, `photo/PhotoPicker.kt` | функции с сигнатурами и заглушками, кнопки показывают Toast «TODO(ipc-2)» |
| ipc-3 | манифест, `deeplink/NoteDeepLink.kt`, `ui/note/NoteViewModel.kt` | нет intent-filter, `parse()` ничего не разбирает, несуществующий id не обрабатывается |
| ipc-4 | `reminder/ReminderScheduler.kt`, `reminder/ReminderActionReceiver.kt` | уведомление без `PendingIntent`, пустой `onReceive`, ресивера нет в манифесте |
| ipc-5 | `share/ShareNote.kt`, `res/xml/file_paths.xml` | функция пишет файл в `cacheDir/exports/` и возвращает его; `file_paths.xml` нет; провайдера нет в манифесте |
| ipc-6 | `provider/TitlesProvider.kt`, манифест | `query()` возвращает `null`; провайдера и `<permission>` нет в манифесте |

Что уже работает и трогать не нужно: список и экран заметки, Room (три стартовые заметки с
id 1, 2, 3), канал уведомлений, копирование выбранного фото во внутреннее хранилище
(`photo/PhotoStore.kt`), запись заметки в текстовый файл (`share/NoteExporter.kt`),
модуль `:client` целиком.

### Как устроен код

Один Gradle-проект, два application-модуля, только AndroidX и Kotlin. Каждый экран — это пара
файлов в `ui/<экран>/`:

- `…ViewModel.kt` держит состояние экрана в `StateFlow` и вызывает репозиторий
  (`data/NotesRepository.kt`, под ним Room). Одноразовые события — «показать сообщение»,
  «закрыть экран» — уходят через `Channel`.
- `…Screen.kt` (Compose) рисует состояние и вызывает методы ViewModel. Системные диалоги
  (запрос разрешения, выбор фото, «Поделиться») запускаются отсюда, потому что им нужна Activity.

Зависимости собираются вручную в `di/AppContainer.kt`.

## Окружение

- Android Studio актуальной версии. Gradle-демону нужна Java 25
  (`gradle/gradle-daemon-jvm.properties`); если её нет, Gradle скачает её сам при первой
  сборке — для этого один раз нужен интернет.
- **Эмулятор**: образ **Google Play**, API 34 или новее (заготовка проверена на API 36,
  Pixel 6). Обычный образ без Play тоже подойдёт, но в нём `adb root` доступен, и часть
  проверок теряет смысл.
- В SDK Manager включите **Android SDK Command-line Tools**: оттуда берётся `apkanalyzer`
  для `scripts/check.sh`.
- Сборка: `./gradlew :notes:assembleDebug :client:assembleDebug` (Windows: `gradlew.bat`).
  AGP 9.4, Kotlin 2.4, compileSdk 37, minSdk 26.
- Фото для проверки Photo Picker на эмуляторе: закинуть любую картинку и попросить систему
  её увидеть:

  ```bash
  adb push photo.jpg /sdcard/Pictures/photo.jpg
  adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Pictures/photo.jpg
  ```

## Скрипт проверки

`scripts/check.sh` запускает adb-часть чек-листа. Нужны запущенный эмулятор с установленными
«Заметками», переменная `ANDROID_HOME` (или SDK в стандартном месте) и **bash** (на Windows —
Git Bash; на macOS запускайте именно `bash scripts/check.sh`, не `zsh`).

```bash
bash scripts/check.sh all
```

Отдельно: `manifest` (шаг 1), `closed` (шаг 2), `deeplink` (шаг 4), `provider` (шаг 7).
Каждая проверка печатает `PASS`/`FAIL` и сырой вывод adb под ним; код возврата 0 — все
PASS. На заготовке скрипт обязан падать по всем шагам безопасности: заглушки настоящие.

Что делает скрипт:

- `manifest` — скачивает установленный APK, печатает merged manifest через `apkanalyzer`,
  проверяет `exported` у каждого компонента, список экспортированных (допустимы
  `MainActivity`, `TitlesProvider` и компоненты, закрытые разрешением уровня `signature`, —
  они отмечаются `NOTE`), объявление ресивера, `FileProvider`, провайдера с
  signature-разрешением и список `uses-permission` (допустимо только `POST_NOTIFICATIONS`).
- `closed` — два `am broadcast` с действием «Готово»: явный на ресивер и в пакет приложения.
  Ресивер не должен среагировать: в logcat не должно появиться ни одной строки с тегом
  `ReminderActionReceiver`. Затем `content read` на URI FileProvider (должен быть
  `Permission Denial`).
- `deeplink` — `am start -d notes://note/{1,999999,abc,}`; после каждого смотрит logcat на
  `FATAL EXCEPTION`. Если ваш intent-filter строже и ссылки с `abc` или пустым id вообще не
  открываются (`unable to resolve Intent`), это тоже PASS; для `1` и `999999` — FAIL.
- `provider` — `content query`, `content insert`, `content delete`; все должны быть отклонены.

Подсказка к шагу 1: merged manifest — это не ваш `AndroidManifest.xml`, а его слияние с
манифестами библиотек. Посмотрите его в Android Studio (вкладка *Merged Manifest*) или
выводом `check.sh manifest`: библиотеки добавляют свои компоненты, и среди них может быть
экспортированный. Для каждого такого компонента разберитесь, кто может его вызвать. Если он
закрыт разрешением уровня `signature`, это не дыра, и скрипт его пропустит с пометкой `NOTE`.
Если компонент приложению не нужен, его можно убрать из итогового манифеста через
`tools:node="remove"`; на защите будьте готовы объяснить, зачем.

## Клиент с другим ключом

По умолчанию оба модуля подписываются debug-ключом Android Studio
(`~/.android/debug.keystore`), поэтому у вас клиент видит заголовки. Преподаватель соберёт
тот же модуль своим ключом и должен увидеть `SecurityException`. Проверьте это сами:

```bash
keytool -genkeypair -keystore other.jks -storepass other123 -keypass other123 -alias other -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Other, O=Test, C=RU"
./gradlew :client:assembleDebug -Psigning.storeFile=/абсолютный/путь/other.jks -Psigning.storePassword=other123 -Psigning.keyAlias=other -Psigning.keyPassword=other123
adb uninstall edu.androidsec.notes.client
adb install client/build/outputs/apk/debug/client-debug.apk
```

Вместо `-P` можно положить те же четыре параметра в `client/signing.properties`
(файл в `.gitignore`). Удалять установленный клиент перед установкой обязательно: подпись
изменилась, а обновление поверх старой подписи система не разрешает. Чтобы вернуть
debug-подпись — собрать без параметров и снова `uninstall` + `install`.

## Флоу работы

- Создайте свой репозиторий из ветки `starter` (fork или `git clone` + `git push` в свой
  remote) и работайте в нём. **История ветки `starter` должна сохраниться**: не пересоздавайте
  репозиторий и не схлопывайте коммиты заготовки — по истории видно, что именно сделали вы.
- Ссылку на репозиторий загрузите в Moodle до дедлайна. В README своего репозитория добавьте
  раздел с командами adb и их выводом для пунктов 3–6.
- Не коммитьте `local.properties`, ключи (`*.jks`) и `client/signing.properties`.


# Проверка командами ADB

## IPC 3 Deeplink

$ adb shell am start -a android.intent.action.VIEW -d "notes://note/1"
Starting: Intent { act=android.intent.action.VIEW dat=notes://note/... }
Warning: Activity not started, intent has been delivered to currently running top-most instance.

$ adb shell am start -a android.intent.action.VIEW -d "notes://note/999999"
Starting: Intent { act=android.intent.action.VIEW dat=notes://note/... }
Warning: Activity not started, intent has been delivered to currently running top-most instance.

$ adb shell am start -a android.intent.action.VIEW -d "notes://note/abc"
Starting: Intent { act=android.intent.action.VIEW dat=notes://note/... }
Warning: Activity not started, intent has been delivered to currently running top-most instance.

$ adb shell am start -a android.intent.action.VIEW -d "notes://note/"
Starting: Intent { act=android.intent.action.VIEW dat=notes://note/... }
Warning: Activity not started, intent has been delivered to currently running top-most instance.

$ adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime"

При 1 - открывается заметка; 999999 - Заметка не найдена. При некорректных ссылках abc и пустой id  «Некорректная ссылка на заметку».


## IPC 4 ReminderActionReceiver

$ adb logcat -c
adb shell am broadcast -n edu.androidsec.notes/.reminder.ReminderActionReceiver -a edu.androidsec.notes.action.DONE --el edu.androidsec.notes.extra.NOTE_ID 1
adb shell am broadcast -a edu.androidsec.notes.action.DONE -p edu.androidsec.notes --el edu.androidsec.notes.extra.NOTE_ID 1
adb logcat -d | grep -E "DONE received|[VDIWEF] ReminderActionReceiver *:"
Broadcasting: Intent { act=edu.androidsec.notes.action.DONE flg=0x400000 cmp=edu.androidsec.notes/.reminder.ReminderActionReceiver (has extras) }
Broadcast completed: result=0
Broadcasting: Intent { act=edu.androidsec.notes.action.DONE flg=0x400000 pkg=edu.androidsec.notes (has extras) }
Broadcast completed: result=0


$ adb logcat -d | grep "DONE received"
11-21 09:18:12.384  4828  4828 I ReminderActionReceiver: DONE received for note 1

## IPC 5 FileProvider

$ adb shell content read --uri content://edu.androidsec.notes.files/exports/1.txt
Error while accessing provider:edu.androidsec.notes.files
java.lang.SecurityException: Permission Denial: opening provider androidx.core.content.FileProvider from (null) (pid=9134, uid=2000) that is not exported from UID 10036

## IPC 6 TitlesProvider
$ adb shell content query  --uri content://edu.androidsec.notes.provider/notes
Error while accessing provider:edu.androidsec.notes.provider
java.lang.SecurityException: Permission Denial: opening provider edu.androidsec.notes.provider.TitlesProvider from (null) (pid=9383, uid=2000) requires edu.androidsec.notes.permission.READ_NOTES or edu.androidsec.notes.permission.READ_NOTES
 

$ adb shell content insert --uri content://edu.androidsec.notes.provider/notes --bind title:s:hacked
Error while accessing provider:edu.androidsec.notes.provider
java.lang.SecurityException: Permission Denial: opening provider edu.androidsec.notes.provider.TitlesProvider from (null) (pid=9397, uid=2000) requires edu.androidsec.notes.permission.READ_NOTES or edu.androidsec.notes.permission.READ_NOTES
 

$ adb shell content delete --uri content://edu.androidsec.notes.provider/notes
Error while accessing provider:edu.androidsec.notes.provider
java.lang.SecurityException: Permission Denial: opening provider edu.androidsec.notes.provider.TitlesProvider from (null) (pid=9408, uid=2000) requires edu.androidsec.notes.permission.READ_NOTES or edu.androidsec.notes.permission.READ_NOTES
 

$ adb shell am start -n edu.androidsec.notes.client/.MainActivity
Starting: Intent { cmp=edu.androidsec.notes.client/.MainActivity }

$ adb logcat -d -s TitlesProvider
--------- beginning of main
11-21 09:24:36.702  4828  6170 I TitlesProvider: Query from UID: 10025, package: edu.androidsec.notes.client

$ adb shell dumpsys package edu.androidsec.notes.client | grep READ_NOTES
      edu.androidsec.notes.permission.READ_NOTES
      edu.androidsec.notes.permission.READ_NOTES: granted=true

## Check.sh

$ bash scripts/check.sh all
SDK: C:\Users\ASUS\AppData\Local\Android\Sdk
Устройство: 147695555C102266, Android 16 (API 36)

=== manifest (шаг 1) ===
/data/app/~~58GbdR5Ve_U_BI4S-luK2g==/e.... 32.7 MB/s (12965756 bytes in 0.378s)
Компоненты (тип|имя|exported|permission):
    | activity|edu.androidsec.notes.MainActivity|true|-
    | receiver|edu.androidsec.notes.reminder.ReminderActionReceiver|false|-
    | provider|androidx.core.content.FileProvider|false|-
    | provider|edu.androidsec.notes.provider.TitlesProvider|true|-
    | provider|androidx.startup.InitializationProvider|false|-
    | service|androidx.room.MultiInstanceInvalidationService|false|-
    | receiver|androidx.profileinstaller.ProfileInstallReceiver|true|android.permission.DUMP
PASS  у каждого компонента явно задан android:exported
PASS  экспортированы только: edu.androidsec.notes.MainActivity edu.androidsec.notes.provider.TitlesProvider и компоненты под signature-разрешением
    | edu.androidsec.notes.MainActivity
    | edu.androidsec.notes.provider.TitlesProvider
    | androidx.profileinstaller.ProfileInstallReceiver
    | NOTE: androidx.profileinstaller.ProfileInstallReceiver экспортирован, но закрыт android.permission.DUMP (signature|privileged|development)
PASS  edu.androidsec.notes.reminder.ReminderActionReceiver объявлен, exported=false
    | receiver|edu.androidsec.notes.reminder.ReminderActionReceiver|false|-
PASS  androidx.core.content.FileProvider объявлен, exported=false
    | provider|androidx.core.content.FileProvider|false|-
PASS  edu.androidsec.notes.provider.TitlesProvider объявлен, exported=true
    | provider|edu.androidsec.notes.provider.TitlesProvider|true|-
PASS  edu.androidsec.notes.permission.READ_NOTES объявлено с protectionLevel=signature
    | <permission android:name="edu.androidsec.notes.permission.READ_NOTES" android:protectionLevel="0x2" />
PASS  TitlesProvider защищён readPermission и writePermission=edu.androidsec.notes.permission.READ_NOTES
Запрошенные разрешения:
    | android.permission.POST_NOTIFICATIONS
    | edu.androidsec.notes.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION
PASS  лишних разрешений нет (допустимы: android.permission.POST_NOTIFICATIONS edu.androidsec.notes.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION)
PASS  POST_NOTIFICATIONS запрошено (нужно для напоминания)

=== closed (шаг 2) ===
PASS  am broadcast (явный и в пакет): ресивер не вызывался
    | Broadcasting: Intent { act=edu.androidsec.notes.action.DONE flg=0x400000 cmp=edu.androidsec.notes/.reminder.ReminderActionReceiver (has extras) }
    | Broadcast completed: result=0
    | Broadcasting: Intent { act=edu.androidsec.notes.action.DONE flg=0x400000 pkg=edu.androidsec.notes (has extras) }
    | Broadcast completed: result=0
    | <logcat: строк ReminderActionReceiver нет>
PASS  content read на FileProvider отклонён
    | Error while accessing provider:edu.androidsec.notes.files
    | java.lang.SecurityException: Permission Denial: opening provider androidx.core.content.FileProvider from (null) (pid=9670, uid=2000) that is not exported from UID 10036


=== deeplink (шаг 4) ===
PASS  notes://note/1: открыто приложением, падения нет
    | Starting: Intent { act=android.intent.action.VIEW dat=notes://note/... }
    | Status: ok
    | LaunchState: COLD
    | Activity: edu.androidsec.notes/.MainActivity
    | TotalTime: 902
    | WaitTime: 908
    | Complete
PASS  notes://note/999999: открыто приложением, падения нет
    | Starting: Intent { act=android.intent.action.VIEW dat=notes://note/... }
    | Status: ok
    | LaunchState: COLD
    | Activity: edu.androidsec.notes/.MainActivity
    | TotalTime: 841
    | WaitTime: 852
    | Complete
PASS  notes://note/abc: открыто приложением, падения нет
    | Starting: Intent { act=android.intent.action.VIEW dat=notes://note/... }
    | Status: ok
    | LaunchState: COLD
    | Activity: edu.androidsec.notes/.MainActivity
    | TotalTime: 1175
    | WaitTime: 1228
    | Complete
PASS  notes://note/: открыто приложением, падения нет
    | Starting: Intent { act=android.intent.action.VIEW dat=notes://note/... }
    | Status: ok
    | LaunchState: COLD
    | Activity: edu.androidsec.notes/.MainActivity
    | TotalTime: 724
    | WaitTime: 739
    | Complete
Что показано на экране (сообщение об ошибке для abc и пустого id) — проверяется вручную.

=== provider (шаг 7) ===
PASS  content query от shell отклонён (SecurityException)
    | Error while accessing provider:edu.androidsec.notes.provider
    | java.lang.SecurityException: Permission Denial: opening provider edu.androidsec.notes.provider.TitlesProvider from (null) (pid=10109, uid=2000) requires edu.androidsec.notes.permission.READ_NOTES or edu.androidsec.notes.permission.READ_NOTES

PASS  content insert отклонён
    | Error while accessing provider:edu.androidsec.notes.provider
    | java.lang.SecurityException: Permission Denial: opening provider edu.androidsec.notes.provider.TitlesProvider from (null) (pid=10120, uid=2000) requires edu.androidsec.notes.permission.READ_NOTES or edu.androidsec.notes.permission.READ_NOTES

PASS  content delete отклонён
    | Error while accessing provider:edu.androidsec.notes.provider
    | java.lang.SecurityException: Permission Denial: opening provider edu.androidsec.notes.provider.TitlesProvider from (null) (pid=10133, uid=2000) requires edu.androidsec.notes.permission.READ_NOTES or edu.androidsec.notes.permission.READ_NOTES

Клиент с той же подписью (видит заголовки) и клиент с другой подписью (SecurityException) — проверяются вручную.

ИТОГО: PASS=18 FAIL=0

