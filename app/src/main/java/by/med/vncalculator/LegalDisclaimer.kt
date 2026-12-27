package by.med.vncalculator

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object LegalTexts {
    const val PRIVACY_POLICY_URL = "https://calcumed.xyz/privacy.html"
    const val WELCOME_TITLE = "Добро пожаловать в КалькуМед"
    const val WELCOME_BODY =
        "«КалькуМед» — медицинский справочник и вспомогательный калькулятор на основе нормативных правовых актов и клинических протоколов Республики Беларусь.\n\n" +
            "• Приложение не хранит и не передаёт информацию о пациентах. Не вводите ФИО, номера карт и иные персональные данные.\n" +
            "• Вся информация и расчёты работают офлайн и носят исключительно справочный характер.\n" +
            "• Решение, диагноз и назначения даёт только врач.\n" +
            "• Проверка обновлений обращается к GitHub Releases, обезличенная техническая аналитика — к Яндекс AppMetrica.\n" +
            "• Функция «Мост» передаёт текст на ПК по коду компьютера только по вашей команде (временное хранение до 30 минут с автоудалением)."

    const val CHECKBOX_LABEL = "Я ознакомлен(а) с медицинским дисклеймером и Политикой конфиденциальности."

    const val SHORT_LEGAL_SUMMARY =
        "• Назначение: медицинский справочник и вспомогательный калькулятор (не медицинское изделие).\n" +
            "• Данные пациентов: не хранятся и не передаются; расчёты выполняются локально.\n" +
            "• Клинические решения: вся информация справочная; решения и назначения даёт только врач.\n" +
            "• Сеть и аналитика: проверка обновлений — GitHub Releases (github.com/kysskader/calcumed), аналитика — Яндекс AppMetrica.\n" +
            "• Функция «Мост»: передаёт текст на ПК по коду компьютера; текст хранится до 30 минут и удаляется автоматически. Не пересылайте персональные данные пациентов.\n" +
            "• Разработчик: Юрий Давыдов (физлицо, Республика Беларусь), Dr.juriy@gmail.com."

    const val FULL_LEGAL_DISCLAIMER =
        "1. Назначение и статус\n" +
            "«КалькуМед» является медицинским справочником и вспомогательным калькулятором для специалистов здравоохранения и информационных целей. Приложение не зарегистрировано как медицинское изделие и не заменяет очный осмотр, диагностику и клиническое мышление.\n\n" +
            "2. Отсутствие хранения данных о пациентах\n" +
            "Приложение не хранит, не формирует базы историй болезни и не передаёт третьим лицам сведения о пациентах. Параметры расчётов обрабатываются локально на устройстве. Запрещается вводить в поля приложения персональные данные пациентов (ФИО, личные номера, номера карт, контакты).\n\n" +
            "3. Справочный характер информации\n" +
            "Все материалы, шкалы, формулы и выдержки из нормативных документов Республики Беларусь носят справочный характер. Нормативные акты могут изменяться, а при автоматической обработке справочников возможны расхождения с официальным опубликованием; приоритет имеют официальные тексты НПА и актуальные клинические протоколы.\n\n" +
            "4. Ответственность врача\n" +
            "Окончательное клиническое решение, постановка диагноза, оформление документов (включая листки и справки о временной нетрудоспособности, заключения ВКК) и назначение лекарственных препаратов осуществляются исключительно лечащим врачом или уполномоченной комиссией. Разработчик не несёт ответственности за последствия применения справочных данных без очной врачебной оценки.\n\n" +
            "5. Экстренные состояния\n" +
            "Приложение не предназначено для оказания экстренной медицинской помощи.\n\n" +
            "6. Сетевые функции\n" +
            "• Проверка обновлений: GitHub Releases (https://github.com/kysskader/calcumed).\n" +
            "• Обезличенная техническая аналитика: Яндекс AppMetrica (стабильность, версия приложения, популярность разделов, без ПДн пациентов).\n" +
            "• Функция «Мост»: перенос текста между телефоном и ПК по коду компьютера по инициативе пользователя; текст хранится на сервере до 30 минут, затем автоматически удаляется. Не используйте «Мост» для пересылки персональных данных пациентов.\n\n" +
            "7. Контакты разработчика\n" +
            "Юрий Давыдов (физическое лицо, Республика Беларусь)\n" +
            "E-mail: Dr.juriy@gmail.com\n" +
            "Веб-версия: https://calcumed.xyz"

    const val PRIVACY_POLICY =
        "Дата публикации: 25 декабря 2026 г.\n" +
            "Разработчик: Юрий Давыдов (физическое лицо, Республика Беларусь)\n" +
            "Контактный e-mail: Dr.juriy@gmail.com\n" +
            "Репозиторий и обновления: https://github.com/kysskader/calcumed\n" +
            "Веб-версия: https://calcumed.xyz\n" +
            "Онлайн-версия: https://calcumed.xyz/privacy.html\n\n" +
            "1. Общие положения\n" +
            "Настоящий документ описывает порядок обработки технических данных и правовые условия использования мобильного и веб-приложения «КалькуМед» в соответствии с законодательством Республики Беларусь (включая Закон «О защите персональных данных» № 99-З и Закон «О здравоохранении») и требованиями магазинов приложений, включая Google Play.\n\n" +
            "2. Назначение приложения и медицинский дисклеймер\n" +
            "• «КалькуМед» является исключительно медицинским справочником и вспомогательным расчётным инструментом на основе нормативных правовых актов и клинических протоколов Республики Беларусь.\n" +
            "• Приложение не является медицинским изделием и не предназначено для самостоятельной постановки диагноза, скрининга, мониторинга, проведения медицинских вмешательств или автоматизированного принятия клинических решений.\n" +
            "• Вся информация в приложении носит исключительно справочный характер. Нормативные правовые акты могут изменяться; приоритет всегда имеют официальные тексты НПА и актуальные клинические протоколы.\n" +
            "• Окончательное клиническое решение, постановку диагноза, оформление медицинской документации (включая листки и справки о временной нетрудоспособности, заключения ВКК) и назначение лекарственных препаратов даёт только лечащий врач или уполномоченная комиссия.\n" +
            "• Приложение не предназначено для оказания экстренной медицинской помощи.\n\n" +
            "3. Информация о пациентах\n" +
            "• Приложение не хранит, не формирует базы историй болезни и не передаёт третьим лицам персональные данные, медицинские карты или иную информацию о пациентах.\n" +
            "• Расчёты выполняются локально на устройстве пользователя без привязки к идентификаторам пациента.\n" +
            "• Пользователям запрещается вводить в поля приложения и передавать через сетевые функции ФИО, личные номера, номера медицинских карт, контакты и любые иные сведения, позволяющие идентифицировать пациента.\n\n" +
            "4. Сетевые функции и техническая обработка данных\n" +
            "4.1. Проверка обновлений: приложение обращается к GitHub Releases (https://github.com/kysskader/calcumed) исключительно для проверки наличия новых версий и получения описания релиза.\n" +
            "4.2. Техническая аналитика: для оценки стабильности и улучшения справочника используется сервис Яндекс AppMetrica. Он собирает обезличенные технические данные (версия приложения, тип и ОС устройства, открытые разделы, события использования, сведения о сбоях) без персональных данных пациентов. Офлайн-события могут буферизоваться и отправляться при появлении сети.\n" +
            "4.3. Функция «Мост» (перенос текста на ПК): передача текста между мобильным устройством и ПК осуществляется через сайт приложения исключительно по инициативе пользователя с привязкой к коду компьютера. Передаваемый текст временно хранится на сервере до 30 минут, после чего автоматически удаляется. Пересылать через «Мост» персональные данные пациентов запрещено.\n" +
            "4.4. Обращения по электронной почте: если пользователь самостоятельно направляет письмо на Dr.juriy@gmail.com, адрес электронной почты и содержание обращения используются только для ответа на запрос.\n\n" +
            "5. Цели обработки\n" +
            "Технические данные обрабатываются исключительно для доставки обновлений, работы функции «Мост», диагностики сбоев и улучшения качества справочника. Данные не используются для рекламы и не продаются третьим лицам.\n\n" +
            "6. Права пользователя и контакты\n" +
            "По всем вопросам, связанным с конфиденциальностью, работой приложения и удалением ваших обращений по электронной почте, вы можете связаться с разработчиком: Юрий Давыдов (Республика Беларусь), Dr.juriy@gmail.com.\n\n" +
            "Актуальная версия настоящего документа всегда публикуется на сайте приложения."
}

