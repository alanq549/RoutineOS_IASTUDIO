package com.alan.routineos.core.alarm

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import com.alan.routineos.MainActivity
import com.alan.routineos.core.designsystem.theme.RoutineTheme
import com.alan.routineos.core.notification.RoutineNotificationReceiver
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class AlarmRingingActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Ensure activity wakes up the device and displays over lock screen across all Android/OEM versions
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
            keyguardManager?.requestDismissKeyguard(this, null)
        }
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
            WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
            WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
            WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON
        )

        // Ensure alarm sound & vibration is running
        AlarmAudioPlayer.start(this)

        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Actividad Programada"
        val subtitle = intent.getStringExtra(EXTRA_SUBTITLE) ?: "Es momento de comenzar con tu bloque"
        val instanceId = intent.getStringExtra(EXTRA_INSTANCE_ID) ?: ""
        val roleType = intent.getStringExtra(EXTRA_ROLE_TYPE) ?: "RUTINA"
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, instanceId.hashCode())

        setContent {
            RoutineTheme(darkTheme = true) {
                AlarmRingingScreen(
                    title = title,
                    subtitle = subtitle,
                    roleType = roleType,
                    onDismiss = {
                        stopAlarmAndFinish(notificationId)
                    },
                    onSnooze = {
                        snoozeAlarmAndFinish(title, subtitle, instanceId, roleType, notificationId)
                    },
                    onOpenApp = {
                        stopAlarmAndFinish(notificationId)
                        val openAppIntent = Intent(this, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        }
                        startActivity(openAppIntent)
                    }
                )
            }
        }
    }

    private fun stopAlarmAndFinish(notificationId: Int) {
        AlarmAudioPlayer.stop()
        NotificationManagerCompat.from(this).cancel(notificationId)
        finish()
    }

    private fun snoozeAlarmAndFinish(
        title: String,
        subtitle: String,
        instanceId: String,
        roleType: String,
        notificationId: Int
    ) {
        AlarmAudioPlayer.stop()
        NotificationManagerCompat.from(this).cancel(notificationId)

        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val snoozeTime = System.currentTimeMillis() + (5 * 60 * 1000L) // 5 min

        val intent = Intent(this, RoutineNotificationReceiver::class.java).apply {
            putExtra(RoutineNotificationReceiver.EXTRA_TITLE, title)
            putExtra(RoutineNotificationReceiver.EXTRA_MESSAGE, "Alarma pospuesta · Sonará en 5 minutos")
            putExtra(RoutineNotificationReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(RoutineNotificationReceiver.EXTRA_ROLE_TYPE, roleType)
            putExtra(RoutineNotificationReceiver.EXTRA_IS_ALARM, true)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            this,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val showIntent = Intent(this, AlarmRingingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_SUBTITLE, subtitle)
            putExtra(EXTRA_INSTANCE_ID, instanceId)
            putExtra(EXTRA_ROLE_TYPE, roleType)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        val showPendingIntent = PendingIntent.getActivity(
            this,
            notificationId + 1000,
            showIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                alarmManager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(snoozeTime, showPendingIntent),
                    pendingIntent
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, snoozeTime, pendingIntent)
            } else {
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, snoozeTime, pendingIntent)
            }
        } catch (_: SecurityException) {
            alarmManager.set(AlarmManager.RTC_WAKEUP, snoozeTime, pendingIntent)
        }

        Toast.makeText(this, "Alarma pospuesta 5 minutos", Toast.LENGTH_SHORT).show()
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        AlarmAudioPlayer.stop()
    }

    companion object {
        const val EXTRA_TITLE = "extra_alarm_title"
        const val EXTRA_SUBTITLE = "extra_alarm_subtitle"
        const val EXTRA_INSTANCE_ID = "extra_alarm_instance_id"
        const val EXTRA_ROLE_TYPE = "extra_alarm_role_type"
        const val EXTRA_NOTIFICATION_ID = "extra_alarm_notification_id"
    }
}

