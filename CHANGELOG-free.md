# CustomTV (free version)

## v1.25.0 (2026-12-15)

*   Add a faded badge option for assigned chatter labels
*   Allow marking chatter labels as removed while keeping their history
*   Add an optional removal reason with autocomplete for removed chatter labels
*   Disable proximity screen blanking by default
*   Fix ended Hype Trains staying stuck on screen
*   Refresh active channel events after reconnecting
*   Fix the player's play/pause button staying stuck on Play while the video is playing

### Russian

*   Для выданных меток чаттеров добавлена настройка полупрозрачного значка
*   Метки чаттеров теперь можно отмечать как снятые с сохранением истории
*   Для снятых меток чаттеров добавлена причина снятия с автодополнением
*   Отключение экрана по датчику приближения выключено по умолчанию
*   Завершившиеся хайп-трейны больше не зависают на экране
*   Активные события канала теперь обновляются после восстановления соединения
*   Исправлено залипание кнопки воспроизведения в состоянии паузы во время показа видео

## v1.24.0 (2026-12-12)

*   Add an audio-only button to live stream Picture-in-Picture
*   Switch fullscreen chat mode by double-tapping the video
*   Show stream info at the top of the fullscreen player
*   Hide the paid promotion notice with player controls
*   Make player notices more compact
*   Add Report to the chat message menu
*   Add Share to the chat link menu
*   Record and display the channel where a chatter label was assigned
*   Add comment autocomplete when assigning chatter labels
*   Make the chatter card labels section clickable as a whole
*   Show a "Saved!" confirmation on label save buttons
*   Move chat moderators into a standalone sheet
*   Show the moderator count in the chat menu
*   Move chat modes into a standalone sheet
*   Move chat appearance settings into a subpage
*   Show the paused-scroll status and new message count on two lines
*   Fill the full chat height in chatter card messages and mentions
*   Use a single top progress bar when loading the chatter card
*   Disable proximity screen blanking in landscape by default
*   Keep the player's play/pause button in sync with playback
*   Hide the center pause button while buffering
*   Hide chat autocomplete when the message field loses focus
*   Close the chatter card when entering Picture-in-Picture
*   Sort BestLogs search results from newest to oldest

### Russian

*   В «Картинку в картинке» для прямых трансляций добавлена кнопка «Только звук»
*   Двойное нажатие по видео в полноэкранном режиме переключает режим чата
*   Информация о стриме в полноэкранном режиме теперь показывается сверху
*   Уведомление о платной рекламе скрывается вместе с управлением плеером
*   Уведомления в плеере стали компактнее
*   В меню сообщений чата добавлено действие «Пожаловаться»
*   В меню ссылок чата добавлено действие «Поделиться»
*   Для меток чаттеров сохраняется и отображается канал выдачи
*   Добавлено автодополнение комментариев при выдаче меток чаттерам
*   Раздел меток в карточке чаттера стал нажимаемым целиком
*   На кнопках сохранения меток появилось подтверждение «Сохранено!»
*   Список модераторов чата вынесен в отдельную шторку
*   Количество модераторов теперь показывается в меню чата
*   Режимы чата вынесены в отдельную шторку
*   Настройки оформления чата вынесены на подстраницу
*   Статус паузы прокрутки и счётчик новых сообщений теперь отображаются в две строки
*   Сообщения и упоминания в карточке чаттера теперь занимают всю высоту чата
*   При загрузке карточки чаттера показывается единый верхний индикатор прогресса
*   Отключение экрана по датчику приближения в альбомной ориентации выключено по умолчанию
*   Кнопка воспроизведения/паузы в плеере теперь синхронизирована с состоянием видео
*   Центральная кнопка паузы больше не показывается во время буферизации
*   Автодополнение в чате скрывается при потере фокуса полем ввода
*   Карточка чаттера сразу закрывается при переходе в «Картинку в картинке»
*   Результаты поиска в BestLogs сортируются от новых к старым

