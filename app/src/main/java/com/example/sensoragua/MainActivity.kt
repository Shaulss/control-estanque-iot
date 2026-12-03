package com.example.sensoragua

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

// Paleta personalizada (Azul marino, celeste agua y acentos dorados)
private val AzulMarino = Color(0xFF0F2942)
private val AzulAgua = Color(0xFF1E88E5)
private val Dorado = Color(0xFFD4AF37)
private val FondoGris = Color(0xFFF3F6FA)
private val VerdeActivo = Color(0xFF2E7D32)
private val RojoAlerta = Color(0xFFC62828)
private val AmbarAviso = Color(0xFFEF6C00)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Habilita almacenamiento temporal sin conexion (Firebase Offline Persistence)
        try {
            FirebaseDatabase.getInstance().setPersistenceEnabled(true)
        } catch (_: Exception) {
            // Ya estaba habilitado en esta sesion
        }

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = FondoGris
                ) {
                    AppSensorAgua()
                }
            }
        }
    }
}

@Composable
fun AppSensorAgua() {
    val auth = remember { FirebaseAuth.getInstance() }
    var usuarioActual by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            usuarioActual = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(authListener)
        onDispose {
            auth.removeAuthStateListener(authListener)
        }
    }

    if (usuarioActual == null) {
        PantallaLogin(auth = auth)
    } else {
        PantallaSensorAgua(
            onCerrarSesion = { auth.signOut() }
        )
    }
}

