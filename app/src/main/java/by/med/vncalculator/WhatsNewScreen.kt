package by.med.vncalculator

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

const val WHATS_NEW_VERSION = "2.2"

private data class WhatsNewSlide(
    val badge: String,
    val title: String,
    val bullets: List<String>,
    @DrawableRes val imageRes: Int
)

private val WHATS_NEW_SLIDES = listOf(
    WhatsNewSlide(
        badge = "Новое · Офлайн OCR",
        title = "Умный сканер бланков и выписок",
        bullets = listOf(
            "Распознаёт КЩС, ОАК, биохимию и текст на русском и английском 100% офлайн (PaddleOCR v5).",
            "Многостраничный скан («+ Стр.» из камеры или галереи) и авто-поворот перевёрнутых фото.",
            "Авто-обезличивание ФИО, дат рождения, телефонов и номеров карт + вкладка «Выжимка» без анализов."
        ),
        imageRes = R.drawable.whats_new_1
    ),
    WhatsNewSlide(
        badge = "110 калькуляторов",
        title = "Калькуляторы, Инфузомат и общая память",
        bullets = listOf(
            "Все 110 калькуляторов в режиме «Список» или «Карточки» с подробными рекомендациями и справками.",
            "Новый «Инфузомат» (поиск A–Z, концентрации в %, автоподстановка доз), баланс жидкости с диурезом, 39-факторный Caprini, полный SAPS II и APACHE II.",
            "Общая оперативная память показателей автоматически синхронизирует вес, возраст и анализы между разделами (без сохранения на диск)."
        ),
        imageRes = R.drawable.whats_new_2
    ),
    WhatsNewSlide(
        badge = "Новые разделы",
        title = "Анестезиология и ОРИТ",
        bullets = listOf(
            "«Единый предоперационный осмотр» (взрослые, дети, ожирение) с готовой сводкой и копированием в 1 тап.",
            "«Быстрый ввод параметров» в ОРИТ, профильные шкалы, ДВС и расчёты местных анестетиков по протоколам МЗ РБ."
        ),
        imageRes = R.drawable.whats_new_3
    ),
    WhatsNewSlide(
        badge = "Антибиотики",
        title = "Умный подбор антибиотиков",
        bullets = listOf(
            "11 клинических областей, учёт веса (автопересчёт детских доз), 6 понятных факторов риска и учёт посевов/ПЦР.",
            "Всегда 2 блока: схема 1-й линии и альтернативы, тумблер резервных схем и встроенный расчёт СКФ."
        ),
        imageRes = R.drawable.whats_new_4
    ),
    WhatsNewSlide(
        badge = "Профильные модули",
        title = "Избранное, Онкология и Антикоагулянты",
        bullets = listOf(
            "Единый раздел «Избранное» со всех экранов (список или карточки).",
            "В Онкологии — «Диагностический минимум» на первой вкладке и 7 профильных шкал (АЧН + допуск к ХМТ, объединённый Карновский/ECOG и др.).",
            "В Антикоагулянтах — 11 шкал ВТЭО/кровотечений, быстрый ввод возраста/веса и расчёт СКФ/ОПП."
        ),
        imageRes = R.drawable.whats_new_5
    ),
    WhatsNewSlide(
        badge = "Удобство работы",
        title = "Навигация, протоколы и Мост на ПК",
        bullets = listOf(
            "Плавное переключение вкладок свайпом, настройка порядка и видимости экранов (drag-and-drop).",
            "Быстрая прокрутка клинических протоколов и восстановленные схемы приложений.",
            "Выделение любого фрагмента отсканированного текста и отправка на компьютер через «Мост на ПК»."
        ),
        imageRes = R.drawable.whats_new_6
    )
)

@Composable
fun WhatsNewCarouselScreen(onFinish: () -> Unit) {
    BackHandler(onBack = onFinish)
    val pagerState = rememberPagerState(pageCount = { WHATS_NEW_SLIDES.size })
    val scope = rememberCoroutineScope()
    val primary = MaterialTheme.colorScheme.primary
    val isLastPage = pagerState.currentPage == WHATS_NEW_SLIDES.lastIndex

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                ) {
                    Text(
                        text = "КалькуМед v$WHATS_NEW_VERSION",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                TextButton(onClick = onFinish) {
                    Text(
                        text = "Пропустить",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) { page ->
                val slide = WHATS_NEW_SLIDES[page]
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 10f),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                    ) {
                        Image(
                            painter = painterResource(id = slide.imageRes),
                            contentDescription = slide.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    ) {
                        Text(
                            text = slide.badge,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }

                    Text(
                        text = slide.title,
                        fontSize = 20.sp,
                        lineHeight = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        slide.bullets.forEach { bullet ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 7.dp)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(primary)
                                )
                                Text(
                                    text = bullet,
                                    fontSize = 13.5.sp,
                                    lineHeight = 19.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(WHATS_NEW_SLIDES.size) { idx ->
                    val active = pagerState.currentPage == idx
                    val dotW by animateDpAsState(
                        targetValue = if (active) 22.dp else 7.dp,
                        animationSpec = tween(220),
                        label = "dotWidth"
                    )
                    val dotColor by animateColorAsState(
                        targetValue = if (active) primary else MaterialTheme.colorScheme.outlineVariant,
                        animationSpec = tween(220),
                        label = "dotColor"
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(7.dp)
                            .width(dotW)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = {
                    if (isLastPage) {
                        onFinish()
                    } else {
                        scope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = if (isLastPage) "Начать работу" else "Далее",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = if (isLastPage) Icons.Default.Check else Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