## v1.23.1 (2026-12-08)

*   Long-pressing a message in the chatter card now opens its menu
*   Stale channel lists on Home are less dimmed
*   Fix memory growth when watching with the chat hidden or in Picture-in-Picture

### Russian

*   Долгое нажатие на сообщение в карточке чаттера открывает его меню
*   Устаревшие списки каналов на главном экране меньше затемняются
*   Исправлена утечка памяти при скрытом чате или в режиме «Картинка в картинке»

## v1.23.0 (2026-12-07)

*   Add a channel subscription button to the stream header
*   Add a Gift a subscription action to the live chat menu
*   Add hiding channels from Explore and managing hidden channels in Settings
*   Add a button to leave an outgoing raid and stay on the current channel
*   Group copy options in the message menu into a submenu
*   Add an option to paste a copied message directly into the chat input
*   Rework the stream header layout and smooth out its collapse animation
*   Put the channel name above the stream title in live stream cards
*   Pause the temporary mention pin timer while something is open over the chat
*   Recover live playback when switching between Wi-Fi and mobile data under a VPN
*   Rebuffer live streams to the live edge on a quick pause and play during smooth sound fade-out
*   Avoid jumping to the live edge and stalling while media requests are slow
*   Give the player page more time to respond on reload attempts over a slow connection

### Russian

*   Добавлена кнопка подписки на канал в шапку стрима
*   Добавлено действие «Подарить подписку» в меню чата стрима
*   Добавлено скрытие каналов из раздела «Обзор» и управление списком скрытых каналов в настройках
*   Добавлена кнопка выхода из исходящего рейда, чтобы остаться на текущем канале
*   Варианты копирования в меню сообщения объединены в подменю
*   Добавлена возможность вставить скопированное сообщение сразу в поле ввода
*   Обновлена вёрстка шапки стрима и анимация её сворачивания
*   В карточках стримов имя канала теперь выводится над названием трансляции
*   Таймер временного закрепления упоминания теперь ставится на паузу, пока поверх чата что-то открыто
*   Исправлено восстановление стрима при переключении между Wi-Fi и мобильной сетью с включённым VPN
*   Исправлен возврат к прямому эфиру при быстром переключении паузы и воспроизведения во время плавного затухания звука
*   Плеер больше не сбрасывает воспроизведение к краю эфира, пока медиазапросы идут медленно
*   Увеличен таймаут ожидания ответа страницы плеера при повторных перезагрузках на медленном соединении

## v1.22.0 (2026-12-05)

*   Collapse lower-priority chatter badges into a clickable counter with configurable limit and priority
*   Return to the previous chatter card with Back when opening one card from another
*   Close the chatter card and bring up the message input when swiping to reply
*   Show Play/Pause in Picture-in-Picture instead of inactive skip buttons
*   Stop the home screen from flashing when opening settings from a stream
*   Hide the Twitch audience plaque in Picture-in-Picture
*   Fix overly rounded video corners in Picture-in-Picture on Android 17
*   Prevent audio from a previous stream from playing while switching channels
*   Stop the open stream and chat from reloading when the wallpaper or system theme colors change
*   Fix opening chatter cards from reply threads
*   Fix opening a chatter card while the keyboard is open
*   Remove the tap highlight on a chatter's name inside their own card

### Russian

*   Менее приоритетные значки чаттеров теперь сворачиваются в кликабельный счётчик; лимит и приоритет можно настроить
*   При переходе из одной карточки чаттера в другую кнопка «Назад» теперь возвращает к предыдущей карточке
*   Свайп для ответа в карточке чаттера теперь закрывает её и сразу переводит в поле ввода
*   В режиме «Картинка в картинке» теперь показывается только кнопка воспроизведения или паузы вместо неактивных кнопок переключения
*   При открытии настроек со стрима больше не мелькает главный экран
*   Плашка аудитории Twitch больше не показывается в режиме «Картинка в картинке»
*   Исправлено чрезмерное скругление углов видео в режиме «Картинка в картинке» на Android 17
*   Исправлено воспроизведение звука предыдущего стрима во время переключения на другой канал
*   Открытый стрим и чат больше не перезагружаются при автоматической смене обоев или цветов системы
*   Исправлено открытие карточки чаттера из веток ответов
*   Исправлено открытие карточки чаттера при открытой клавиатуре
*   Убрана подсветка нажатия на имя автора внутри его собственной карточки