@Composable
fun LegalTextDialog(
    title: String,
    text: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(text, style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Закрыть") }
        }
    )
}

@Composable
fun LegalWelcomeGate(onAccept: () -> Unit) {
    var accepted by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var showFullLegal by remember { mutableStateOf(false) }

    if (showPrivacy) {
        LegalTextDialog("Политика конфиденциальности", LegalTexts.PRIVACY_POLICY) { showPrivacy = false }
    }
    if (showFullLegal) {
        LegalTextDialog("Правовая информация и дисклеймер", LegalTexts.FULL_LEGAL_DISCLAIMER) { showFullLegal = false }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = LegalTexts.WELCOME_TITLE,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = LegalTexts.WELCOME_BODY,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { accepted = !accepted }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Checkbox(checked = accepted, onCheckedChange = { accepted = it })
                    Text(
                        text = LegalTexts.CHECKBOX_LABEL,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Button(
                    onClick = onAccept,
                    enabled = accepted,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Принимаю", fontWeight = FontWeight.Bold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showPrivacy = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Политика конфиденциальности", fontSize = 11.5.sp, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { showFullLegal = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Правовая информация", fontSize = 11.5.sp, maxLines = 1)
                    }
                }
                val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
                TextButton(
                    onClick = { runCatching { uriHandler.openUri(LegalTexts.PRIVACY_POLICY_URL) } },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Политика конфиденциальности на сайте (calcumed.xyz) ↗",
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
