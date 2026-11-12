package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.*
import com.example.util.AppLanguage
import com.example.util.LocalLanguage

@Composable
fun LandingScreen(
    onCreateMessClick: () -> Unit,
    onJoinMessClick: () -> Unit,
    onAlreadyCreatedMessClick: () -> Unit,
    onGoogleSignInClick: () -> Unit,
    onOwnerPortalClick: () -> Unit = {},
    isSignedIn: Boolean,
    currentMessName: String? = null
) {
    val langState = LocalLanguage.current
    val isBn = langState.currentLanguage == AppLanguage.BENGALI

    // --- Infinite Transitions for Rich Ambient Aura ---
    val infiniteTransition = rememberInfiniteTransition(label = "LandingAmbience")

    // Slow orbital rotation for cosmic rings
    val orbitalRotation by infiniteTransition.animateFloat(
        initialValue = -15f,
        targetValue = 15f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "OrbitalRotation"
    )

    // Pulsing glow for neon borders and badges
    val pulseGlow by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "PulseGlow"
    )

    // Gentle vertical float for the central emblem
    val emblemFloat by infiniteTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "EmblemFloat"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF020617), // Deep space black
                        Color(0xFF050E28),
                        Color(0xFF07143A),
                        Color(0xFF03071E)
                    )
                )
            )
    ) {
        // --- Layer 1: Ambient Glowing Aurora Wave Background ---
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Cyan aurora light pool behind emblem
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF0284C7).copy(alpha = 0.35f * pulseGlow),
                        Color(0xFF06B6D4).copy(alpha = 0.15f * pulseGlow),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, h * 0.22f),
                    radius = w * 0.55f
                )
            )

            // Indigo/Purple ambient pool behind bottom cards
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF8B5CF6).copy(alpha = 0.25f * pulseGlow),
                        Color(0xFF6366F1).copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, h * 0.72f),
                    radius = w * 0.65f
                )
            )

            // Neon ambient wavy curves flowing across the background
            val wavePath1 = Path().apply {
                moveTo(0f, h * 0.12f)
                cubicTo(w * 0.3f, h * 0.08f, w * 0.7f, h * 0.22f, w, h * 0.16f)
                lineTo(w, 0f)
                lineTo(0f, 0f)
                close()
            }
            drawPath(
                path = wavePath1,
                brush = Brush.horizontalGradient(
                    listOf(
                        Color(0xFF0284C7).copy(alpha = 0.12f),
                        Color(0xFF06B6D4).copy(alpha = 0.05f),
                        Color.Transparent
                    )
                )
            )

            val wavePath2 = Path().apply {
                moveTo(0f, h * 0.88f)
                cubicTo(w * 0.35f, h * 0.82f, w * 0.65f, h * 0.94f, w, h * 0.85f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = wavePath2,
                brush = Brush.horizontalGradient(
                    listOf(
                        Color(0xFF06B6D4).copy(alpha = 0.15f),
                        Color(0xFF8B5CF6).copy(alpha = 0.22f * pulseGlow),
                        Color(0xFF0284C7).copy(alpha = 0.10f)
                    )
                )
            )
        }

        // --- Layer 2: Main Scrollable Content ---
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. TOP HEADER ROW (Smart Platform Pill + Language Selector Pill)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // "Smart Platform" Pill Badge
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xFF0B1528).copy(alpha = 0.85f),
                    border = BorderStroke(1.2.dp, Color(0xFF1E3A8A).copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF10B981))
                                .shadow(8.dp, CircleShape, spotColor = Color(0xFF10B981))
                        )
                        Text(
                            text = if (isBn) "স্মার্ট প্ল্যাটফর্ম" else "Smart Platform",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFF1F5F9)
                        )
                    }
                }

                // Language Toggle Pill ("EN" / "বাংলা" with Globe Icon & Dropdown Arrow)
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .clickable {
                            langState.toggle()
                        }
                        .testTag("landing_language_toggle"),
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xFF0B1528).copy(alpha = 0.85f),
                    border = BorderStroke(1.2.dp, Color(0xFF0284C7).copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = "Language",
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isBn) "BN" else "EN",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF8FAFC)
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Select",
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 2. CENTRAL EMBLEM & BRANDING (Glowing Cosmic Orb with Cutlery & Rings)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(180.dp)
                    .graphicsLayer {
                        translationY = emblemFloat
                    }
            ) {
                // Outer Cosmic Orbital Glow Ring (Angled)
                Canvas(
                    modifier = Modifier
                        .size(174.dp)
                        .rotate(orbitalRotation - 20f)
                ) {
                    drawOval(
                        brush = Brush.sweepGradient(
                            listOf(
                                Color(0xFF00F0FF).copy(alpha = 0.95f),
                                Color(0xFF0284C7).copy(alpha = 0.2f),
                                Color(0xFF38BDF8).copy(alpha = 0.85f),
                                Color(0xFF00F0FF).copy(alpha = 0.95f)
                            )
                        ),
                        topLeft = Offset(4f, size.height * 0.28f),
                        size = Size(size.width - 8f, size.height * 0.44f),
                        style = Stroke(width = 3.5f)
                    )
                }

                // Core Circular Glowing Emblem
                Surface(
                    modifier = Modifier
                        .size(118.dp)
                        .shadow(32.dp, CircleShape, spotColor = Color(0xFF00F0FF)),
                    shape = CircleShape,
                    color = Color(0xFF0B1736),
                    border = BorderStroke(2.5.dp, Brush.sweepGradient(
                        listOf(Color(0xFF38BDF8), Color(0xFF00F0FF), Color(0xFF0284C7), Color(0xFF38BDF8))
                    ))
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // High-resolution launcher emblem image
                        Image(
                            painter = painterResource(id = R.drawable.sbmessmate_launcher_icon_1794486090626),
                            contentDescription = "SB-MessMate Emblem",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 3. MAIN TITLE: "sb-messmate"
            Text(
                text = buildAnnotatedString {
                    withStyle(style = SpanStyle(color = Color.White, fontWeight = FontWeight.Bold)) {
                        append("sb-")
                    }
                    withStyle(style = SpanStyle(color = Color(0xFF38BDF8), fontWeight = FontWeight.ExtraBold)) {
                        append("messmate")
                    }
                },
                fontSize = 32.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.5.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Subtitle with Decorative Neon Lines and Dot Matrix
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                // Left accent line
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(1.5.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, Color(0xFF38BDF8).copy(alpha = 0.7f))
                            )
                        )
                )

                Text(
                    text = if (isBn)
                        "স্মার্ট মেস ম্যানেজমেন্ট ও কমিউনিটি প্ল্যাটফর্ম"
                    else
                        "Smart Mess Management &\nCommunity Platform",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFFCBD5E1),
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(horizontal = 10.dp)
                )

                // Right accent line
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(1.5.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF38BDF8).copy(alpha = 0.7f), Color.Transparent)
                            )
                        )
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 4. COMMUNITY SILHOUETTES GRAPHIC (5 Avatars with Orbit Ring)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp)
            ) {
                // Glowing circular orbit ring behind heads
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawOval(
                        brush = Brush.horizontalGradient(
                            listOf(
                                Color(0xFF0284C7).copy(alpha = 0.2f),
                                Color(0xFF00F0FF).copy(alpha = 0.75f * pulseGlow),
                                Color(0xFF0284C7).copy(alpha = 0.2f)
                            )
                        ),
                        topLeft = Offset(size.width * 0.15f, size.height * 0.38f),
                        size = Size(size.width * 0.7f, size.height * 0.48f),
                        style = Stroke(width = 2.5f)
                    )
                }

                // 5 Stylized Avatars in Arc
                Row(
                    horizontalArrangement = Arrangement.spacedBy((-10).dp),
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.padding(bottom = 6.dp)
                ) {
                    CommunityAvatar(size = 36.dp, color = Color(0xFF1E3A8A))
                    CommunityAvatar(size = 44.dp, color = Color(0xFF2563EB))
                    CommunityAvatar(size = 54.dp, color = Color(0xFF0284C7), isCenter = true)
                    CommunityAvatar(size = 44.dp, color = Color(0xFF2563EB))
                    CommunityAvatar(size = 36.dp, color = Color(0xFF1E3A8A))
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 5. "WELCOME BACK!" BANNER CARD
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(12.dp, RoundedCornerShape(22.dp), spotColor = Color(0xFF0284C7).copy(alpha = 0.25f)),
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF0C1938).copy(alpha = 0.88f),
                border = BorderStroke(1.2.dp, Color(0xFF1E3A8A).copy(alpha = 0.7f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Waving Hand Emoji / Icon
                    Text(
                        text = "👋",
                        fontSize = 28.sp
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBn) "স্বাগতম!" else "Welcome Back!",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF8FAFC)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isBn)
                                "আমাদের মেস কমিউনিটির অংশ হোন"
                            else
                                "Be a part of our mess community",
                            fontSize = 12.sp,
                            color = Color(0xFF94A3B8)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 6. SIDE-BY-SIDE DUAL ACTION CARDS (Blue: Create New Mess | Green: Join Mess)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // LEFT CARD: Create New Mess (Electric Blue Neon)
                DualActionTile(
                    title = if (isBn) "নতুন মেস তৈরি" else "Create New Mess",
                    subtitle = if (isBn) "নতুন মেস শুরু করুন" else "Start a new community",
                    icon = Icons.Default.Groups,
                    themeColor = Color(0xFF00F0FF),
                    glowAlpha = pulseGlow,
                    modifier = Modifier.weight(1f),
                    testTag = "option_create_mess_card",
                    onClick = onCreateMessClick
                )

                // RIGHT CARD: Join Mess (Vivid Emerald Green Neon)
                DualActionTile(
                    title = if (isBn) "মেসে যোগ দিন" else "Join Mess",
                    subtitle = if (isBn) "কী দিয়ে যুক্ত হোন" else "Enter with key",
                    icon = Icons.Default.PersonAdd,
                    themeColor = Color(0xFF10B981),
                    glowAlpha = pulseGlow,
                    modifier = Modifier.weight(1f),
                    testTag = "option_join_mess_card",
                    onClick = onJoinMessClick
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 7. WIDE PURPLE/VIOLET "LOGIN" CARD
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable {
                        onAlreadyCreatedMessClick()
                    }
                    .testTag("option_already_created_mess_card")
                    .shadow(16.dp, RoundedCornerShape(22.dp), spotColor = Color(0xFF8B5CF6).copy(alpha = 0.4f)),
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF130E2E).copy(alpha = 0.92f),
                border = BorderStroke(
                    1.4.dp,
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFF8B5CF6).copy(alpha = pulseGlow),
                            Color(0xFFA855F7).copy(alpha = 0.4f),
                            Color(0xFF8B5CF6).copy(alpha = pulseGlow)
                        )
                    )
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        // Shield with Lock Icon (Purple Neon)
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF8B5CF6).copy(alpha = 0.22f))
                                .border(1.2.dp, Color(0xFF8B5CF6).copy(alpha = 0.6f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Access Mess",
                                tint = Color(0xFFC084FC),
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isBn) "মেস অ্যাকাউন্ট আছে?" else "Already Have a Mess?",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFF8FAFC)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (isSignedIn) {
                                    currentMessName ?: (if (isBn) "মেসে প্রবেশ করতে চাপুন" else "Tap to enter active mess")
                                } else {
                                    if (isBn) "জিমেইল বা গুগল দিয়ে মেসে প্রবেশ করুন" else "Access existing mess with Gmail or Google"
                                },
                                fontSize = 12.sp,
                                color = Color(0xFFCBD5E1),
                                maxLines = 1
                            )
                        }
                    }

                    // Circle Arrow Button
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF8B5CF6).copy(alpha = 0.28f))
                            .border(1.dp, Color(0xFF8B5CF6).copy(alpha = 0.6f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Go",
                            tint = Color(0xFFE9D5FF),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 8. GOLDEN STAR DIVIDER & "Connect • Manage • Grow" SLOGAN
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, Color(0xFFF59E0B).copy(alpha = 0.5f))
                            )
                        )
                )

                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = "Star",
                    tint = Color(0xFFF59E0B),
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .size(16.dp)
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFFF59E0B).copy(alpha = 0.5f), Color.Transparent)
                            )
                        )
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = if (isBn)
                    "যুক্ত হোন  •  পরিচালনা করুন  •  এগিয়ে যান"
                else
                    "Connect   •   Manage   •   Grow",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFF94A3B8),
                letterSpacing = 1.sp
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 9. SCENIC COMMUNITY CITYSCAPE SILHOUETTE FOOTER
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cw = size.width
                    val ch = size.height

                    // Ambient bottom neon glow wave
                    drawRect(
                        brush = Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xFF1E1B4B).copy(alpha = 0.6f), Color(0xFF0B132B))
                        )
                    )

                    // Distant skyline buildings
                    val skylineColor = Color(0xFF0F1E42)
                    drawRect(skylineColor, Offset(cw * 0.15f, ch * 0.50f), Size(18.dp.toPx(), ch * 0.5f))
                    drawRect(skylineColor, Offset(cw * 0.22f, ch * 0.42f), Size(14.dp.toPx(), ch * 0.58f))
                    drawRect(skylineColor, Offset(cw * 0.72f, ch * 0.44f), Size(20.dp.toPx(), ch * 0.56f))
                    drawRect(skylineColor, Offset(cw * 0.80f, ch * 0.52f), Size(16.dp.toPx(), ch * 0.48f))

                    // Silhouetted trees on the edges
                    drawCircle(Color(0xFF0A1430), radius = 22.dp.toPx(), center = Offset(cw * 0.08f, ch * 0.68f))
                    drawCircle(Color(0xFF0A1430), radius = 26.dp.toPx(), center = Offset(cw * 0.92f, ch * 0.68f))

                    // Ground hill curve
                    val hillPath = Path().apply {
                        moveTo(0f, ch * 0.75f)
                        cubicTo(cw * 0.35f, ch * 0.65f, cw * 0.65f, ch * 0.65f, cw, ch * 0.75f)
                        lineTo(cw, ch)
                        lineTo(0f, ch)
                        close()
                    }
                    drawPath(hillPath, Color(0xFF060D20))

                    // Community figures looking at the sky (Center silhouette)
                    val personColor = Color(0xFF030712)
                    // Leader
                    drawCircle(personColor, radius = 4.5.dp.toPx(), center = Offset(cw * 0.50f, ch * 0.66f))
                    drawRect(personColor, Offset(cw * 0.485f, ch * 0.72f), Size(8.dp.toPx(), 18.dp.toPx()))
                    // Member left
                    drawCircle(personColor, radius = 4.dp.toPx(), center = Offset(cw * 0.44f, ch * 0.69f))
                    drawRect(personColor, Offset(cw * 0.428f, ch * 0.75f), Size(7.dp.toPx(), 15.dp.toPx()))
                    // Member right
                    drawCircle(personColor, radius = 4.dp.toPx(), center = Offset(cw * 0.56f, ch * 0.69f))
                    drawRect(personColor, Offset(cw * 0.548f, ch * 0.75f), Size(7.dp.toPx(), 15.dp.toPx()))
                }
            }

            // Discreet System Console Link for Owner
            Surface(
                modifier = Modifier
                    .padding(top = 4.dp, bottom = 12.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onOwnerPortalClick() }
                    .testTag("owner_portal_trigger"),
                shape = RoundedCornerShape(16.dp),
                color = Color.Transparent
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = "System Console",
                        tint = Color(0xFF334155),
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = "System Console",
                        fontSize = 10.sp,
                        color = Color(0xFF475569),
                        fontWeight = FontWeight.Normal
                    )
                }
            }
        }
    }
}