## v1.21.0 (2026-12-02)

*   Switch video quality smoothly without pausing when entering fullscreen or zooming
*   Follow outgoing raids even while the screen is locked
*   Prevent live streams from freezing after pauses or during background recovery
*   Show live progress, incoming matches, and a Stop button during chatter label checks
*   Show a progress spinner in the Save button while saving chatter labels
*   Add haptic feedback when moving between steps on settings sliders
*   Keep player controls and the fullscreen info bar hidden while the video is zoomed
*   Keep the Twitch audience plaque clear of the top buttons and overlaid chat in fullscreen
*   Fix Picture-in-Picture video framing, preserve state across screen changes, and close menus on entry
*   Keep app player controls hidden over Twitch dialogs

### Russian

*   Переключение качества видео при переходе в полноэкранный режим или зуме больше не ставит воспроизведение на паузу
*   Переход по исходящим рейдам теперь срабатывает и при заблокированном экране
*   Исправлено зависание прямых трансляций после пауз и при восстановлении в фоне
*   Во время проверки меток чаттеров теперь показываются прогресс, найденные совпадения по мере поиска и кнопка остановки
*   В кнопке «Сохранить» для меток чаттеров теперь показывается индикатор загрузки во время сохранения
*   Добавлен тактильный отклик при переключении шагов на ползунках в настройках
*   Элементы управления плеером и верхняя панель информации в полноэкранном режиме больше не появляются при зуме
*   Плашка аудитории Twitch в полноэкранном режиме больше не перекрывается верхними кнопками и чатом поверх видео
*   Исправлено кадрирование в режиме «Картинка в картинке», сохранение состояния при пересоздании экрана и закрытие меню при входе
*   Элементы управления приложения больше не перекрывают диалоговые окна Twitch

## v1.20.0 (2026-11-30)

*   Add an optional AMOLED black theme
*   Prevent live timers, counters, and chat timestamps from jumping as they update
*   Improve the appearance of poll and prediction action buttons
*   Expand the player instead of returning to Settings when leaving picture-in-picture
*   Allow the screen to sleep when the mini player is hidden
*   Fix the offline channel banner reloading when a sheet or dialog opens
*   Fix tapping a chatter's name or badge above a wrapped link in chat
*   Fix the chat input hint wrapping onto a second line

### Russian

*   Добавлена опциональная чёрная AMOLED-тема
*   Таймеры, счётчики и время сообщений в чате больше не дёргаются при обновлении
*   Улучшен внешний вид кнопок действий в опросах и предсказаниях
*   При выходе из режима «Картинка в картинке» теперь разворачивается плеер вместо возврата в настройки
*   Экран теперь может гаснуть, когда мини-плеер скрыт
*   Исправлена перезагрузка баннера неактивного канала при открытии окон и панелей
*   Исправлено нажатие на имя или значок автора в чате над перенесённой ссылкой
*   Исправлен перенос подсказки в поле ввода чата на вторую строку

## v1.19.0 (2026-11-27)

*   Automatically update Hype Train names and colors for limited-time Twitch events, including Heist Trains
*   Fix streams getting stuck when switching networks
*   Keep chat-only mode active after swiping the video away in landscape

### Russian

*   Автоматически обновлять названия и цвета хайп-трейнов для временных событий Twitch, включая поезда ограбления
*   Исправить зависание трансляций при переключении между сетями
*   Сохранять режим «Только чат» после скрытия видео свайпом в горизонтальной ориентации

