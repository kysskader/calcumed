# Инструкция по интеграции раздела «Клинические протоколы» в основную ветку «КалькуМед»

Все изменения подготовлены и проверены на отдельной ветке **`feature/clinical-protocols`** в репозитории `C:\Projects\vncalculator2`.

---

## 1. Список новых и изменённых файлов

### Новые файлы
| Файл | Назначение |
|---|---|
| `app/src/main/assets/clinical_protocols.db.gz` | Сжатая офлайн-база SQLite (`16.32 МБ`, распаковывается в `67.54 МБ` за ~0.7 с): **412 полных протоколов** МЗ РБ (404 с `minzdrav.gov.by` + 8 уникальных из NotebookLM), **23 специальности**, **4 483 пункта содержания**, **8 868 записей МКБ-10**, FTS4 (`unicode61`) + тезаурус синонимов (575 терминов). |
| `app/src/main/java/by/med/vncalculator/ClinicalProtocolsRepository.kt` | Ленивый офлайн-репозиторий SQLite (Android API 26+): распаковка из `assets`, контроль версии схемы (`db_meta`), загрузка специальностей, содержания (TOC), дословных глав и движок умного поиска (МКБ-10 с кириллицей, синонимы, русский стемминг, Левенштейн). |
| `app/src/main/java/by/med/vncalculator/ClinicalProtocolsScreen.kt` | UI-экран на Jetpack Compose + Material 3: каталог 23 специальностей, недавние протоколы, избранное, фильтр Взрослые/Дети, умный поиск, ридер с интерактивным содержанием и быстрыми переходами, форматированием дословного текста (склейка PDF-переносов, выделение пунктов, подпунктов, подзаголовков и кодов МКБ-10), подсветкой поиска, `А-/А+` и копированием глав/реквизитов. |
| `app/src/main/res/drawable/ic_sec_clinical_protocols.xml` | Векторная иконка 11-го раздела в стиле `lucide` (`24×24`, `strokeWidth="2"`). |
| `scripts/build_clinical_protocols_db.py` | Скрипт пересборки и сжатия базы `clinical_protocols.db.gz` (External Content FTS4 + VACUUM). |
| `scripts/test_clinical_protocols_db.py` | Автотест целостности (`PRAGMA integrity_check`) и 20 клинических поисковых запросов. |

### Точечные правки в существующих файлах
- `app/src/main/java/by/med/vncalculator/AppSettings.kt` — добавлен 11-й элемент `CLINICAL_PROTOCOLS` в `enum class AppSection`.
- `app/src/main/java/by/med/vncalculator/MainActivity.kt` — добавлено состояние `clinicalProtocolsState`, заголовок/подзаголовок `TopAppBar`, иконка в `SectionIcon`, ветка в `SectionContent`, а также умная кнопка «Назад» (закрыть протокол → очистить поиск → вернуться к списку специальностей).

> Существующие расчёты ВН/ВКК, почечные формулы (CKD-EPI 2021 + ОПП Джеллиффа), справочники № 1657, № 1201, № 173, № 389, № 522, ВТЭО и настройки **не затронуты**.

---

## 2. Пошаговая передача и вливание в `main` (Windows PowerShell 5.1)

### Шаг 1. Проверить статус и закоммитить ветку `feature/clinical-protocols`
```powershell
Set-Location 'C:\Projects\vncalculator2'
git status
git add app/src/main/assets/clinical_protocols.db.gz `
        app/src/main/java/by/med/vncalculator/ClinicalProtocolsRepository.kt `
        app/src/main/java/by/med/vncalculator/ClinicalProtocolsScreen.kt `
        app/src/main/java/by/med/vncalculator/AppSettings.kt `
        app/src/main/java/by/med/vncalculator/MainActivity.kt `
        app/src/main/res/drawable/ic_sec_clinical_protocols.xml `
        scripts/build_clinical_protocols_db.py `
        scripts/test_clinical_protocols_db.py `
        docs/CLINICAL_PROTOCOLS_INTEGRATION.md
git commit -m "feat: add offline Clinical Protocols section with specialties, TOC and smart search"
```

### Шаг 2. Влить в `main` (или открыть Pull Request)
```powershell
git checkout main
git merge --no-ff feature/clinical-protocols -m "Merge feature/clinical-protocols into main"
```

### Шаг 3. Обновить версию (при подготовке релиза)
В `app/build.gradle.kts` увеличить:
- `versionCode = 7`
- `versionName = "2.1"` (или нужный номер релиза)

### Шаг 4. Прогнать тесты и собрать подписанный release APK
```powershell
$jbr = 'C:\Program Files\Android\Android Studio\jbr'
Set-Location 'C:\Projects\vncalculator2'
$env:JAVA_HOME = $jbr
.\gradlew.bat testDebugUnitTest assembleRelease --console=plain --offline "-Dorg.gradle.java.home=$jbr" "-PkeystoreFile=E:\vn-release-key.jks"
```

### Шаг 5. Проверить подпись APK и отправить в GitHub
```powershell
# Проверка v2/v3 подписи (указать актуальную версию build-tools при необходимости)
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\35.0.0\apksigner.bat" verify --verbose app\build\outputs\apk\release\app-release.apk

git push origin main
```

---

## 3. Что проверить вручную на устройстве после установки APK
1. Открыть нижнюю панель «Все разделы» → выбрать **«Клинические протоколы»** (первое открытие распакует БД за ~0.6–1 с, все последующие — мгновенные).
2. Проверить каталог **23 специальностей**, фильтр **«Взрослые / Дети»** и добавление в **«Избранное»**.
3. Проверить умный поиск: ввести `и21.0`, `I21`, `ОИМ`, `воспаление легких`, `пнивмония` — убедиться в релевантной выдаче.
4. Открыть крупный протокол → нажать на пункт в **«Содержании»** (плавный переход + подсветка заголовка) → пролистать вниз и проверить индикатор текущей главы, плавающую панель навигации, кнопки **`А-` / `А+`**, поиск внутри протокола с подсветкой и кнопку **«Копировать»**.
5. Проверить аппаратную кнопку **«Назад»**: закрытие протокола → очистка поиска → возврат к специальностям → возврат на стартовый экран.

---

## 4. Как обновлять базу протоколов в будущем
1. Пересобрать базу скриптом `python scripts/build_clinical_protocols_db.py` и увеличить `EXPECTED_SCHEMA_VERSION` в `ClinicalProtocolsRepository.kt` (чтобы приложение автоматически перераспаковало обновлённую базу у пользователей при обновлении APK).
2. Прогнать проверку `python scripts/test_clinical_protocols_db.py` (должно быть `PRAGMA integrity_check: ok` и `PASSED: 20/20`).