/**
 * Modern Dual Action Card for Create Mess and Join Mess
 */
@Composable
private fun DualActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    themeColor: Color,
    glowAlpha: Float,
    modifier: Modifier = Modifier,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(108.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
            .shadow(
                12.dp,
                shape = RoundedCornerShape(20.dp),
                spotColor = themeColor.copy(alpha = glowAlpha * 0.45f)
            ),
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF091630).copy(alpha = 0.94f),
        border = BorderStroke(
            1.4.dp,
            Brush.verticalGradient(
                listOf(
                    themeColor.copy(alpha = glowAlpha),
                    themeColor.copy(alpha = 0.25f),
                    themeColor.copy(alpha = glowAlpha * 0.7f)
                )
            )
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top: Icon and Arrow Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Colored icon with subtle glow background
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(themeColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = themeColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Circle chevron button
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(themeColor.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = themeColor,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            // Bottom: Title & Subtitle
            Column {
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFF8FAFC),
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = subtitle,
                    fontSize = 10.sp,
                    color = Color(0xFF94A3B8),
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Stylized Circular Community Member Avatar
 */
@Composable
private fun CommunityAvatar(
    size: androidx.compose.ui.unit.Dp,
    color: Color,
    isCenter: Boolean = false
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
            .border(
                if (isCenter) 2.dp else 1.2.dp,
                if (isCenter) Color(0xFF00F0FF) else Color(0xFF38BDF8).copy(alpha = 0.6f),
                CircleShape
            )
            .shadow(if (isCenter) 10.dp else 4.dp, CircleShape, spotColor = Color(0xFF00F0FF)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Person,
            contentDescription = null,
            tint = if (isCenter) Color(0xFFE0F2FE) else Color(0xFF93C5FD),
            modifier = Modifier.size(size * 0.65f)
        )
    }
}