## v1.18.0 (2026-11-21)

*   Turn off the screen during playback when the proximity sensor stays covered
*   Disable chat input when a timeout is detected and show a countdown in its place
*   Show release notes in the app when an update is available
*   Show label comments on chatter cards
*   Fix streams getting stuck after a network interruption
*   Fix endless loading when opening an offline channel
*   Hide Twitch’s “certain audiences” warning in picture-in-picture

### Russian

*   Гасить экран во время просмотра, если датчик приближения остаётся закрытым
*   Отключать поле ввода в чате при обнаружении таймаута и показывать вместо него обратный отсчёт
*   Показывать список изменений прямо в приложении, когда доступно обновление
*   Показывать комментарии к меткам в карточках участников чата
*   Исправить зависание трансляций после обрыва сети
*   Исправить бесконечную загрузку при открытии канала, который не в эфире
*   Скрывать предупреждение Twitch о контенте для определённой аудитории в режиме «Картинка в картинке»

## v1.17.0 (2026-11-17)

*   Switch seamlessly to audio-only playback in the background
*   Recover stalled live streams more reliably
*   Keep Twitch playback from interrupting audio from other apps
*   Restore the player layout when Twitch styles fail to load
*   Restore missing Twitch chat badges without reopening chat
*   Fix blank lines after chat messages
*   Fix a Hype Train countdown that could get stuck on screen
*   Run Chatter Labels checks from chatter cards, including BestLogs searches
*   Keep the Chatter Labels editor and Save button above the keyboard
*   Add daily usage statistics with an opt-out in privacy settings
*   Make settings headings easier to scan
*   Refine the player icons and animate the follow heart
*   Show a wavy progress indicator while downloading updates

## v1.16.1 (2026-11-09)

*   Reduce chat memory usage
*   Improve diagnostic reports for out-of-memory crashes
*   Fix chat message menu width

## v1.16.0 (2026-11-08)

*   Add search across settings
*   Show channel moderators in the chat menu
*   Fix old stream audio playing after playback recovery
*   Improve switching between video quality and audio-only playback
*   Prevent background playback from interrupting microphone recording
*   Handle streams going offline and returning during playback
*   Move chat loading progress to the bottom without shifting messages
*   Improve the Hype Train progress animation

## v1.15.0 (2026-11-04)

*   Add support for Chatter Labels comments
*   Show stream details in channel search
*   Show loading progress in channel and category search
*   Improve search opening and closing animations
*   Dim recent channels while their stream details are out of date
*   Make picture-in-picture transitions smoother
*   Fade player controls in picture-in-picture and the mini player
*   Improve playback recovery after network changes
*   Improve chat and live event reconnection after failures
*   Prevent offline channels from starting playback in the background
*   Refresh CustomTV badges while the chat stays open
*   Remove vibration on a long press in the player
*   Hide unnecessary errors when Twitch withholds social links

## v1.14.0 (2026-10-28)

*   Show CustomTV badges in the chat
*   Paint mentioned nicks with their 7TV paints
*   Dim the follow list on Home while it is out of date
*   Hide Play on an offline channel
*   Fix a stream that never starts after a network switch

## v1.13.1 (2026-10-26)

*   Make the chat scroll smoother
*   Delete a chatter from a label with a long press
*   Show the profile menu without a login and on your own profile
*   Offer Report on a chatter card without a login
*   Restart the stream after a network switch
*   Keep retrying a stream that fails to load
*   Fix the stream stopping when the connection drops

## v1.13.0 (2026-10-26)

*   Show channel shoutouts in the chat
*   Show 7TV, FFZ, and BTTV badges and 7TV name paints in the chat
*   Show 7TV and BTTV personal emotes in the chat
*   Hide the stream and keep the chat with a swipe on the stream info
*   Fade the player's sound in and out, with a Smooth sound setting
*   Show the full screen stream info under the video
*   Restart a live stream that stalls or falls behind
*   Show minutes and hours since a channel's last broadcast
*   Improve the visuals and animations of a channel's page
*   Add Open message logs to the profile menus
*   Search chatter labels by nick, and show a label's chatters from its count
*   Keep a stream paused when it is paused while loading

