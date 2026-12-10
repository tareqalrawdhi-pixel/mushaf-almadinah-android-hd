package alrawdhi.musahafmadina.ui.screens

import alrawdhi.musahafmadina.R
import alrawdhi.musahafmadina.update.AppUpdateManager
import alrawdhi.musahafmadina.ui.components.IslamicGeometricWatermark
import alrawdhi.musahafmadina.ui.components.MushafPageOrnamentalFrame
import alrawdhi.musahafmadina.ui.theme.AmiriFontFamily
import alrawdhi.musahafmadina.ui.theme.LocalMushafTokens
import alrawdhi.musahafmadina.ui.theme.ReemKufiFontFamily
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun SplashIntroScreen(
    isDataReady: Boolean,
    onContinueToMushaf: () -> Unit
) {
    val context = LocalContext.current
    val tokens = LocalMushafTokens.current
    val fadeAnim = remember { Animatable(0f) }
    var autoProceedPaused by remember { mutableStateOf(false) }
    var countdownProgress by remember { mutableStateOf(0f) }

    LaunchedEffect(Unit) {
        fadeAnim.animateTo(1f, animationSpec = tween(durationMillis = 650))
    }

    // Gentle auto-continue after ~5.5 seconds unless user interacts or taps email
    LaunchedEffect(isDataReady, autoProceedPaused) {
        if (!isDataReady || autoProceedPaused) return@LaunchedEffect
        val totalSteps = 55
        for (step in 1..totalSteps) {
            if (autoProceedPaused) break
            countdownProgress = step / totalSteps.toFloat()
            delay(100L)
        }
        if (isDataReady && !autoProceedPaused) {
            onContinueToMushaf()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        tokens.pageBackground,
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        tokens.pageBackground
                    )
                )
            )
    ) {
        IslamicGeometricWatermark()
        MushafPageOrnamentalFrame()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp)
                .alpha(fadeAnim.value),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.widthIn(max = 520.dp)
            ) {
                // App Icon luxury golden curved square emblem
                Box(
                    modifier = Modifier
                        .size(136.dp)
                        .shadow(14.dp, RoundedCornerShape(30.dp))
                        .clip(RoundedCornerShape(30.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.mushaf_hd_launcher_emblem),
                        contentDescription = "أيقونة تطبيق القرآن الكريم ـ دقة HD",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(Modifier.height(22.dp))

                // Main Title
                Text(
                    text = "القرآن الكريم",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = ReemKufiFontFamily,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    ),
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(6.dp))

                // Subtitle
                Text(
                    text = "دقة HD • برواية حفص عن عاصم",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = AmiriFontFamily,
                        fontSize = 22.sp,
                        color = tokens.frameGold,
                        fontWeight = FontWeight.Bold
                    ),
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(16.dp))

                // Ornamental divider
                HorizontalDivider(
                    color = tokens.frameGold.copy(alpha = 0.4f),
                    thickness = 1.dp,
                    modifier = Modifier.width(180.dp)
                )

                Spacer(Modifier.height(16.dp))

                // Core Capabilities Line + Ad-free assurance
                Text(
                    text = "قراءة ، سماع ، تفسير ، معاني الكلمات ، مزامنة القراءة مع الأجهزة المجاورة • بدون إعلانات",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Medium,
                        lineHeight = 28.sp,
                        color = MaterialTheme.colorScheme.onBackground
                    ),
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(20.dp))

                // Dua Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, tokens.frameGold.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                ) {
                    Text(
                        text = "اللهم اغفر لي ولوالدي وجميع المسلمين",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = AmiriFontFamily,
                            fontSize = 20.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.Bold
                        ),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                    )
                }

                Spacer(Modifier.height(18.dp))

                // Clickable Contact Email Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.9.dp, tokens.frameGold.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            autoProceedPaused = true
                            openSupportEmail(context)
                        }
                        .testTag("splash_contact_email")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = "ايميل التواصل",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Email,
                                contentDescription = "إرسال بريد إلكتروني",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "al.rawdhiappdev@gmail.com",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    textDecoration = TextDecoration.Underline
                                )
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Visit Official Page Card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.9.dp, tokens.frameGold.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            autoProceedPaused = true
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(AppUpdateManager.OFFICIAL_SITE_URL))
                                )
                            }
                        }
                        .testTag("splash_visit_site_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = "زوروا صفحتنا",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "زوروا صفحتنا الرسمية",
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                // Primary Enter Button
                Button(
                    onClick = {
                        autoProceedPaused = true
                        if (isDataReady) onContinueToMushaf()
                    },
                    enabled = isDataReady,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("splash_open_mushaf_button")
                ) {
                    if (!isDataReady) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("جاري تجهيز مصحف المدينة...", style = MaterialTheme.typography.titleMedium)
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("فتح المصحف الشريف", style = MaterialTheme.typography.titleMedium)
                    }
                }

                if (isDataReady && !autoProceedPaused) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { countdownProgress },
                        color = tokens.frameGold,
                        trackColor = tokens.frameGold.copy(alpha = 0.2f),
                        modifier = Modifier
                            .width(160.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
            }
        }
    }
}

fun openSupportEmail(context: Context) {
    val email = "al.rawdhiappdev@gmail.com"
    val mailtoIntent = Intent(Intent.ACTION_SENDTO).apply {
        data = Uri.parse("mailto:$email")
        putExtra(Intent.EXTRA_SUBJECT, "تطبيق القرآن الكريم ـ دقة HD")
    }
    val launched = runCatching {
        context.startActivity(Intent.createChooser(mailtoIntent, "مراسلة المطور"))
        true
    }.getOrDefault(false)

    if (!launched) {
        val fallbackIntent = Intent(Intent.ACTION_SEND).apply {
            type = "message/rfc822"
            putExtra(Intent.EXTRA_EMAIL, arrayOf(email))
            putExtra(Intent.EXTRA_SUBJECT, "تطبيق القرآن الكريم ـ دقة HD")
        }
        runCatching {
            context.startActivity(Intent.createChooser(fallbackIntent, "مراسلة المطور"))
        }.onFailure {
            Toast.makeText(context, "البريد: $email", Toast.LENGTH_LONG).show()
        }
    }
}
