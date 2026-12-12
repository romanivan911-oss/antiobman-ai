package com.sovetchik.screen.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class FaqItem(val q: String, val a: String)

private val FAQ_ITEMS = listOf(
    FaqItem(
        "1. Как работает «Оберег»?",
        "Приложение тихо работает в фоне и следит за звонками с незнакомых номеров. Если собеседник начинает запугивать, торопить или спрашивать код из СМС — на экране сразу загорается крупное предупреждение и подсказка, что ответить."
    ),
    FaqItem(
        "2. Зачем приложению нужны разрешения?",
        "• Микрофон — чтобы во время звонка с незнакомого номера распознавать уловки мошенников.\n" +
        "• Уведомления — чтобы вовремя увидеть, что во время разговора пришло СМС с кодом, и предупредить вас: «Никому не называйте цифры!».\n" +
        "• Специальные возможности — чтобы остановить обман в последний момент, если во время звонка вы откроете банк или начнёте установку опасного файла."
    ),
    FaqItem(
        "3. Это безопасно? Видит ли приложение пароли и баланс карты?",
        "Да, полностью безопасно. Мы специально отключили чтение экранов в настройках программы: «Оберег» не видит ваши пароли, суммы на счетах и личную переписку. Все проверки проходят строго внутри вашего телефона — записи разговоров и СМС никуда не отправляются."
    ),
    FaqItem(
        "4. Нужен ли для работы интернет?",
        "Нет. После установки приложение и встроенная нейросеть работают полностью без интернета — дома, на даче, в метро или в поездке. Интернет нужен только один раз, если вы захотите скачать умную нейросеть в настройках."
    ),
    FaqItem(
        "5. Что делать, если во время звонка загорелось красное предупреждение?",
        "1) Не паникуйте и никому не верьте на слово — кем бы ни представлялся звонящий (банком, полицией, Госуслугами или родственником).\n" +
        "2) Прочитайте вслух фразу-подсказку с экрана или нажмите красную кнопку «Положить трубку».\n" +
        "3) Если переживаете за близких или карту — сами перезвоните родственнику по привычному номеру из записной книжки или в банк по номеру с оборота карты."
    ),
    FaqItem(
        "6. Как проверить подозрительное СМС или сообщение из мессенджера?",
        "1) Нажмите и удерживайте палец на подозрительном сообщении, выберите «Копировать».\n" +
        "2) Откройте в «Обереге» кнопку «🔍 Проверить сообщение», нажмите «Вставить скопированный текст» и «Проверить через ИИ».\n" +
        "3) Через несколько секунд приложение простыми словами объяснит, в чём обман и что делать."
    ),
    FaqItem(
        "7. Какую нейросеть выбрать в разделе «Умный анализ (ИИ)»?",
        "• Без нейросети (0 МБ) — работает мгновенно на любом, даже самом старом телефоне по базе 180+ уловок мошенников.\n" +
        "• Gemma 3 1B (555 МБ) — быстрая умная нейросеть для большинства смартфонов (от 4 ГБ памяти), отвечает за 2–3 секунды.\n" +
        "• Gemma 4 E2B / E4B (2.6–3.7 ГБ) — самая глубокая проверка скрытых уловок для современных мощных смартфонов (от 6–8 ГБ памяти)."
    ),
    FaqItem(
        "8. Что делать, если значок защиты пропал или телефон «усыпил» приложение?",
        "Некоторые телефоны экономят заряд и закрывают программы в фоне. Зайдите в «Настройки» внутри «Оберега» и проверьте, что все разрешения выданы, а для «Оберега» отключено ограничение работы в фоне."
    )
)

@Composable
fun HelpScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onBack,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text("← Назад", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            }
            Text("Ответы на вопросы", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        }

        FAQ_ITEMS.forEach { item ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(item.q, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(item.a, fontSize = 16.sp, lineHeight = 22.sp)
                }
            }
        }

        OutlinedButton(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth().height(60.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("Назад в настройки", fontSize = 20.sp)
        }
    }
}