@Composable
private fun AlarmRingingScreen(
    title: String,
    subtitle: String,
    roleType: String,
    onDismiss: () -> Unit,
    onSnooze: () -> Unit,
    onOpenApp: () -> Unit
) {
    var currentTime by remember { mutableStateOf(LocalTime.now()) }
    val today = remember { java.time.LocalDate.now() }

    LaunchedEffect(Unit) {
        while (true) {
            currentTime = LocalTime.now()
            delay(1000)
        }
    }

    val timeText = remember(currentTime) {
        currentTime.format(DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()))
    }
    val secondsText = remember(currentTime) {
        currentTime.format(DateTimeFormatter.ofPattern(":ss", Locale.getDefault()))
    }
    val dateText = remember(today) {
        today.format(DateTimeFormatter.ofPattern("EEEE, d 'DE' MMMM", Locale("es", "ES"))).uppercase()
    }

    val accentColor = when (roleType) {
        "RECORDATORIO" -> RoutineTheme.colors.roleReminder
        "TAREA" -> RoutineTheme.colors.roleTask
        else -> RoutineTheme.colors.primary
    }

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.15f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )
    val sweepAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep"
    )

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFF070A0F)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
                .systemBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // TOP SECTION: Technical HUD Header & Giant Clock
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 28.dp)
            ) {
                // Tactical HUD Pill
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = RoutineTheme.colors.surface2,
                    border = androidx.compose.foundation.BorderStroke(1.dp, accentColor.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "ROUTINEOS // PROTOCOLO DE ALARMA ACTIVA",
                            style = RoutineTheme.typography.labelCaps.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp
                            ),
                            color = accentColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Date
                Text(
                    text = dateText,
                    style = RoutineTheme.typography.labelCaps.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    color = RoutineTheme.colors.onSurfaceVariant.copy(alpha = 0.8f)
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Giant Digital Clock
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = timeText,
                        style = RoutineTheme.typography.dataLarge.copy(
                            fontSize = 72.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-2).sp
                        ),
                        color = Color.White
                    )
                    Text(
                        text = secondsText,
                        style = RoutineTheme.typography.dataLarge.copy(
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = accentColor,
                        modifier = Modifier.padding(bottom = 12.dp, start = 4.dp)
                    )
                }
            }

            // MIDDLE SECTION: Cyber-Radar Pulse Ring & Telemetry Card
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(190.dp)
                ) {
                    // Canvas with radar concentric circles and tech ticks
                    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = androidx.compose.ui.geometry.Offset(size.width / 2, size.height / 2)
                        val maxRadius = size.minDimension / 2

                        // Concentric reference rings
                        drawCircle(
                            color = accentColor.copy(alpha = 0.1f),
                            radius = maxRadius * 0.95f,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
                        )
                        drawCircle(
                            color = accentColor.copy(alpha = 0.18f),
                            radius = maxRadius * 0.70f,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
                        )

                        // 8-Axis tick marks
                        for (i in 0 until 8) {
                            val angleRad = Math.toRadians((i * 45).toDouble())
                            val startX = center.x + (maxRadius * 0.85f * Math.cos(angleRad)).toFloat()
                            val startY = center.y + (maxRadius * 0.85f * Math.sin(angleRad)).toFloat()
                            val endX = center.x + (maxRadius * 0.95f * Math.cos(angleRad)).toFloat()
                            val endY = center.y + (maxRadius * 0.95f * Math.sin(angleRad)).toFloat()
                            drawLine(
                                color = accentColor.copy(alpha = 0.35f),
                                start = androidx.compose.ui.geometry.Offset(startX, startY),
                                end = androidx.compose.ui.geometry.Offset(endX, endY),
                                strokeWidth = 1.5.dp.toPx()
                            )
                        }

                        // Rotating radar sweep line
                        val sweepRad = Math.toRadians(sweepAngle.toDouble())
                        val sweepEndX = center.x + (maxRadius * 0.92f * Math.cos(sweepRad)).toFloat()
                        val sweepEndY = center.y + (maxRadius * 0.92f * Math.sin(sweepRad)).toFloat()
                        drawLine(
                            color = accentColor.copy(alpha = 0.45f),
                            start = center,
                            end = androidx.compose.ui.geometry.Offset(sweepEndX, sweepEndY),
                            strokeWidth = 2.dp.toPx()
                        )
                    }

                    // Outer pulsing ring
                    Box(
                        modifier = Modifier
                            .size(140.dp)
                            .scale(pulseScale)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = pulseAlpha * 0.3f))
                    )

                    // Inner glowing circle
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF101622))
                            .border(2.dp, accentColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Alarm,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Activity Details Glassmorphism Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF111722),
                    border = androidx.compose.foundation.BorderStroke(1.dp, RoutineTheme.colors.border.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = accentColor.copy(alpha = 0.15f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, accentColor.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = when (roleType) {
                                    "RECORDATORIO" -> "RECORDATORIO PRIORITARIO"
                                    "TAREA" -> "TAREA CON ALARMA"
                                    else -> "ACTIVIDAD EN CURSO"
                                },
                                style = RoutineTheme.typography.labelCaps.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = title,
                            style = RoutineTheme.typography.headlineMedium.copy(
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = subtitle,
                            style = RoutineTheme.typography.bodyBase.copy(
                                fontSize = 12.sp
                            ),
                            color = RoutineTheme.colors.onSurfaceVariant.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            // BOTTOM SECTION: Tactile Themed Action Controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Secondary row: Snooze 5m & Open in App
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onSnooze,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0xFF111722),
                            contentColor = RoutineTheme.colors.warning
                        ),
                        border = androidx.compose.foundation.BorderStroke(1.dp, RoutineTheme.colors.warning.copy(alpha = 0.6f))
                    ) {
                        Icon(Icons.Default.Snooze, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "Posponer 5m",
                            style = RoutineTheme.typography.labelCaps.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenApp,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0xFF111722),
                            contentColor = RoutineTheme.colors.primary
                        ),
                        border = androidx.compose.foundation.BorderStroke(1.dp, RoutineTheme.colors.primary.copy(alpha = 0.6f))
                    ) {
                        Text(
                            "Ir a Rutina",
                            style = RoutineTheme.typography.labelCaps.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(Icons.Default.ArrowForward, null, modifier = Modifier.size(15.dp))
                    }
                }

                // Primary stop button (High impact ruby)
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RoutineTheme.colors.error,
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Default.Close, null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "DETENER ALARMA",
                        style = RoutineTheme.typography.headlineMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    )
                }
            }
        }
    }
}