@Composable
fun PantallaLogin(auth: FirebaseAuth) {
    var correo by rememberSaveable { mutableStateOf("") }
    var clave by rememberSaveable { mutableStateOf("") }
    var mensajeError by rememberSaveable { mutableStateOf<String?>(null) }
    var cargando by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Control de Estanque",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = AzulMarino
                )
                Text(
                    text = "Acceso autorizado IoT (ISO 27400)",
                    fontSize = 13.sp,
                    color = Color.Gray
                )

                OutlinedTextField(
                    value = correo,
                    onValueChange = {
                        correo = it
                        mensajeError = null
                    },
                    label = { Text("Correo electrónico") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = clave,
                    onValueChange = {
                        clave = it
                        mensajeError = null
                    },
                    label = { Text("Contraseña") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                if (mensajeError != null) {
                    Text(
                        text = mensajeError!!,
                        color = RojoAlerta,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Button(
                    onClick = {
                        val emailLimpio = correo.trim()
                        if (emailLimpio.isEmpty() || clave.isEmpty()) {
                            mensajeError = "Ingresa correo y contraseña."
                            return@Button
                        }
                        cargando = true
                        mensajeError = null
                        auth.signInWithEmailAndPassword(emailLimpio, clave)
                            .addOnCompleteListener { task ->
                                cargando = false
                                if (!task.isSuccessful) {
                                    mensajeError = "Credenciales inválidas o sin conexión."
                                }
                            }
                    },
                    enabled = !cargando,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AzulMarino,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = if (cargando) "Verificando..." else "Iniciar Sesión",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }
        }
    }
}

@Composable
fun PantallaSensorAgua(onCerrarSesion: () -> Unit) {
    val database = remember { FirebaseDatabase.getInstance() }
    val estanqueRef = remember { database.getReference("estanque") }
    val controlRef = remember { database.getReference("control") }

    var porcentaje by rememberSaveable { mutableIntStateOf(0) }
    var mensaje by rememberSaveable { mutableStateOf("Sin datos") }
    var modo by rememberSaveable { mutableStateOf("A") }
    var bombaActiva by rememberSaveable { mutableIntStateOf(0) }
    var estadoConexion by rememberSaveable { mutableStateOf("Conectando...") }

    DisposableEffect(Unit) {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val pct = snapshot.child("porcentaje").getValue(Int::class.java)
                val msg = snapshot.child("mensaje").getValue(String::class.java)
                val md = snapshot.child("modo").getValue(String::class.java)
                val bmp = snapshot.child("bomba_activa").getValue(Int::class.java)

                if (pct != null) porcentaje = pct.coerceIn(0, 100)
                if (!msg.isNullOrBlank()) mensaje = msg
                if (!md.isNullOrBlank()) modo = md
                if (bmp != null) bombaActiva = bmp

                estadoConexion = "Conectado"
            }

            override fun onCancelled(error: DatabaseError) {
                estadoConexion = "Error: ${error.message}"
            }
        }

        estanqueRef.addValueEventListener(listener)
        onDispose {
            estanqueRef.removeEventListener(listener)
        }
    }

    val nivelAnimado by animateFloatAsState(
        targetValue = porcentaje / 100f,
        label = "nivelAgua"
    )

    val colorNivel = when {
        porcentaje <= 15 -> RojoAlerta
        porcentaje <= 30 -> AmbarAviso
        else -> AzulAgua
    }

    val colorConexion = when {
        estadoConexion == "Conectado" -> VerdeActivo
        estadoConexion.startsWith("Error") -> RojoAlerta
        else -> AmbarAviso
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Encabezado con estado y boton de salida
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Control de Estanque",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = AzulMarino
                )
                Text(
                    text = "Monitoreo IoT en tiempo real",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colorConexion.copy(alpha = 0.12f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(colorConexion)
                    )
                    Text(
                        text = if (estadoConexion.startsWith("Error")) "Error" else estadoConexion,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colorConexion
                    )
                }

                TextButton(
                    onClick = onCerrarSesion,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Salir",
                        color = RojoAlerta,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }

        // 2. Tarjeta principal con estanque visual
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(95.dp)
                        .height(150.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFFE8EEF5))
                        .border(2.dp, AzulMarino.copy(alpha = 0.25f), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(nivelAnimado)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(colorNivel.copy(alpha = 0.75f), colorNivel)
                                )
                            )
                    )
                    Text(
                        text = "$porcentaje%",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = if (porcentaje > 45) Color.White else AzulMarino,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "NIVEL ACTUAL",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Gray,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "$porcentaje%",
                        fontSize = 36.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AzulMarino
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colorNivel.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = mensaje,
                            color = colorNivel,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // 3. Tarjetas de estado rapido (Modo y Bomba)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            EstadoMiniCard(
                titulo = "MODO",
                valor = if (modo == "M") "Manual" else "Automático",
                colorAcento = if (modo == "M") Dorado else AzulAgua,
                modifier = Modifier.weight(1f)
            )
            EstadoMiniCard(
                titulo = "BOMBA",
                valor = if (bombaActiva == 1) "ENCENDIDA" else "APAGADA",
                colorAcento = if (bombaActiva == 1) VerdeActivo else Color.Gray,
                modifier = Modifier.weight(1f)
            )
        }

        // 4. Tarjeta de controles
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Modo de operación",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = AzulMarino
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            modo = "A"
                            controlRef.child("modo").setValue("A")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (modo == "A") AzulMarino else Color(0xFFE3E8EF),
                            contentColor = if (modo == "A") Color.White else AzulMarino
                        )
                    ) {
                        Text("Automático", fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = {
                            modo = "M"
                            controlRef.child("modo").setValue("M")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (modo == "M") Dorado else Color(0xFFE3E8EF),
                            contentColor = if (modo == "M") Color.White else AzulMarino
                        )
                    ) {
                        Text("Manual", fontWeight = FontWeight.SemiBold)
                    }
                }

                HorizontalDivider(color = Color(0xFFEDF1F5))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Control de bomba",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = AzulMarino
                    )
                    if (modo != "M") {
                        Text(
                            text = "Solo en modo Manual",
                            fontSize = 12.sp,
                            color = Color.Gray
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            bombaActiva = 1
                            controlRef.child("bomba").setValue(1)
                        },
                        enabled = modo == "M",
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VerdeActivo,
                            contentColor = Color.White,
                            disabledContainerColor = Color(0xFFE8ECEF),
                            disabledContentColor = Color.Gray
                        )
                    ) {
                        Text("Encender", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            bombaActiva = 0
                            controlRef.child("bomba").setValue(0)
                        },
                        enabled = modo == "M",
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RojoAlerta,
                            contentColor = Color.White,
                            disabledContainerColor = Color(0xFFE8ECEF),
                            disabledContentColor = Color.Gray
                        )
                    ) {
                        Text("Apagar", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun EstadoMiniCard(
    titulo: String,
    valor: String,
    colorAcento: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = titulo,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Gray,
                letterSpacing = 1.sp
            )
            Text(
                text = valor,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = colorAcento
            )
        }
    }
}