## v1.12.0 (2026-10-23)

*   Show finished emotes in the chat field as pictures, with their modifiers
*   Copy a chat message with a swipe right
*   Bring back your sent messages from a history button in the chat field
*   Show which channel a shared chat message comes from
*   Show subscriptions and announcements from other channels in a shared chat
*   Stop applying chat mode limits to moderators and VIPs
*   Show the full list of Premium features
*   Offer an available update along with a problem notice
*   Show a notice after copying on Android 12L and older
*   Vibrate once on a long press instead of twice
*   Close the whole stream after a raid, not only the raided channel
*   Stop the screen staying dark after a sheet closes
*   Fix the black ellipsis in cut-off chat messages

## v1.11.1 (2026-10-21)

*   Show chatter labels on the channel profile and edit them there
*   Make purple text easier to read
*   Warn about personal data before sending a problem report
*   Add screen details to crash reports
*   Fix a crash when copying a chat message in a small window

## v1.11.0 (2026-10-20)

*   Add a play and pause button in the middle of the player
*   Show Premium features where they live, with a lock
*   Add icons to the chat menu
*   Refresh chatter labels while the chat is open
*   Fix chat sheets jumping as they open or a browser tab opens
*   Fix swiping a snackbar away

## v1.10.0 (2026-10-18)

*   Open twitch.tv links in the app
*   Zoom the player with a pinch
*   Play full screen in Auto quality
*   Cancel a hanging chat message from its progress button
*   Keep the keyboard up while scrolling or replying in chat
*   Bring back chat messages missed during a reconnect
*   Show the chat loading bar while the chat reconnects
*   Fix Twitch's content classification gate before playback
*   Fix badges and moderator actions in a chatter card opened by the `/user` command
*   Fix links right after an `@` in chat
*   Fix wide turned emotes covering neighbouring messages

## v1.9.0 (2026-10-15)

*   Show categories and stream tags in the app's language
*   Add "Mention" to the message menu
*   Add a mention button to the chatter card
*   Add a Licenses page in Settings
*   Add tags to a channel's live stream on its profile
*   Improve Settings navigation with a repeated tap on its navbar item
*   Improve the style of a profile's recent categories
*   Improve "About" panels display when switching tabs
*   Highlight links in a folded pinned message
*   Hide chapters without a category from a profile's recent categories
*   Retry loading recordings when Twitch fails for a moment
*   Fix live stream info updates stopping after a reconnect
*   Fix Twitch's low latency hint covering its close button
*   Fix the pinned message jumping while it folds
*   Fix the player swipe when another finger touches the screen

## v1.8.0 (2026-10-14)

*   Add Chatter Labels, previously a Premium feature
*   Add recent mentions to the chatter card
*   Add a setting to keep a stopped chat in place after sending
*   Check for updates on GitHub, without a Telegram account
*   Reduce the app size
*   Show the best emote and nick suggestions right above the chat field
*   Order nick suggestions by who wrote last
*   Show the followed channels sooner after the app starts
*   Keep mention alerts silent while the app is in the background
*   Reload the player when it hangs while loading
*   Fix returning to the open section after picture-in-picture with a mini player

## v1.7.0 (2026-10-13)

*   Add a long-press menu to links in chat
*   Open the message menu with a long press on badges
*   Mark the reply target in the thread
*   Unfold a selected reply upward at the bottom of the chat
*   Pause chat auto-scroll while you touch a message or its menu is open
*   Keep the keyboard up under the message and link menus
*   Hide the stream info while the keyboard is open
*   Lower the chat message field and the thread header
*   Show a spinner and retry while the player recovers from an error
*   Retry loading the followed channels and warn when the list is out of date
*   Vibrate on pull to refresh
*   Show the latest found version when no update is found
*   Show the button that reopens the login page only after you return to the app
*   Hide the follow button on your own channel
*   Fix the audience plaque overlapping the player's buttons
*   Fix taps around the audience plaque pausing a recording
*   Fix long presses and swipes on messages in an active chat
*   Fix the stream info opening without the player controls after picture-in-picture
*   Fix a message being sent to another channel after a raid
*   Fix the updates check hanging until the app restarts

## v1.6.0 (2026-10-10)

*   Add a sleep timer that closes the player
*   Add icons to the settings
*   Report chatters and channels on Twitch
*   Show a moderator's warning in the chat
*   Put a circle under the reply swipe arrow
*   Enter picture-in-picture when another app opens from a notification
*   Support phones with 32-bit Android
*   Drop support for x86 devices
*   Reduce the app size
*   Optimize update checks
*   Fix recent channels not refreshing when there are many of them
*   Shorten the problem report message

## v1.5.0 (2026-10-08)

*   Add gesture tips and a gestures page in the settings
*   Refresh the look of the Premium banner and the Home header
*   Move the navigation bar to the side on wide screens
*   Turn the channel search on Home into a button
*   Suggest followed and offline channels in the channel search
*   Make the section titles on Home sticky
*   Remove a recent channel with a swipe or from its long-press menu
*   Show the Home refresh as a bar instead of moving the list
*   Smooth the stream info panel collapse
*   Add a follow heart to the stream info
*   Add a compact overlay chat to the full screen player
*   Seek a recording with taps on the sides of the video
*   Stop pausing a recording on a tap
*   Hide the player's volume slider and always play at full volume
*   Split the settings into pages by category
*   Let a running Twitch login be reopened or cancelled
*   Show the recent chat loading as a bar
*   Hide chat events while replying
*   Fix a swipe down from the status bar in full screen

## v1.4.0 (2026-10-07)

*   Add a full screen player
*   Add an emote search to the emote picker
*   Suggest frequently used emotes after typing a colon
*   Send a problem report with the app log from the settings
*   Remember the keyboard height separately for portrait and landscape
*   Show the play and pause button in picture-in-picture right away
*   Hide the Twitch player controls in picture-in-picture
*   Reload the player after an error with a non-English Twitch interface
*   Fit profile tabs to their titles and make them scrollable
*   Fix profile stats breaking across lines
*   Fix an empty strip under the keyboard after minimizing a stream
*   Fix crash report and update notifications replacing other notifications

## v1.3.0 (2026-10-07)

*   Add Russian translation
*   Show progress while logging in to Telegram
*   Fix detecting app updates from posts that mention older versions

## v1.2.0 (2026-10-07)

*   Add sound and vibration on mentions
*   Add smooth chat scrolling
*   Load recent chat messages when opening a channel
*   Ask to enable notifications for app updates and crash reports
*   Explain how to install updates blocked by Play Protect
*   Keep the stream info available while typing in chat
*   Scroll to settings that appear after turning on a switch
*   Show the Premium price in dollars depending on the region
*   Fix black screen on streams for certain audiences
*   Fix a crash when closing the app from picture-in-picture

## v1.1.0 (2026-10-07)

*   Improve Premium features list
*   Show Premium banner occasionally
*   Improve refresh indicator for recent channels
*   Remember recent channels' streams between launches

## v1.0.4 (2026-10-06)

*   Confirm the phone number before logging in to Telegram
*   Show where the Telegram login code was sent
*   Send the login code again when Telegram allows it

## v1.0.3 (2026-10-06)

*   Fix an extra title bar at the top of the screen

## v1.0.2 (2026-10-06)

*   Smaller app size
*   Add timeouts for updates checks
*   Open Premium Telegram group for upgrading when the account already has access

## v1.0.1 (2026-10-06)

*   Log releases from updates check

## v1.0 (2026-10-06)

*   Initial release.
